package com.hushtone.app.update

import com.squareup.moshi.Json
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.Path
import retrofit2.http.Query

internal data class GitHubReleaseDto(
    @field:Json(name = "tag_name") val tagName: String = "",
    @field:Json(name = "name") val name: String? = null,
    @field:Json(name = "body") val body: String? = null,
    @field:Json(name = "html_url") val htmlUrl: String = "",
    @field:Json(name = "draft") val draft: Boolean = false,
    @field:Json(name = "prerelease") val prerelease: Boolean = false,
    @field:Json(name = "assets") val assets: List<GitHubAssetDto> = emptyList()
)

internal data class GitHubAssetDto(
    @field:Json(name = "name") val name: String = "",
    @field:Json(name = "content_type") val contentType: String? = null,
    @field:Json(name = "size") val size: Long = 0L,
    @field:Json(name = "browser_download_url") val browserDownloadUrl: String = ""
)

internal interface GitHubReleaseApi {
    @Headers(
        "Accept: application/vnd.github+json",
        "X-GitHub-Api-Version: 2022-11-28",
        "User-Agent: HushTone-Android-Updater",
        "Cache-Control: no-cache"
    )
    @GET("repos/{owner}/{repo}/releases/latest")
    suspend fun getLatestRelease(
        @Path("owner") owner: String,
        @Path("repo") repo: String
    ): GitHubReleaseDto

    @Headers(
        "Accept: application/vnd.github+json",
        "X-GitHub-Api-Version: 2022-11-28",
        "User-Agent: HushTone-Android-Updater",
        "Cache-Control: no-cache"
    )
    @GET("repos/{owner}/{repo}/releases")
    suspend fun getRecentReleases(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("per_page") perPage: Int = 5
    ): List<GitHubReleaseDto>
}
