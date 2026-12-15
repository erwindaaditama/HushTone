package com.hushtone.app.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.hushtone.app.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

internal class GitHubReleaseFetcher(private val apiClient: OkHttpClient) {

    fun fetchLatestUpdate(
        owner: String,
        repo: String,
        currentVersion: String
    ): UpdateCheckResult {
        return try {
            val latestRequest = buildApiRequest("https://api.github.com/repos/$owner/$repo/releases/latest")
            apiClient.newCall(latestRequest).execute().use { response ->
                when (response.code) {
                    in 200..299 -> {
                        val body = response.body
                            ?: return UpdateCheckResult.NetworkError("Empty GitHub API response")
                        val dto = GitHubReleaseJsonParser.parseRelease(body.source())
                        if (!dto.draft && !dto.prerelease) {
                            if (dto.tagName.isBlank()) {
                                return UpdateCheckResult.NetworkError("GitHub response missing tag_name")
                            }
                            GitHubUpdateRepository.evaluateReleaseDto(
                                dto = dto,
                                owner = owner,
                                repo = repo,
                                currentVersion = currentVersion
                            )
                        } else {
                            fetchRecentReleasesFromApi(owner, repo, currentVersion)
                        }
                    }

                    404 -> fetchRecentReleasesFromApi(owner, repo, currentVersion)
                    403, 429, in 500..599 -> fetchViaGitHubWebFallback(
                        owner = owner,
                        repo = repo,
                        currentVersion = currentVersion,
                        triggerStatus = response.code
                    )

                    else -> UpdateCheckResult.NetworkError("HTTP ${response.code}")
                }
            }
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            UpdateCheckResult.NetworkError(formatThrowableDetail(t))
        }
    }

    private fun fetchRecentReleasesFromApi(
        owner: String,
        repo: String,
        currentVersion: String
    ): UpdateCheckResult {
        val recentRequest = buildApiRequest("https://api.github.com/repos/$owner/$repo/releases?per_page=5")
        return apiClient.newCall(recentRequest).execute().use { response ->
            when (response.code) {
                in 200..299 -> {
                    val body = response.body
                        ?: return UpdateCheckResult.NetworkError("Empty GitHub releases response")
                    val releases = GitHubReleaseJsonParser.parseReleaseList(body.source())
                    val dto = releases.firstOrNull { !it.draft && !it.prerelease && it.tagName.isNotBlank() }
                        ?: return UpdateCheckResult.UpToDate(latestVersion = null)
                    GitHubUpdateRepository.evaluateReleaseDto(
                        dto = dto,
                        owner = owner,
                        repo = repo,
                        currentVersion = currentVersion
                    )
                }

                403, 429, in 500..599 -> fetchViaGitHubWebFallback(
                    owner = owner,
                    repo = repo,
                    currentVersion = currentVersion,
                    triggerStatus = response.code
                )

                404 -> UpdateCheckResult.NetworkError("HTTP 404 (repo not found or private)")
                else -> UpdateCheckResult.NetworkError("HTTP ${response.code}")
            }
        }
    }

    private fun fetchViaGitHubWebFallback(
        owner: String,
        repo: String,
        currentVersion: String,
        triggerStatus: Int
    ): UpdateCheckResult {
        val webRequest = Request.Builder()
            .url("https://github.com/$owner/$repo/releases/latest")
            .cacheControl(CacheControl.FORCE_NETWORK)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "text/html,application/xhtml+xml")
            .build()

