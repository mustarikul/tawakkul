package com.tawakkul.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

data class ReleaseInfo(
    val tagName: String,
    val releaseNotes: String,
    val apkDownloadUrl: String?,
    val apkSizeBytes: Long,
    val htmlUrl: String,
    val isNewer: Boolean
)

object GitHubUpdater {
    const val DEFAULT_REPO = "mustarikul/tawakkul"

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    // Lightweight client that stops at GitHub's 302 redirect so we never hit REST API rate limits.
    private val redirectClient = OkHttpClient.Builder()
        .followRedirects(false)
        .followSslRedirects(false)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private val apkHrefRegex = Regex("href=\"(/[^\"\\s]+/releases/download/[^\"\\s]+\\.apk)\"", RegexOption.IGNORE_CASE)

    fun resolvedRepo(): String =
        BuildConfig.GITHUB_REPO.takeIf { it.contains("/") } ?: DEFAULT_REPO

    suspend fun checkLatestRelease(currentVersion: String): Result<ReleaseInfo> =
        withContext(Dispatchers.IO) {
            runCatching {
                val repo = resolvedRepo()
                val latestUrl = "https://github.com/$repo/releases/latest"

                // 1) Resolve latest tag from GitHub's public 302 redirect (zero REST API quota).
                val tag = resolveLatestTagViaRedirect(latestUrl)
                    ?: throw IllegalStateException("No releases published yet.")

                val htmlUrl = "https://github.com/$repo/releases/tag/$tag"
                val newer = compareVersions(tag, currentVersion) > 0

                // 2) Match workflow asset naming (`Tawakkul-vX.Y.Z.apk`), falling back to expanded_assets HTML.
                val expectedApkUrl = "https://github.com/$repo/releases/download/$tag/Tawakkul-$tag.apk"
                var apkUrl: String? = null
                var apkSize = 0L

                val headSize = probeAssetSize(expectedApkUrl)
                if (headSize != null) {
                    apkUrl = expectedApkUrl
                    apkSize = headSize
                } else {
                    val discovered = discoverApkFromExpandedAssets(repo, tag)
                    if (discovered != null) {
                        apkUrl = discovered
                        apkSize = probeAssetSize(discovered) ?: 0L
                    }
                }

                val notes = fetchReleaseNotesFromAtom(repo, tag)

                ReleaseInfo(
                    tagName = tag,
                    releaseNotes = notes,
                    apkDownloadUrl = apkUrl,
                    apkSizeBytes = apkSize,
                    htmlUrl = htmlUrl,
                    isNewer = newer
                )
            }
        }

    private fun resolveLatestTagViaRedirect(latestUrl: String): String? {
        val req = Request.Builder()
            .url(latestUrl)
            .head()
            .header("User-Agent", "Tawakkul-Android")
            .build()
        redirectClient.newCall(req).execute().use { resp ->
            val location = resp.header("Location")
            if (resp.code in 301..308 && !location.isNullOrBlank() && location.contains("/releases/tag/")) {
                return location.substringAfter("/releases/tag/")
                    .substringBefore("?")
                    .substringBefore("#")
                    .trim()
                    .takeIf { it.isNotEmpty() }
            }
            if (resp.code == 404) return null
        }

        // Some networks/proxies return 405 on HEAD — retry once with GET (still zero API quota).
        val getReq = Request.Builder()
            .url(latestUrl)
            .get()
            .header("User-Agent", "Tawakkul-Android")
            .build()
        redirectClient.newCall(getReq).execute().use { resp ->
            val location = resp.header("Location")
            if (resp.code in 301..308 && !location.isNullOrBlank() && location.contains("/releases/tag/")) {
                return location.substringAfter("/releases/tag/")
                    .substringBefore("?")
                    .substringBefore("#")
                    .trim()
                    .takeIf { it.isNotEmpty() }
            }
            return null
        }
    }

