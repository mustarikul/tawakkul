package com.tawakkul.app

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File

data class ReleaseInfo(
    val tagName: String,
    val apkDownloadUrl: String?,
    val htmlUrl: String,
    val isNewer: Boolean
)

object GitHubUpdater {
    private val client = OkHttpClient()

    suspend fun checkLatestRelease(repo: String, currentVersion: String): Result<ReleaseInfo> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(repo.contains("/")) { "Repository must be owner/repo" }
                val request = Request.Builder()
                    .url("https://api.github.com/repos/$repo/releases/latest")
                    .header("Accept", "application/vnd.github+json")
                    .build()

                client.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("GitHub API returned ${resp.code}")
                    }
                    val body = resp.body?.string() ?: "{}"
                    val json = JSONObject(body)
                    val tag = json.optString("tag_name", "v1.0.0")
                    val htmlUrl = json.optString("html_url", "https://github.com/$repo/releases")
                    val assets = json.optJSONArray("assets")
                    var apkUrl: String? = null
                    if (assets != null) {
                        for (i in 0 until assets.length()) {
                            val asset = assets.getJSONObject(i)
                            if (asset.optString("name").endsWith(".apk", ignoreCase = true)) {
                                apkUrl = asset.optString("browser_download_url")
                                break
                            }
                        }
                    }
                    val newer = tag.removePrefix("v") != currentVersion.removePrefix("v")
                    ReleaseInfo(tag, apkUrl, htmlUrl, newer)
                }
            }
        }

    suspend fun downloadAndInstallApk(context: Context, apkUrl: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
                val apkFile = File(updatesDir, "tawakkul-update.apk")
                val request = Request.Builder().url(apkUrl).build()
                client.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) throw IllegalStateException("Download failed: ${resp.code}")
                    resp.body?.byteStream()?.use { input ->
                        apkFile.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    } ?: throw IllegalStateException("Empty APK stream")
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
            }
        }
}