        return apiClient.newCall(webRequest).execute().use { response ->
            if (!response.isSuccessful) {
                return UpdateCheckResult.NetworkError(
                    "HTTP $triggerStatus; web check HTTP ${response.code}"
                )
            }
            val finalUrl = response.request.url.toString()
            val tag = GitHubWebFallbackParser.extractTagFromReleaseUrl(finalUrl)
            if (tag.isNullOrBlank()) {
                return if (finalUrl.contains("/releases")) {
                    UpdateCheckResult.UpToDate(latestVersion = null)
                } else {
                    UpdateCheckResult.NetworkError("HTTP $triggerStatus; unexpected redirect")
                }
            }

            val normalized = ReleaseVersionComparator.normalizeTag(tag)
            if (!ReleaseVersionComparator.isNewerVersion(tag, currentVersion)) {
                return UpdateCheckResult.UpToDate(latestVersion = normalized)
            }

            val assets = fetchApkAssetsFromExpandedHtml(owner, repo, tag)
            val dto = GitHubReleaseDto(
                tagName = tag,
                name = "HushTone v$normalized",
                htmlUrl = finalUrl,
                assets = assets
            )
            GitHubUpdateRepository.evaluateReleaseDto(
                dto = dto,
                owner = owner,
                repo = repo,
                currentVersion = currentVersion
            )
        }
    }

    private fun fetchApkAssetsFromExpandedHtml(
        owner: String,
        repo: String,
        tag: String
    ): List<GitHubAssetDto> {
        return runCatching {
            val encodedTag = URLEncoder.encode(tag, "UTF-8").replace("+", "%20")
            val request = Request.Builder()
                .url("https://github.com/$owner/$repo/releases/expanded_assets/$encodedTag")
                .cacheControl(CacheControl.FORCE_NETWORK)
                .header("User-Agent", USER_AGENT)
                .header("Accept", "text/html")
                .build()
            apiClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use emptyList()
                val html = response.body?.string().orEmpty()
                GitHubWebFallbackParser.extractApkAssetsFromExpandedAssetsHtml(html, owner, repo)
            }
        }.getOrDefault(emptyList())
    }

    private fun buildApiRequest(url: String): Request {
        return Request.Builder()
            .url(url)
            .cacheControl(CacheControl.FORCE_NETWORK)
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", USER_AGENT)
            .build()
    }

    private fun formatThrowableDetail(t: Throwable): String {
        val name = t::class.simpleName ?: "NetworkError"
        val msg = t.message?.trim()?.takeIf { it.isNotEmpty() }
        return if (msg != null) "$name: $msg" else name
    }

    private companion object {
        const val USER_AGENT = "HushTone-Android-Updater"
    }
}

internal class GitHubUpdateRepository(private val appContext: Context) {

    private val apiClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    private val downloadClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    private val releaseFetcher by lazy { GitHubReleaseFetcher(apiClient) }

    fun isConfigured(): Boolean = parseOwnerRepo(BuildConfig.GITHUB_REPO) != null

    suspend fun fetchLatestUpdate(
        currentVersion: String = BuildConfig.VERSION_NAME
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val (owner, repo) = parseOwnerRepo(BuildConfig.GITHUB_REPO)
            ?: return@withContext UpdateCheckResult.Unconfigured

        releaseFetcher.fetchLatestUpdate(
            owner = owner,
            repo = repo,
            currentVersion = currentVersion
        )
    }

    fun downloadApk(release: ReleaseInfo): Flow<DownloadProgress> = flow {
        val url = release.apkDownloadUrl ?: throw IOException("Missing APK asset download URL")
        val updatesDir = File(appContext.cacheDir, "updates").apply { mkdirs() }
        updatesDir.listFiles()?.forEach { oldFile ->
            if (oldFile.isFile) oldFile.delete()
        }

        val safeFileName = (release.apkFileName ?: "hushtone-v${release.versionName}.apk")
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .let { if (it.endsWith(".apk", ignoreCase = true)) it else "$it.apk" }
        val tempFile = File(updatesDir, "$safeFileName.tmp")
        val finalFile = File(updatesDir, safeFileName)

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "HushTone-Android-Updater")
            .build()

