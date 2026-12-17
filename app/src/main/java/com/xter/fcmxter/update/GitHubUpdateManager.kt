package com.xter.fcmxter.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.xter.fcmxter.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class GitHubReleaseInfo(
    val tagName: String,
    val normalizedVersion: String,
    val releaseName: String,
    val changelog: String,
    val apkName: String,
    val apkDownloadUrl: String,
    val apkSizeBytes: Long,
    val htmlUrl: String
)

sealed class OtaUpdateState {
    data object Idle : OtaUpdateState()
    data object Checking : OtaUpdateState()
    data class UpToDate(val currentVersion: String) : OtaUpdateState()
    data class UpdateAvailable(val release: GitHubReleaseInfo) : OtaUpdateState()
    data class Downloading(
        val release: GitHubReleaseInfo,
        val progress: Float,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : OtaUpdateState()
    data class ReadyToInstall(val release: GitHubReleaseInfo, val apkFile: File) : OtaUpdateState()
    data class Error(val message: String) : OtaUpdateState()
}

object GitHubUpdateManager {

    const val LATEST_RELEASE_API = "https://api.github.com/repos/xTer-Inc/FCM-xTer/releases/latest"
    const val RELEASES_PAGE_URL = "https://github.com/xTer-Inc/FCM-xTer/releases"
    private const val UPDATES_DIR = "updates"
    private const val PREFS_OTA_PROMPTED = "fcm_xter_ota_unknown_source_prefs"
    private const val KEY_UNKNOWN_SOURCE_PROMPTED = "ota_unknown_source_prompted_v1219"

    fun normalizeVersion(rawVersion: String): String {
        return rawVersion.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .trim()
    }

    fun parseSemverTriplet(rawVersion: String): Triple<Int, Int, Int> {
        val parts = normalizeVersion(rawVersion)
            .split('.')
            .mapNotNull { it.takeWhile(Char::isDigit).toIntOrNull() }
        return Triple(
            parts.getOrElse(0) { 0 },
            parts.getOrElse(1) { 0 },
            parts.getOrElse(2) { 0 }
        )
    }

    fun isNewerVersion(remoteTag: String, currentVersion: String = BuildConfig.VERSION_NAME): Boolean {
        val (rMaj, rMin, rPatch) = parseSemverTriplet(remoteTag)
        val (cMaj, cMin, cPatch) = parseSemverTriplet(currentVersion)
        if (rMaj != cMaj) return rMaj > cMaj
        if (rMin != cMin) return rMin > cMin
        return rPatch > cPatch
    }

    fun cleanOldApkUpdates(context: Context) {
        runCatching {
            val dirs = listOfNotNull(
                File(context.cacheDir, UPDATES_DIR),
                context.cacheDir,
                context.externalCacheDir?.let { File(it, UPDATES_DIR) },
                context.externalCacheDir
            )
            dirs.forEach { dir ->
                if (dir.exists() && dir.isDirectory) {
                    dir.listFiles()?.forEach { file ->
                        if (file.isFile && file.name.endsWith(".apk", ignoreCase = true)) {
                            file.delete()
                        }
                    }
                }
            }
        }
    }

