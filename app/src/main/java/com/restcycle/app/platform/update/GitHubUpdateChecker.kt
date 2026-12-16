package com.restcycle.app.platform.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale

data class ReleaseUpdateInfo(
    val latestVersion: String,
    val tagName: String,
    val apkDownloadUrl: String,
    val releasePageUrl: String
)

enum class InstallLaunchResult {
    LAUNCHED_INSTALLER,
    OPENED_PERMISSION_SETTINGS,
    FAILED
}

sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data class UpToDate(val currentVersion: String) : UpdateUiState
    data class UpdateAvailable(val info: ReleaseUpdateInfo) : UpdateUiState
    data class Downloading(
        val info: ReleaseUpdateInfo,
        val progressPercent: Int = 0,
        val downloadedBytes: Long = 0L,
        val totalBytes: Long = -1L
    ) : UpdateUiState

    data class ReadyToInstall(
        val info: ReleaseUpdateInfo,
        val apkFilePath: String,
        val needsInstallPermission: Boolean = false
    ) : UpdateUiState

    data object Error : UpdateUiState
}

/**
 * Checks GitHub Releases for a newer version of RestCycle, downloads the signed release APK
 * inside the app with live progress & cancellation, and launches Android's package installer
 * directly via FileProvider.
 */
object GitHubUpdateChecker {
    const val LATEST_RELEASE_API_URL =
        "https://api.github.com/repos/kicsirigo/RestCycle/releases/latest"
    const val FALLBACK_APK_URL =
        "https://github.com/kicsirigo/RestCycle/releases/latest/download/RestCycle-release.apk"
    const val FALLBACK_RELEASE_URL =
        "https://github.com/kicsirigo/RestCycle/releases/latest"
    const val APK_MIME_TYPE = "application/vnd.android.package-archive"
    private const val UPDATES_CACHE_DIR = "updates"
    private const val MAX_REDIRECTS = 5

    fun normalizeVersion(raw: String): String {
        return raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
            .trim()
    }

    fun isNewerVersion(installedVersion: String, remoteVersion: String): Boolean {
        val installedParts = parseVersionParts(installedVersion) ?: return false
        val remoteParts = parseVersionParts(remoteVersion) ?: return false
        val maxLen = maxOf(installedParts.size, remoteParts.size)
        for (i in 0 until maxLen) {
            val inst = installedParts.getOrElse(i) { 0 }
            val rem = remoteParts.getOrElse(i) { 0 }
            if (rem != inst) {
                return rem > inst
            }
        }
        return false
    }

    fun formatBytesMegabytes(bytes: Long): String {
        val mb = bytes.coerceAtLeast(0L) / (1024.0 * 1024.0)
        return String.format(Locale.US, "%.1f MB", mb)
    }

    private fun parseVersionParts(raw: String): List<Int>? {
        val normalized = normalizeVersion(raw)
        if (normalized.isEmpty()) return null
        val segments = normalized.split('.')
        val numbers = segments.map { it.toIntOrNull() ?: return null }
        return if (numbers.isEmpty()) null else numbers
    }

    private const val MAX_RELEASE_JSON_BYTES = 512 * 1024
    private const val MAX_APK_BYTES = 50L * 1024L * 1024L

    private val ALLOWED_GITHUB_HOSTS = setOf(
        "github.com",
        "api.github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com",
        "github-releases.githubusercontent.com"
    )

    fun isAllowedDownloadUrl(rawUrl: String, allowLoopbackForTests: Boolean = false): Boolean {
        val parsed = runCatching { URL(rawUrl) }.getOrNull() ?: return false
        val host = parsed.host.lowercase(Locale.US)
        if (allowLoopbackForTests && (host == "127.0.0.1" || host == "localhost")) {
            return parsed.protocol.equals("http", ignoreCase = true) ||
                parsed.protocol.equals("https", ignoreCase = true)
        }
        return parsed.protocol.equals("https", ignoreCase = true) && host in ALLOWED_GITHUB_HOSTS
    }