        val call = downloadClient.newCall(request)
        try {
            val response = call.execute()
            if (!response.isSuccessful) {
                response.close()
                throw IOException("HTTP ${response.code}")
            }

            val body = response.body ?: run {
                response.close()
                throw IOException("Empty download response")
            }

            body.use { responseBody ->
                val reportedLength = responseBody.contentLength().takeIf { it > 0L } ?: release.apkSizeBytes
                val buffer = ByteArray(16 * 1024)
                var downloaded = 0L
                var lastEmitMs = 0L

                emit(DownloadProgress.InProgress(downloadedBytes = 0L, totalBytes = reportedLength))

                responseBody.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        while (currentCoroutineContext().isActive) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read

                            val now = System.currentTimeMillis()
                            if (now - lastEmitMs >= 75L) {
                                lastEmitMs = now
                                emit(DownloadProgress.InProgress(downloaded, reportedLength))
                            }
                        }
                    }
                }

                if (!currentCoroutineContext().isActive) {
                    tempFile.delete()
                    return@flow
                }

                if (downloaded <= 0L || (reportedLength > 0L && downloaded < reportedLength)) {
                    tempFile.delete()
                    throw IOException("Incomplete APK download")
                }

                emit(DownloadProgress.InProgress(downloaded, maxOf(reportedLength, downloaded)))
            }

            if (finalFile.exists()) finalFile.delete()
            if (!tempFile.renameTo(finalFile)) {
                tempFile.copyTo(finalFile, overwrite = true)
                tempFile.delete()
            }

            emit(DownloadProgress.Completed(finalFile))
        } catch (t: Throwable) {
            call.cancel()
            tempFile.delete()
            throw t
        }
    }.flowOn(Dispatchers.IO)

    fun canRequestPackageInstalls(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            appContext.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun createInstallIntent(apkFile: File): Intent {
        val uri = FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            apkFile
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun createUnknownSourcesSettingsIntent(): Intent? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${appContext.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            null
        }
    }

    fun createOpenReleasePageIntent(url: String): Intent {
        return Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    internal companion object {
        fun evaluateReleaseDto(
            dto: GitHubReleaseDto,
            owner: String,
            repo: String,
            currentVersion: String
        ): UpdateCheckResult {
            if (dto.tagName.isBlank()) {
                return UpdateCheckResult.NetworkError("GitHub response missing tag_name")
            }
            val normalizedVersion = ReleaseVersionComparator.normalizeTag(dto.tagName)
            if (!ReleaseVersionComparator.isNewerVersion(dto.tagName, currentVersion)) {
                return UpdateCheckResult.UpToDate(latestVersion = normalizedVersion)
            }

            val apkAsset = selectBestApkAsset(dto.assets)
            val cleanTitle = dto.name?.trim()?.takeIf { it.isNotEmpty() } ?: "HushTone v$normalizedVersion"
            val cleanNotes = formatReleaseNotes(dto.body.orEmpty())

            return UpdateCheckResult.Available(
                ReleaseInfo(
                    versionName = normalizedVersion,
                    tagName = dto.tagName.trim(),
                    title = cleanTitle,
                    releaseNotes = cleanNotes,
                    htmlUrl = dto.htmlUrl.trim().ifEmpty { "https://github.com/$owner/$repo/releases/latest" },
                    apkDownloadUrl = apkAsset?.browserDownloadUrl?.trim()?.takeIf { it.isNotEmpty() },
                    apkFileName = apkAsset?.name?.trim()?.takeIf { it.isNotEmpty() },
                    apkSizeBytes = apkAsset?.size ?: 0L
                )
            )
        }

        fun selectBestApkAsset(assets: List<GitHubAssetDto>): GitHubAssetDto? {
            val apkAssets = assets.filter {
                it.name.endsWith(".apk", ignoreCase = true) ||
                    it.contentType.equals("application/vnd.android.package-archive", ignoreCase = true)
            }
            if (apkAssets.isEmpty()) return null
            if (apkAssets.size == 1) return apkAssets.first()

            for (abi in Build.SUPPORTED_ABIS ?: emptyArray()) {
                apkAssets.firstOrNull { it.name.contains(abi, ignoreCase = true) }?.let { return it }
            }
            apkAssets.firstOrNull { it.name.contains("universal", ignoreCase = true) }?.let { return it }
            apkAssets.firstOrNull { it.name.contains("release", ignoreCase = true) }?.let { return it }
            return apkAssets.first()
        }

        private fun parseOwnerRepo(raw: String): Pair<String, String>? {
            val trimmed = raw.trim()
                .removePrefix("https://github.com/")
                .removePrefix("http://github.com/")
                .trim('/')
            if (trimmed.isEmpty()) return null
            val parts = trimmed.split('/').filter { it.isNotBlank() }
            if (parts.size < 2) return null
            return parts[0] to parts[1].removeSuffix(".git")
        }

        private fun formatReleaseNotes(rawBody: String): String {
            if (rawBody.isBlank()) return ""
            return rawBody.lineSequence()
                .map { line ->
                    line.trimEnd()
                        .replace(Regex("^#{1,6}\\s+"), "")
                        .replace("**", "")
                        .replace("__", "")
                        .replace(Regex("^-\\s+"), "• ")
                        .replace(Regex("^\\*\\s+"), "• ")
                }
                .joinToString("\n")
                .trim()
        }
    }
}
