package com.hushtone.app.update

import com.squareup.moshi.JsonReader
import okio.BufferedSource
import java.net.URLDecoder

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

internal object GitHubWebFallbackParser {
    private val RELEASE_TAG_REGEX = Regex("/releases/tag/([^/?#]+)")
    private val HREF_REGEX = Regex("href\\s*=\\s*[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)

    fun extractTagFromReleaseUrl(url: String): String? {
        val match = RELEASE_TAG_REGEX.find(url) ?: return null
        val encoded = match.groupValues.getOrNull(1)?.trim().orEmpty()
        if (encoded.isEmpty()) return null
        return runCatching { URLDecoder.decode(encoded, "UTF-8") }.getOrDefault(encoded)
    }

    fun extractApkAssetsFromExpandedAssetsHtml(
        html: String,
        owner: String,
        repo: String
    ): List<GitHubAssetDto> {
        if (html.isBlank()) return emptyList()
        val expectedPrefix = "/$owner/$repo/releases/download/"
        val seenUrls = linkedSetOf<String>()
        val results = mutableListOf<GitHubAssetDto>()

        HREF_REGEX.findAll(html).forEach { match ->
            val rawHref = match.groupValues[1].trim()
            val pathOnly = rawHref.substringBefore('?').substringBefore('#')
            if (!pathOnly.endsWith(".apk", ignoreCase = true)) return@forEach

            val downloadUrl = when {
                rawHref.startsWith("https://", ignoreCase = true) ||
                    rawHref.startsWith("http://", ignoreCase = true) -> rawHref
                rawHref.startsWith(expectedPrefix, ignoreCase = true) -> "https://github.com$rawHref"
                rawHref.startsWith("/") && rawHref.contains("/releases/download/", ignoreCase = true) ->
                    "https://github.com$rawHref"
                else -> return@forEach
            }
            if (!seenUrls.add(downloadUrl)) return@forEach

            val rawFileName = pathOnly.substringAfterLast('/')
            val fileName = runCatching { URLDecoder.decode(rawFileName, "UTF-8") }.getOrDefault(rawFileName)
            results.add(
                GitHubAssetDto(
                    name = fileName,
                    contentType = "application/vnd.android.package-archive",
                    size = 0L,
                    browserDownloadUrl = downloadUrl
                )
            )
        }
        return results
    }
}
