package com.hushtone.app.update

import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class GitHubReleaseParserTest {

    @Test
    fun parseRelease_extractsSnakeCaseFieldsAndApkAsset_andDetectsUpdateFrom100To101() {
        val sampleJson = """
            {
              "url": "https://api.github.com/repos/erwindaaditama/HushTone/releases/12345",
              "id": 12345,
              "tag_name": "v1.0.1",
              "target_commitish": "main",
              "name": "HushTone v1.0.1",
              "draft": false,
              "prerelease": false,
              "author": { "login": "erwindaaditama", "id": 1 },
              "html_url": "https://github.com/erwindaaditama/HushTone/releases/tag/v1.0.1",
              "body": "## What's Changed\n- Fix TV bottom margin\n- Smooth spring selectors",
              "assets": [
                {
                  "name": "HushTone-v1.0.1-release.apk",
                  "content_type": "application/vnd.android.package-archive",
                  "size": 14567890,
                  "browser_download_url": "https://github.com/erwindaaditama/HushTone/releases/download/v1.0.1/HushTone-v1.0.1-release.apk"
                }
              ]
            }
        """.trimIndent()

        val dto = GitHubReleaseJsonParser.parseRelease(Buffer().writeUtf8(sampleJson))
        assertEquals("v1.0.1", dto.tagName)
        assertEquals("HushTone v1.0.1", dto.name)
        assertFalse(dto.draft)
        assertFalse(dto.prerelease)
        assertEquals(1, dto.assets.size)

        val resultFrom100 = GitHubUpdateRepository.evaluateReleaseDto(
            dto = dto,
            owner = "erwindaaditama",
            repo = "HushTone",
            currentVersion = "1.0.0"
        )
        assertTrue(resultFrom100 is UpdateCheckResult.Available)
        val available = resultFrom100 as UpdateCheckResult.Available
        assertEquals("1.0.1", available.release.versionName)
        assertEquals("v1.0.1", available.release.tagName)
        assertEquals(
            "https://github.com/erwindaaditama/HushTone/releases/download/v1.0.1/HushTone-v1.0.1-release.apk",
            available.release.apkDownloadUrl
        )
        assertEquals(14567890L, available.release.apkSizeBytes)

        val resultFrom101 = GitHubUpdateRepository.evaluateReleaseDto(
            dto = dto,
            owner = "erwindaaditama",
            repo = "HushTone",
            currentVersion = "1.0.1"
        )
        assertEquals(UpdateCheckResult.UpToDate(latestVersion = "1.0.1"), resultFrom101)
    }

    @Test
    fun evaluateReleaseDto_returnsNetworkErrorWhenTagNameIsBlank() {
        val blankDto = GitHubReleaseDto(tagName = "")
        val result = GitHubUpdateRepository.evaluateReleaseDto(
            dto = blankDto,
            owner = "erwindaaditama",
            repo = "HushTone",
            currentVersion = "1.0.0"
        )
        assertTrue(result is UpdateCheckResult.NetworkError)
        assertFalse((result as UpdateCheckResult.NetworkError).detail.isNullOrBlank())
    }

    @Test
    fun parseReleaseList_skipsNullAndParsesMultipleReleasesWithNullableFields() {
        val listJson = """
            [
              {
                "tag_name": "v1.0.2-rc1",
                "name": null,
                "body": null,
                "draft": false,
                "prerelease": true,
                "assets": null
              },
              {
                "tag_name": "v1.0.1",
                "name": "HushTone v1.0.1",
                "body": "Release notes",
                "draft": false,
                "prerelease": false,
                "assets": []
              }
            ]
        """.trimIndent()

        val list = GitHubReleaseJsonParser.parseReleaseList(Buffer().writeUtf8(listJson))
        assertEquals(2, list.size)
        assertTrue(list[0].prerelease)
        assertEquals("v1.0.1", list[1].tagName)
    }

    @Test
    fun fetcher_returnsUpToDateWhenLatest404AndReleasesEmpty() {
        val client = buildMockClient { url ->
            when {
                url.endsWith("/releases/latest") -> jsonResponse(404, """{"message":"Not Found"}""")
                url.contains("/releases?per_page=") -> jsonResponse(200, "[]")
                else -> error("Unexpected URL: $url")
            }
        }
        val result = GitHubReleaseFetcher(client).fetchLatestUpdate("erwindaaditama", "HushTone", "1.0.0")
        assertEquals(UpdateCheckResult.UpToDate(latestVersion = null), result)
    }

    @Test
    fun fetcher_returnsDiagnosticDetailWhenRepo404OnBothEndpoints() {
        val client = buildMockClient { url ->
            jsonResponse(404, """{"message":"Not Found"}""", requestUrl = url)
        }
        val result = GitHubReleaseFetcher(client).fetchLatestUpdate("erwindaaditama", "HushTone", "1.0.0")
        assertTrue(result is UpdateCheckResult.NetworkError)
        assertTrue((result as UpdateCheckResult.NetworkError).detail.orEmpty().contains("404"))
    }

    @Test
    fun fetcher_fallsBackToGitHubWebOnApiRateLimit403AndExtractsApk() {
        val client = buildMockClient { url ->
            when {
                url.endsWith("/releases/latest") && url.contains("api.github.com") ->
                    jsonResponse(403, """{"message":"API rate limit exceeded"}""", requestUrl = url)

                url == "https://github.com/erwindaaditama/HushTone/releases/latest" ->
                    Response.Builder()
                        .request(
                            okhttp3.Request.Builder()
                                .url("https://github.com/erwindaaditama/HushTone/releases/tag/v1.0.1")
                                .build()
                        )
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body("<html></html>".toResponseBody("text/html".toMediaType()))
                        .build()

                url == "https://github.com/erwindaaditama/HushTone/releases/expanded_assets/v1.0.1" ->
                    Response.Builder()
                        .request(okhttp3.Request.Builder().url(url).build())
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(
                            """
                            <ul>
                              <li><a href="/erwindaaditama/HushTone/releases/download/v1.0.1/HushTone-v1.0.1.apk">HushTone-v1.0.1.apk</a></li>
                            </ul>
                            """.trimIndent().toResponseBody("text/html".toMediaType())
                        )
                        .build()

                else -> error("Unexpected URL: $url")
            }
        }

        val result = GitHubReleaseFetcher(client).fetchLatestUpdate("erwindaaditama", "HushTone", "1.0.0")
        assertTrue(result is UpdateCheckResult.Available)
        val available = result as UpdateCheckResult.Available
        assertEquals("1.0.1", available.release.versionName)
        assertEquals(
            "https://github.com/erwindaaditama/HushTone/releases/download/v1.0.1/HushTone-v1.0.1.apk",
            available.release.apkDownloadUrl
        )
    }

    @Test
    fun fetcher_returnsThrowableDetailOnIoFailure() {
        val client = OkHttpClient.Builder()
            .addInterceptor(Interceptor { throw IOException("Unable to resolve host api.github.com") })
            .build()
        val result = GitHubReleaseFetcher(client).fetchLatestUpdate("erwindaaditama", "HushTone", "1.0.0")
        assertTrue(result is UpdateCheckResult.NetworkError)
        assertTrue((result as UpdateCheckResult.NetworkError).detail.orEmpty().contains("Unable to resolve host"))
    }

    private fun buildMockClient(handler: (String) -> Response): OkHttpClient {
        return OkHttpClient.Builder()
            .addInterceptor(
                Interceptor { chain ->
                    val request = chain.request()
                    handler(request.url.toString())
                }
            )
            .build()
    }

    private fun jsonResponse(
        code: Int,
        body: String,
        requestUrl: String = "https://api.github.com/repos/erwindaaditama/HushTone/releases/latest"
    ): Response {
        return Response.Builder()
            .request(okhttp3.Request.Builder().url(requestUrl).build())
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message("Status $code")
            .body(body.toResponseBody("application/json".toMediaType()))
            .build()
    }
}
