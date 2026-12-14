package com.hushtone.app.update

import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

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
        assertEquals(UpdateCheckResult.NetworkError, result)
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
}