    private fun probeAssetSize(url: String): Long? {
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .head()
                .header("User-Agent", "Tawakkul-Android")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                resp.header("Content-Length")?.toLongOrNull()?.takeIf { it > 0L } ?: 0L
            }
        }.getOrNull()
    }

    private fun discoverApkFromExpandedAssets(repo: String, tag: String): String? {
        return runCatching {
            val url = "https://github.com/$repo/releases/expanded_assets/$tag"
            val req = Request.Builder()
                .url(url)
                .get()
                .header("User-Agent", "Tawakkul-Android")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val html = resp.body?.string().orEmpty()
                val path = apkHrefRegex.find(html)?.groupValues?.getOrNull(1) ?: return@use null
                "https://github.com$path"
            }
        }.getOrNull()
    }

    private fun fetchReleaseNotesFromAtom(repo: String, tag: String): String {
        return runCatching {
            val url = "https://github.com/$repo/releases.atom"
            val req = Request.Builder()
                .url(url)
                .get()
                .header("User-Agent", "Tawakkul-Android")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use ""
                val xml = resp.body?.string().orEmpty()
                val entries = xml.split("<entry>").drop(1)
                val targetEntry = entries.firstOrNull { entry ->
                    entry.contains("/releases/tag/$tag\"") || entry.contains("/$tag</id>")
                } ?: entries.firstOrNull() ?: return@use ""

                val contentStart = targetEntry.indexOf("<content")
                if (contentStart < 0) return@use ""
                val bodyStart = targetEntry.indexOf('>', contentStart)
                val bodyEnd = targetEntry.indexOf("</content>", bodyStart + 1)
                if (bodyStart < 0 || bodyEnd <= bodyStart) return@use ""

                val escapedHtml = targetEntry.substring(bodyStart + 1, bodyEnd)
                cleanHtmlToPlainBullets(unescapeXml(escapedHtml)).take(800)
            }
        }.getOrDefault("")
    }

    private fun unescapeXml(s: String): String = s
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&amp;", "&")

    private fun cleanHtmlToPlainBullets(html: String): String {
        val withNewlines = html
            .replace(Regex("(?is)<script[^>]*>.*?</script>"), "")
            .replace(Regex("(?is)<style[^>]*>.*?</style>"), "")
            .replace(Regex("(?i)<li[^>]*>"), "\n• ")
            .replace(Regex("(?i)<br\\s*/?>"), "\n")
            .replace(Regex("(?i)</(p|div|h[1-6]|li|ul|ol)>"), "\n")
            .replace(Regex("<[^>]+>"), "")
        return withNewlines
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.equals("What's New", ignoreCase = true) }
            .joinToString("\n")
    }

    suspend fun downloadApkWithProgress(
        context: Context,
        apkUrl: String,
        expectedSizeBytes: Long = 0L,
        onProgress: suspend (downloadedBytes: Long, totalBytes: Long, fraction: Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            val tempFile = File(updatesDir, "tawakkul-update.apk.part")
            val finalFile = File(updatesDir, "tawakkul-update.apk")
            if (tempFile.exists()) tempFile.delete()

            val request = Request.Builder().url(apkUrl).build()
            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("Download failed (${resp.code})")
                val body = resp.body ?: throw IllegalStateException("Empty download response")
                val totalBytes = body.contentLength().takeIf { it > 0L } ?: expectedSizeBytes
                var downloaded = 0L
                var lastEmitMs = 0L
                var lastFraction = -1f

                body.byteStream().use { input ->
                    tempFile.outputStream().use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            val fraction = if (totalBytes > 0L) {
                                (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                            } else {
                                -1f
                            }
                            val now = System.currentTimeMillis()
                            if (now - lastEmitMs >= 90L || (fraction >= 0f && fraction - lastFraction >= 0.02f)) {
                                lastEmitMs = now
                                lastFraction = fraction
                                withContext(Dispatchers.Main) {
                                    onProgress(downloaded, totalBytes, fraction)
                                }
                            }
                        }
                        output.flush()
                    }
                }
                if (finalFile.exists()) finalFile.delete()
                if (!tempFile.renameTo(finalFile)) {
                    tempFile.copyTo(finalFile, overwrite = true)
                    tempFile.delete()
                }
                withContext(Dispatchers.Main) {
                    onProgress(downloaded, totalBytes.coerceAtLeast(downloaded), 1f)
                }
            }
            finalFile
        }
    }

    /** Returns true if installer launched, false if user must grant unknown-sources permission first. */
    fun installApk(context: Context, apkFile: File): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val permIntent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(permIntent)
            return false
        }
        val contentUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
        return true
    }

    fun formatMb(bytes: Long): String {
        if (bytes <= 0L) return "0 MB"
        val mb = bytes / (1024.0 * 1024.0)
        return String.format(java.util.Locale.US, "%.1f MB", mb)
    }

    private fun compareVersions(remoteTag: String, localVersion: String): Int {
        val rParts = remoteTag.trim().removePrefix("v").removePrefix("V").split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val lParts = localVersion.trim().removePrefix("v").removePrefix("V").split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val len = maxOf(rParts.size, lParts.size)
        for (i in 0 until len) {
            val r = rParts.getOrElse(i) { 0 }
            val l = lParts.getOrElse(i) { 0 }
            if (r != l) return r.compareTo(l)
        }
        return 0
    }
}
