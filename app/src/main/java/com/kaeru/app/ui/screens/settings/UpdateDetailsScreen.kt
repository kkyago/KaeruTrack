package com.kaeru.app.ui.screens.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kaeru.app.BuildConfig
import com.kaeru.app.R
import com.kaeru.app.data.utils.GithubRelease
import com.kaeru.app.data.utils.UpdateInstallStatus
import com.kaeru.app.data.utils.UpdateManager
import com.kaeru.app.tracking.TrackingViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.io.File
import java.text.DateFormat
import java.util.Date
import java.util.Locale

/**
 * In-app update screen, following Metrolist's update details layout: status headline,
 * wavy progress, version/size/date tiles, changelog and a single action button.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun UpdateDetailsScreen(
    viewModel: TrackingViewModel,
    onBack: () -> Unit
) {
    val release by viewModel.updateRelease.collectAsState()
    val lastUpdateCheck by viewModel.lastUpdateCheck.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val updateManager = remember { UpdateManager() }
    val installFailedMessage = stringResource(R.string.update_install_failed)
    val downloadFailedMessage = stringResource(R.string.update_download_failed)
    val checkFailedMessage = stringResource(R.string.update_check_failed)
    val rateLimitedMessage = stringResource(R.string.update_rate_limited)

    var isChecking by remember { mutableStateOf(false) }
    var downloadProgress by remember(release) { mutableStateOf<Int?>(null) }
    var downloadedFile by remember(release) {
        mutableStateOf(release?.let { updateManager.downloadedApk(context, it) })
    }
    var isInstalling by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var installerFailed by remember { mutableStateOf(false) }
    var pendingInstall by remember { mutableStateOf<File?>(null) }
    var downloadJob by remember { mutableStateOf<Job?>(null) }

    // The installer runs out of process, so its result arrives through UpdateInstallStatus.
    val installFailure by UpdateInstallStatus.failure.collectAsState()
    LaunchedEffect(installFailure) {
        if (installFailure != null) {
            installerFailed = true
            UpdateInstallStatus.clear()
        }
    }

    fun install(file: File) {
        errorMessage = null
        installerFailed = false
        isInstalling = true
        val started = updateManager.installApk(context, file)
        isInstalling = false
        if (!started) {
            errorMessage = installFailedMessage
        }
    }

    val installPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        val file = pendingInstall
        if (file != null && updateManager.canInstallPackages(context)) {
            install(file)
        }
        pendingInstall = null
    }

    fun startInstall(file: File) {
        errorMessage = null
        installerFailed = false
        if (updateManager.canInstallPackages(context)) {
            install(file)
        } else {
            // Same flow as Metrolist: ask for the "install unknown apps" grant first.
            pendingInstall = file
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            )
            val launched = runCatching { installPermissionLauncher.launch(intent) }.isSuccess
            if (!launched) {
                pendingInstall = null
                errorMessage = installFailedMessage
            }
        }
    }

    fun startDownload(target: GithubRelease) {
        if (downloadProgress != null) return
        errorMessage = null
        downloadProgress = 0
        downloadJob = scope.launch {
            try {
                val file = updateManager.downloadApk(context, target) { progress ->
                    downloadProgress = progress
                }.getOrThrow()
                downloadedFile = file
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                errorMessage = downloadFailedMessage
            } finally {
                downloadProgress = null
                downloadJob = null
            }
        }
    }

    fun check() {
        scope.launch {
            isChecking = true
            errorMessage = null
            val result = withContext(Dispatchers.IO) { updateManager.checkForUpdateResult() }
            result.fold(
                onSuccess = { found -> viewModel.setUpdateRelease(found) },
                onFailure = { error ->
                    errorMessage = if (error is HttpException && error.code() == 403) {
                        rateLimitedMessage
                    } else {
                        checkFailedMessage
                    }
                }
            )
            isChecking = false
        }
    }

    val current = release
    val downloading = downloadProgress != null
    val title = when {
        errorMessage != null -> stringResource(R.string.update_check_failed)
        isInstalling -> stringResource(R.string.update_installing)
        current != null -> stringResource(R.string.update_pending)
        isChecking -> stringResource(R.string.checking_for_updates)
        else -> stringResource(R.string.actual_latest)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        shapes = IconButtonDefaults.shapes(),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            val buttonModifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp)
                .heightIn(min = 56.dp)
            when {
                downloading -> {
                    OutlinedButton(
                        onClick = {
                            downloadJob?.cancel()
                            downloadJob = null
                            downloadProgress = null
                        },
                        modifier = buttonModifier,
                        shapes = ButtonDefaults.shapes(),
                    ) {
                        Text(stringResource(R.string.cancel))
                    }
                }

                downloadedFile != null -> {
                    Button(
                        enabled = !isInstalling,
                        onClick = { downloadedFile?.let { startInstall(it) } },
                        modifier = buttonModifier,
                        shapes = ButtonDefaults.shapes(),
                    ) {
                        Text(stringResource(R.string.install_update))
                    }
                }

                current != null -> {
                    Button(
                        onClick = { startDownload(current) },
                        modifier = buttonModifier,
                        shapes = ButtonDefaults.shapes(),
                    ) {
                        Text(stringResource(R.string.download_update))
                    }
                }

                else -> {
                    Button(
                        enabled = !isChecking,
                        onClick = { check() },
                        modifier = buttonModifier,
                        shapes = ButtonDefaults.shapes(),
                    ) {
                        Text(stringResource(R.string.check_for_updates))
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(text = title, style = MaterialTheme.typography.headlineLarge)

            if (isChecking || downloading || isInstalling) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (downloading) {
                        LinearWavyProgressIndicator(
                            progress = { (downloadProgress ?: 0) / 100f },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    if (isInstalling) {
                        Text(
                            text = stringResource(R.string.updates_installing_description),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            errorMessage?.let { message ->
                Text(
                    text = message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            if (installerFailed) {
                Text(
                    text = stringResource(R.string.update_installer_failed),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            if (current == null) {
                UpdateInfo(
                    version = BuildConfig.VERSION_NAME,
                    versionLabel = stringResource(R.string.updates_version),
                    details = listOf(
                        stringResource(R.string.updates_last_check) to
                            if (lastUpdateCheck > 0) {
                                DateFormat.getTimeInstance(DateFormat.SHORT)
                                    .format(Date(lastUpdateCheck))
                            } else {
                                ""
                            }
                    )
                )
            } else {
                UpdateInfo(
                    version = current.version,
                    versionLabel = stringResource(R.string.updates_version),
                    details = listOf(
                        stringResource(R.string.updates_size) to formatApkSize(current.apk?.size),
                        stringResource(R.string.updates_date) to current.releaseDate.substringBefore('T')
                    )
                )
                Text(
                    text = stringResource(R.string.changelog_title),
                    style = MaterialTheme.typography.headlineLarge
                )
                KaeruMarkdownText(
                    extractLocalizedChangelog(
                        current.body,
                        LocalLocale.current.platformLocale.language == "pt"
                    )
                )
            }
        }
    }
}

@Composable
private fun UpdateInfo(
    version: String,
    details: List<Pair<String, String>>,
    versionLabel: String
) {
    val outer = 24.dp
    val inner = 4.dp
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        InfoTile(
            label = versionLabel,
            value = version,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            shape = RoundedCornerShape(
                topStart = outer,
                topEnd = outer,
                bottomStart = inner,
                bottomEnd = inner
            ),
            modifier = Modifier.fillMaxWidth()
        )
        if (details.isNotEmpty()) {
            Row(
                modifier = Modifier.height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                details.forEachIndexed { index, (label, value) ->
                    InfoTile(
                        label = label,
                        value = value,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        shape = RoundedCornerShape(
                            topStart = inner,
                            topEnd = inner,
                            bottomStart = if (index == 0) outer else inner,
                            bottomEnd = if (index == details.lastIndex) outer else inner
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            }
        }
    }
}

@Composable
private fun InfoTile(
    label: String,
    value: String,
    containerColor: Color,
    contentColor: Color,
    shape: RoundedCornerShape,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(containerColor, shape)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = contentColor)
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            ),
            color = contentColor
        )
    }
}

private fun formatApkSize(bytes: Long?): String {
    if (bytes == null || bytes <= 0L) return ""
    val kilobytes = bytes / 1024.0
    return if (kilobytes < 1024.0) {
        String.format(Locale.getDefault(), "%.0f KB", kilobytes)
    } else {
        String.format(Locale.getDefault(), "%.1f MB", kilobytes / 1024.0)
    }
}
