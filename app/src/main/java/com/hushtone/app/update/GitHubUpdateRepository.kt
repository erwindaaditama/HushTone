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
import okhttp3.OkHttpClient
import okhttp3.Request
import retrofit2.HttpException
import retrofit2.Retrofit
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit

internal class GitHubUpdateRepository(private val appContext: Context) {

    private val apiClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val downloadClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val releaseApi: GitHubReleaseApi = Retrofit.Builder()
        .baseUrl("https://api.github.com/")
        .client(apiClient)
        .build()
        .create(GitHubReleaseApi::class.java)

    fun isConfigured(): Boolean = parseOwnerRepo(BuildConfig.GITHUB_REPO) != null

    suspend fun fetchLatestUpdate(
        currentVersion: String = BuildConfig.VERSION_NAME
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val (owner, repo) = parseOwnerRepo(BuildConfig.GITHUB_REPO)
            ?: return@withContext UpdateCheckResult.Unconfigured

        runCatching {
            val dto = fetchBestReleaseDto(owner = owner, repo = repo)
                ?: return@withContext UpdateCheckResult.UpToDate(latestVersion = null)
            evaluateReleaseDto(
                dto = dto,
                owner = owner,
                repo = repo,
                currentVersion = currentVersion
            )
        }.getOrElse { throwable ->
            if (throwable is CancellationException) throw throwable
            UpdateCheckResult.NetworkError
        }
    }

    private suspend fun fetchBestReleaseDto(owner: String, repo: String): GitHubReleaseDto? {
        return try {
            val latest = releaseApi.getLatestRelease(owner = owner, repo = repo).use { body ->
                GitHubReleaseJsonParser.parseRelease(body.source())
            }
            if (!latest.draft && !latest.prerelease) {
                if (latest.tagName.isBlank()) {
                    throw IOException("GitHub release missing tag_name")
                }
                latest
            } else {
                findFirstPublishedRelease(owner, repo)
            }
        } catch (http: HttpException) {
            if (http.code() == 404) {
                findFirstPublishedRelease(owner, repo)
            } else {
                throw http
            }
        }
    }

    private suspend fun findFirstPublishedRelease(owner: String, repo: String): GitHubReleaseDto? {
        val recent = releaseApi.getRecentReleases(owner = owner, repo = repo).use { body ->
            GitHubReleaseJsonParser.parseReleaseList(body.source())
        }
        return recent.firstOrNull { !it.draft && !it.prerelease && it.tagName.isNotBlank() }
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
                return UpdateCheckResult.NetworkError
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
