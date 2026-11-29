package com.kaeru.app.data.utils

import android.app.PendingIntent
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import com.kaeru.app.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import retrofit2.Retrofit
import java.io.File
import java.util.concurrent.TimeUnit

/** Result of the in-app install session, reported by [UpdateInstallReceiver]. */
object UpdateInstallStatus {
    private val _failure = MutableStateFlow<String?>(null)
    val failure: StateFlow<String?> = _failure.asStateFlow()

    fun reportFailure(message: String?) {
        _failure.value = message ?: "unknown"
    }

    fun clear() {
        _failure.value = null
    }
}

class UpdateManager {
    private val jsonParser = Json {
        ignoreUnknownKeys = true
    }

    private val api: GithubApi by lazy {
        val contentType = "application/json".toMediaType()
        Retrofit.Builder()
            .baseUrl("https://api.github.com/")
            .addConverterFactory(jsonParser.asConverterFactory(contentType))
            .build()
            .create(GithubApi::class.java)
    }

    private val downloadClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    suspend fun checkForUpdate(): GithubRelease? = checkForUpdateResult().getOrNull()

    /**
     * Like [checkForUpdate], but keeps the failure so callers can tell "no update available"
     * apart from "could not reach the server".
     */
    suspend fun checkForUpdateResult(): Result<GithubRelease?> = runCatching {
        val latestRelease = api.getLatestRelease()
        val currentVersion = BuildConfig.VERSION_NAME.removeSuffix("-release").trim()
        val cleanRemoteVersion = latestRelease.tagName.removePrefix("v")
        if (isNewer(cleanRemoteVersion, currentVersion)) {
            latestRelease
        } else {
            null
        }
    }

    private fun isNewer(remote: String, current: String): Boolean {
        val remoteParts = remote.split(".").map { it.toIntOrNull() ?: 0 }
        val currentParts = current.split(".").map { it.toIntOrNull() ?: 0 }
        val length = maxOf(remoteParts.size, currentParts.size)
        for (i in 0 until length) {
            val r = remoteParts.getOrNull(i) ?: 0
            val c = currentParts.getOrNull(i) ?: 0
            if (r > c) return true
            if (r < c) return false
        }
        return false
    }

    /** Downloads the release APK into the app cache and reports progress from 0 to 100. */
    suspend fun downloadApk(
        context: Context,
        release: GithubRelease,
        onProgress: (Int) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            Result.success(downloadFile(context, release, onProgress))
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            Result.failure(throwable)
        }
    }

    private suspend fun downloadFile(
        context: Context,
        release: GithubRelease,
        onProgress: (Int) -> Unit
    ): File {
        val asset = release.apk ?: error("The release has no APK asset")
        val updateDir = File(context.cacheDir, UPDATE_DIRECTORY).apply { mkdirs() }
        updateDir.listFiles()?.forEach(File::delete)
        val partial = File(updateDir, "$APK_PREFIX${release.version}.apk.part")
        val output = File(updateDir, "$APK_PREFIX${release.version}.apk")
        val request = Request.Builder()
            .url(asset.downloadUrl)
            .header("User-Agent", "KaeruTrack/${BuildConfig.VERSION_NAME}")
            .build()
        downloadClient.newCall(request).execute().use { response ->
            check(response.isSuccessful) { "Download returned ${response.code}" }
            val body = response.body ?: error("Empty download response")
            val total = asset.size.takeIf { it > 0 } ?: body.contentLength()
            var downloaded = 0L
            var lastProgress = -1
            body.byteStream().use { input ->
                partial.outputStream().buffered().use { target ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        target.write(buffer, 0, count)
                        downloaded += count
                        if (total > 0) {
                            val progress = ((downloaded * 100) / total).toInt().coerceIn(0, 100)
                            if (progress != lastProgress) {
                                lastProgress = progress
                                withContext(Dispatchers.Main.immediate) { onProgress(progress) }
                            }
                        }
                    }
                }
            }
        }
        check(partial.renameTo(output)) { "Could not finalize the update file" }
        withContext(Dispatchers.Main.immediate) { onProgress(100) }
        return output
    }

    /** The APK already downloaded for [release], if the download finished earlier. */
    fun downloadedApk(context: Context, release: GithubRelease): File? =
        File(context.cacheDir, "$UPDATE_DIRECTORY/$APK_PREFIX${release.version}.apk").takeIf { it.isFile }

    fun canInstallPackages(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

    /**
     * Installs [file] through a package installer session, the same path Metrolist uses.
     * Android still shows its confirmation sheet unless the app owns its own updates.
     */
    fun installApk(context: Context, file: File): Boolean = runCatching {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setSize(file.length())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
        }
        val sessionId = installer.createSession(params)
        installer.openSession(sessionId).use { session ->
            file.inputStream().use { input ->
                session.openWrite("base.apk", 0, file.length()).use { output ->
                    input.copyTo(output)
                    session.fsync(output)
                }
            }
            val callback = PendingIntent.getBroadcast(
                context,
                sessionId,
                Intent(context, UpdateInstallReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )
            session.commit(callback.intentSender)
        }
        true
    }.getOrDefault(false)

    /** Shares the installed APK, copying it to the cache so other apps can read it. */
    suspend fun shareInstalledApk(context: Context, chooserTitle: String) {
        val apkUri = withContext(Dispatchers.IO) {
            val sourceApk = File(context.applicationInfo.sourceDir)
            check(sourceApk.isFile) { "Installed APK is unavailable" }
            val directory = File(context.cacheDir, SHARED_APK_DIRECTORY).apply { mkdirs() }
            val now = System.currentTimeMillis()
            directory.listFiles()
                ?.filter { it.name.startsWith(SHARED_APK_PREFIX) && now - it.lastModified() > APK_SHARE_CACHE_MAX_AGE_MS }
                ?.forEach(File::delete)
            val destination = File.createTempFile(SHARED_APK_PREFIX, ".apk", directory)
            try {
                sourceApk.copyTo(destination, overwrite = true)
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", destination)
            } catch (error: Exception) {
                destination.delete()
                throw error
            }
        }
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/vnd.android.package-archive"
            putExtra(Intent.EXTRA_STREAM, apkUri)
            clipData = ClipData.newUri(context.contentResolver, chooserTitle, apkUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(sendIntent, chooserTitle)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    fun openDownloadPage(context: Context, url: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    suspend fun getAllReleases(): Result<List<GithubRelease>> {
        return try {
            val releases = api.getReleases()
            Result.success(releases)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private companion object {
        const val UPDATE_DIRECTORY = "updates"
        const val SHARED_APK_DIRECTORY = "shared_apks"
        const val APK_PREFIX = "KaeruTrack-"
        const val SHARED_APK_PREFIX = "kaerutrack-"
        const val APK_SHARE_CACHE_MAX_AGE_MS = 24 * 60 * 60 * 1000L
    }
}