    suspend fun fetchLatestRelease(): Result<GitHubReleaseInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val url = URL(LATEST_RELEASE_API)
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "FCM-xTer/${BuildConfig.VERSION_NAME}")
            }
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    throw IllegalStateException("HTTP $code")
                }
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                val tagName = json.optString("tag_name", "").trim()
                if (tagName.isBlank()) {
                    throw IllegalStateException("Missing release tag")
                }
                val releaseName = json.optString("name", tagName).ifBlank { tagName }
                val changelog = json.optString("body", "").trim()
                val htmlUrl = json.optString("html_url", RELEASES_PAGE_URL)

                var apkName = ""
                var apkUrl = ""
                var apkSize = 0L
                val assets = json.optJSONArray("assets")
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        val name = asset.optString("name", "")
                        if (name.endsWith(".apk", ignoreCase = true)) {
                            apkName = name
                            apkUrl = asset.optString("browser_download_url", "")
                            apkSize = asset.optLong("size", 0L)
                            break
                        }
                    }
                }

                GitHubReleaseInfo(
                    tagName = tagName,
                    normalizedVersion = normalizeVersion(tagName),
                    releaseName = releaseName,
                    changelog = changelog,
                    apkName = apkName,
                    apkDownloadUrl = apkUrl,
                    apkSizeBytes = apkSize,
                    htmlUrl = htmlUrl
                )
            } finally {
                conn.disconnect()
            }
        }
    }

    suspend fun downloadApk(
        context: Context,
        release: GitHubReleaseInfo,
        onProgress: (progress: Float, downloaded: Long, total: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            if (release.apkDownloadUrl.isBlank()) {
                throw IllegalStateException("No APK asset attached to ${release.tagName}")
            }

            cleanOldApkUpdates(context)

            val updatesDir = File(context.cacheDir, UPDATES_DIR).apply { mkdirs() }
            val safeFileName = release.apkName
                .ifBlank { "FCM-xTer-v${release.normalizedVersion}.apk" }
                .replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val targetFile = File(updatesDir, safeFileName)
            if (targetFile.exists()) {
                targetFile.delete()
            }

            var currentUrl = release.apkDownloadUrl
            var connection: HttpURLConnection? = null
            var redirects = 0
            while (redirects < 5) {
                val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    setRequestProperty("User-Agent", "FCM-xTer/${BuildConfig.VERSION_NAME}")
                }
                val status = conn.responseCode
                if (status in 300..399) {
                    val location = conn.getHeaderField("Location")
                    conn.disconnect()
                    if (location.isNullOrBlank()) {
                        throw IllegalStateException("Redirect without location")
                    }
                    currentUrl = location
                    redirects++
                } else {
                    connection = conn
                    break
                }
            }

            val finalConn = connection ?: throw IllegalStateException("Too many redirects")
            try {
                if (finalConn.responseCode !in 200..299) {
                    throw IllegalStateException("HTTP ${finalConn.responseCode}")
                }
                val contentLength = finalConn.contentLengthLong.takeIf { it > 0L }
                    ?: release.apkSizeBytes.takeIf { it > 0L }
                    ?: -1L

                finalConn.inputStream.use { input ->
                    FileOutputStream(targetFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var downloaded = 0L
                        var lastEmit = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            val now = System.currentTimeMillis()
                            if (now - lastEmit >= 120L || downloaded == contentLength) {
                                lastEmit = now
                                val progress = if (contentLength > 0L) {
                                    (downloaded.toFloat() / contentLength.toFloat()).coerceIn(0f, 1f)
                                } else {
                                    0f
                                }
                                onProgress(progress, downloaded, contentLength)
                            }
                        }
                        output.flush()
                    }
                }
            } finally {
                finalConn.disconnect()
            }

            if (!targetFile.exists() || targetFile.length() == 0L) {
                throw IllegalStateException("Downloaded APK is empty")
            }
            targetFile
        }
    }

    fun canRequestPackageInstalls(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(true)
        } else {
            true
        }
    }

    fun openInstallUnknownAppsSettings(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun launchApkInstaller(context: Context, apkFile: File): Boolean {
        if (!apkFile.exists()) return false
        val prefs = context.getSharedPreferences(PREFS_OTA_PROMPTED, Context.MODE_PRIVATE)
        val alreadyPrompted = prefs.getBoolean(KEY_UNKNOWN_SOURCE_PROMPTED, false)

        if (!canRequestPackageInstalls(context) && !alreadyPrompted) {
            prefs.edit().putBoolean(KEY_UNKNOWN_SOURCE_PROMPTED, true).apply()
            openInstallUnknownAppsSettings(context)
            return false
        }

        return runCatching {
            val apkUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openBrowserDownload(context: Context, downloadUrl: String): Boolean {
        val targetUrl = downloadUrl.ifBlank { RELEASES_PAGE_URL }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
