package com.hushtone.app.update

import com.squareup.moshi.JsonReader
import okhttp3.ResponseBody
import okio.BufferedSource
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.Path
import retrofit2.http.Query

internal data class GitHubReleaseDto(
    val tagName: String = "",
    val name: String? = null,
    val body: String? = null,
    val htmlUrl: String = "",
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val assets: List<GitHubAssetDto> = emptyList()
)

internal data class GitHubAssetDto(
    val name: String = "",
    val contentType: String? = null,
    val size: Long = 0L,
    val browserDownloadUrl: String = ""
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
    ): ResponseBody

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
    ): ResponseBody
}

internal object GitHubReleaseJsonParser {

    fun parseRelease(source: BufferedSource): GitHubReleaseDto {
        val reader = JsonReader.of(source)
        return readReleaseObject(reader)
    }

    fun parseReleaseList(source: BufferedSource): List<GitHubReleaseDto> {
        val reader = JsonReader.of(source)
        val releases = mutableListOf<GitHubReleaseDto>()
        reader.beginArray()
        while (reader.hasNext()) {
            if (reader.peek() == JsonReader.Token.NULL) {
                reader.nextNull<Any?>()
            } else {
                releases.add(readReleaseObject(reader))
            }
        }
        reader.endArray()
        return releases
    }

    private fun readReleaseObject(reader: JsonReader): GitHubReleaseDto {
        var tagName = ""
        var name: String? = null
        var body: String? = null
        var htmlUrl = ""
        var draft = false
        var prerelease = false
        var assets = emptyList<GitHubAssetDto>()

        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "tag_name" -> tagName = readNullableString(reader).orEmpty()
                "name" -> name = readNullableString(reader)
                "body" -> body = readNullableString(reader)
                "html_url" -> htmlUrl = readNullableString(reader).orEmpty()
                "draft" -> draft = readBooleanOrDefault(reader, false)
                "prerelease" -> prerelease = readBooleanOrDefault(reader, false)
                "assets" -> assets = readAssetArray(reader)
                else -> reader.skipValue()
            }
        }
        reader.endObject()

        return GitHubReleaseDto(
            tagName = tagName,
            name = name,
            body = body,
            htmlUrl = htmlUrl,
            draft = draft,
            prerelease = prerelease,
            assets = assets
        )
    }

    private fun readAssetArray(reader: JsonReader): List<GitHubAssetDto> {
        if (reader.peek() == JsonReader.Token.NULL) {
            reader.nextNull<Any?>()
            return emptyList()
        }
        val list = mutableListOf<GitHubAssetDto>()
        reader.beginArray()
        while (reader.hasNext()) {
            if (reader.peek() == JsonReader.Token.NULL) {
                reader.nextNull<Any?>()
            } else {
                list.add(readAssetObject(reader))
            }
        }
        reader.endArray()
        return list
    }

    private fun readAssetObject(reader: JsonReader): GitHubAssetDto {
        var name = ""
        var contentType: String? = null
        var size = 0L
        var browserDownloadUrl = ""

        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "name" -> name = readNullableString(reader).orEmpty()
                "content_type" -> contentType = readNullableString(reader)
                "size" -> size = readLongOrDefault(reader, 0L)
                "browser_download_url" -> browserDownloadUrl = readNullableString(reader).orEmpty()
                else -> reader.skipValue()
            }
        }
        reader.endObject()

        return GitHubAssetDto(
            name = name,
            contentType = contentType,
            size = size,
            browserDownloadUrl = browserDownloadUrl
        )
    }

    private fun readNullableString(reader: JsonReader): String? {
        return if (reader.peek() == JsonReader.Token.NULL) {
            reader.nextNull<Any?>()
            null
        } else {
            reader.nextString()
        }
    }

    private fun readBooleanOrDefault(reader: JsonReader, default: Boolean): Boolean {
        return if (reader.peek() == JsonReader.Token.NULL) {
            reader.nextNull<Any?>()
            default
        } else {
            reader.nextBoolean()
        }
    }

    private fun readLongOrDefault(reader: JsonReader, default: Long): Long {
        return if (reader.peek() == JsonReader.Token.NULL) {
            reader.nextNull<Any?>()
            default
        } else {
            reader.nextLong()
        }
    }
}
