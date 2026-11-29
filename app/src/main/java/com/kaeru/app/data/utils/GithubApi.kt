package com.kaeru.app.data.utils

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.GET

@Serializable
data class GithubReleaseAsset(
    val name: String,
    @SerialName("browser_download_url") val downloadUrl: String,
    val size: Long = 0L,
    @SerialName("content_type") val contentType: String = ""
)

@Serializable
data class GithubRelease(
    @SerialName("tag_name") val tagName: String,
    @SerialName("html_url") val htmlUrl: String,
    @SerialName("body") val body: String,
    @SerialName("published_at") val releaseDate: String,
    @SerialName("assets") val assets: List<GithubReleaseAsset> = emptyList()
) {
    val version: String get() = tagName.removePrefix("v")

    /** The installable package published with the release, if any. */
    val apk: GithubReleaseAsset?
        get() = assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
}

interface GithubApi {
    @GET("repos/kkyago/KaeruTrack/releases/latest")
    suspend fun getLatestRelease(): GithubRelease

    @GET("repos/kkyago/KaeruTrack/releases")
    suspend fun getReleases(): List<GithubRelease>
}
