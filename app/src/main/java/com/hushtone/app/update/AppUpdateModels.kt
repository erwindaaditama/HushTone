package com.hushtone.app.update

import java.io.File

data class ReleaseInfo(
    val versionName: String,
    val tagName: String,
    val title: String,
    val releaseNotes: String,
    val htmlUrl: String,
    val apkDownloadUrl: String?,
    val apkFileName: String?,
    val apkSizeBytes: Long
)

enum class UpdateErrorType {
    NETWORK,
    DOWNLOAD
}

sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data class UpToDate(val latestVersion: String? = null) : UpdateUiState
    data class Unconfigured(val showPrompt: Boolean = false) : UpdateUiState
    data class Available(
        val release: ReleaseInfo,
        val showPrompt: Boolean = true
    ) : UpdateUiState

    data class Downloading(
        val release: ReleaseInfo,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : UpdateUiState

    data class ReadyToInstall(
        val release: ReleaseInfo,
        val apkFile: File,
        val requiresUnknownSourcesPermission: Boolean,
        val showPrompt: Boolean = true
    ) : UpdateUiState

    data class Error(
        val errorType: UpdateErrorType,
        val release: ReleaseInfo? = null,
        val errorDetail: String? = null,
        val showPrompt: Boolean = true
    ) : UpdateUiState
}

internal sealed interface UpdateCheckResult {
    data object Unconfigured : UpdateCheckResult
    data class UpToDate(val latestVersion: String? = null) : UpdateCheckResult
    data class Available(val release: ReleaseInfo) : UpdateCheckResult
    data class NetworkError(val detail: String? = null) : UpdateCheckResult
}

internal sealed interface DownloadProgress {
    data class InProgress(val downloadedBytes: Long, val totalBytes: Long) : DownloadProgress
    data class Completed(val file: File) : DownloadProgress
}

internal object ReleaseVersionComparator {
    fun normalizeTag(raw: String): String {
        return raw.trim().removePrefix("v").removePrefix("V")
    }

    fun isNewerVersion(remoteTag: String, currentVersion: String): Boolean {
        val remoteNormalized = normalizeTag(remoteTag)
        val currentNormalized = normalizeTag(currentVersion)
        if (remoteNormalized.isEmpty() || remoteNormalized == currentNormalized) return false

        val remoteBase = remoteNormalized.substringBefore('-').substringBefore('+')
        val currentBase = currentNormalized.substringBefore('-').substringBefore('+')

        val remoteParts = parseNumericParts(remoteBase)
        val currentParts = parseNumericParts(currentBase)
        if (remoteParts.isEmpty() || currentParts.isEmpty()) {
            return remoteNormalized != currentNormalized
        }

        val maxLen = maxOf(remoteParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (r != c) return r > c
        }

        val remoteHasPre = remoteNormalized.contains('-')
        val currentHasPre = currentNormalized.contains('-')
        return !remoteHasPre && currentHasPre
    }

    private fun parseNumericParts(version: String): List<Int> {
        return version.split('.')
            .mapNotNull { segment ->
                val digits = segment.takeWhile { it.isDigit() }
                digits.toIntOrNull()
            }
    }
}