    fun parseReleaseJson(json: String): ReleaseUpdateInfo? {
        return try {
            val root = JSONObject(json)
            val tagName = root.optString("tag_name", "").trim()
            if (tagName.isEmpty()) return null
            val latestVersion = normalizeVersion(tagName)
            if (parseVersionParts(latestVersion) == null) return null

            val releasePageUrl = root.optString("html_url", "")
                .takeIf { isAllowedDownloadUrl(it) }
                ?: FALLBACK_RELEASE_URL

            val assets = root.optJSONArray("assets")
            var releaseApkUrl: String? = null
            var anyApkUrl: String? = null
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name", "")
                    val url = asset.optString("browser_download_url", "")
                    if (!isAllowedDownloadUrl(url)) continue
                    if (name.equals("RestCycle-release.apk", ignoreCase = true)) {
                        releaseApkUrl = url
                        break
                    }
                    if (anyApkUrl == null && name.endsWith(".apk", ignoreCase = true)) {
                        anyApkUrl = url
                    }
                }
            }

            ReleaseUpdateInfo(
                latestVersion = latestVersion,
                tagName = tagName,
                apkDownloadUrl = releaseApkUrl ?: anyApkUrl ?: FALLBACK_APK_URL,
                releasePageUrl = releasePageUrl
            )
        } catch (_: Exception) {
            null
        }
    }

    suspend fun checkForUpdate(installedVersion: String): UpdateUiState = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(LATEST_RELEASE_API_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6000
                readTimeout = 6000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "RestCycle-Android")
            }
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                return@withContext UpdateUiState.Error
            }
            val body = readBoundedUtf8(connection.inputStream, MAX_RELEASE_JSON_BYTES)
                ?: return@withContext UpdateUiState.Error
            val releaseInfo = parseReleaseJson(body) ?: return@withContext UpdateUiState.Error
            if (isNewerVersion(installedVersion, releaseInfo.latestVersion)) {
                UpdateUiState.UpdateAvailable(releaseInfo)
            } else {
                UpdateUiState.UpToDate(normalizeVersion(installedVersion))
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            UpdateUiState.Error
        } finally {
            connection?.disconnect()
        }
    }

    private fun readBoundedUtf8(stream: java.io.InputStream, maxBytes: Int): String? {
        stream.use { input ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(8 * 1024)
            var total = 0
            while (true) {
                val read = input.read(buf)
                if (read < 0) break
                total += read
                if (total > maxBytes) return null
                out.write(buf, 0, read)
            }
            return out.toString(Charsets.UTF_8.name())
        }
    }

    /**
     * Downloads the release APK into app-private cache (`cacheDir/updates/`) with redirect
     * handling, HTTPS + GitHub host allowlisting, size cap, signing verification,
     * cancellation cleanup, and throttled progress updates.
     */
    suspend fun downloadUpdateWithProgress(
        context: Context,
        info: ReleaseUpdateInfo,
        allowLoopbackForTests: Boolean = false,
        verifyApkSignature: Boolean = true,
        onProgress: (progressPercent: Int, downloadedBytes: Long, totalBytes: Long) -> Unit
    ): File? = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, UPDATES_CACHE_DIR).apply { mkdirs() }
        updatesDir.listFiles()?.forEach { old -> runCatching { old.delete() } }

        val finalFile = File(updatesDir, "RestCycle-v${info.latestVersion}.apk")
        val partFile = File(updatesDir, "RestCycle-v${info.latestVersion}.${java.util.UUID.randomUUID()}.apk.part")

        var connection: HttpURLConnection? = null
        try {
            connection = openFollowingRedirects(info.apkDownloadUrl, allowLoopbackForTests)
                ?: return@withContext null
            val totalBytes = connection.contentLengthLong
            if (totalBytes > MAX_APK_BYTES) {
                return@withContext null
            }
            var downloaded = 0L
            var lastReportedPct = -1
            var lastReportedBytes = 0L

            onProgress(0, 0L, totalBytes)

            connection.inputStream.use { input ->
                FileOutputStream(partFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        downloaded += read
                        if (downloaded > MAX_APK_BYTES) {
                            runCatching { partFile.delete() }
                            return@withContext null
                        }
                        output.write(buffer, 0, read)
                        val pct = if (totalBytes > 0L) {
                            ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                        } else {
                            0
                        }
                        if (pct != lastReportedPct || (downloaded - lastReportedBytes) >= 64 * 1024L) {
                            lastReportedPct = pct
                            lastReportedBytes = downloaded
                            onProgress(pct, downloaded, totalBytes)
                        }
                    }
                    output.flush()
                }
            }

            if (downloaded <= 0L || !partFile.exists()) {
                partFile.delete()
                return@withContext null
            }
            if (finalFile.exists()) {
                finalFile.delete()
            }
            if (!partFile.renameTo(finalFile)) {
                partFile.copyTo(finalFile, overwrite = true)
                partFile.delete()
            }
            if (verifyApkSignature && !verifyDownloadedApk(context, finalFile)) {
                runCatching { finalFile.delete() }
                return@withContext null
            }
            onProgress(100, downloaded, if (totalBytes > 0L) totalBytes else downloaded)
            finalFile
        } catch (ce: CancellationException) {
            runCatching { partFile.delete() }
            throw ce
        } catch (_: Exception) {
            runCatching { partFile.delete() }
            null
        } finally {
            connection?.disconnect()
        }
    }

    /**
     * Verifies that [apkFile] matches this app's packageName, has a strictly newer versionCode,
     * and is signed by the same signing certificate as the currently installed app.
     */
    @Suppress("DEPRECATION")
    fun verifyDownloadedApk(context: Context, apkFile: File): Boolean {
        if (!apkFile.exists() || apkFile.length() <= 0L) return false
        return runCatching {
            val pm = context.packageManager
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                PackageManager.GET_SIGNATURES
            }
            val archiveInfo = pm.getPackageArchiveInfo(apkFile.absolutePath, flags) ?: return false
            if (archiveInfo.packageName != context.packageName) return false

            val installedInfo = pm.getPackageInfo(context.packageName, flags)
            if (PackageInfoCompat.getLongVersionCode(archiveInfo) <= PackageInfoCompat.getLongVersionCode(installedInfo)) {
                return false
            }

            val installedDigests = extractSigningCertSha256Digests(installedInfo)
            val archiveDigests = extractSigningCertSha256Digests(archiveInfo)
            installedDigests.isNotEmpty() && installedDigests == archiveDigests
        }.getOrDefault(false)
    }

    @Suppress("DEPRECATION")
    private fun extractSigningCertSha256Digests(info: PackageInfo): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.signingInfo?.let { si ->
                if (si.hasMultipleSigners()) si.apkContentsSigners else si.signingCertificateHistory
            }
        } else {
            info.signatures
        } ?: return emptySet()

        val md = MessageDigest.getInstance("SHA-256")
        return signatures.map { sig ->
            md.digest(sig.toByteArray()).joinToString("") { "%02x".format(Locale.US, it) }
        }.toSet()
    }

    private fun openFollowingRedirects(
        startUrl: String,
        allowLoopbackForTests: Boolean = false
    ): HttpURLConnection? {
        var currentUrl = startUrl
        repeat(MAX_REDIRECTS + 1) {
            if (!isAllowedDownloadUrl(currentUrl, allowLoopbackForTests)) return null
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 12_000
                readTimeout = 20_000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "RestCycle-Android")
            }
            val code = conn.responseCode
            if (code in 300..399) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) return null
                currentUrl = URL(URL(currentUrl), location).toString()
            } else if (code == HttpURLConnection.HTTP_OK) {
                return conn
            } else {
                conn.disconnect()
                return null
            }
        }
        return null
    }

    fun buildInstallIntent(context: Context, apkFile: File): Intent {
        val authority = "${context.packageName}.fileprovider"
        val contentUri = FileProvider.getUriForFile(context, authority, apkFile)
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, APK_MIME_TYPE)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun launchApkInstaller(
        context: Context,
        apkFile: File,
        verifyApkSignature: Boolean = true
    ): InstallLaunchResult {
        if (!apkFile.exists() || apkFile.length() <= 0L) {
            return InstallLaunchResult.FAILED
        }
        if (verifyApkSignature && !verifyDownloadedApk(context, apkFile)) {
            runCatching { apkFile.delete() }
            return InstallLaunchResult.FAILED
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            return try {
                val settingsIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(settingsIntent)
                InstallLaunchResult.OPENED_PERMISSION_SETTINGS
            } catch (_: Exception) {
                InstallLaunchResult.FAILED
            }
        }
        return try {
            context.startActivity(buildInstallIntent(context, apkFile))
            InstallLaunchResult.LAUNCHED_INSTALLER
        } catch (_: Exception) {
            InstallLaunchResult.FAILED
        }
    }
}
