package com.tawakkul.app

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class DriveBackupMeta(
    val id: String,
    val name: String,
    val modifiedTime: String,
    val sizeBytes: Long
)

class DriveApiException(val code: Int, message: String) : Exception(message)

sealed class DriveAuthOutcome {
    data class Authorized(val accessToken: String) : DriveAuthOutcome()
    data class ResolutionRequired(val pendingIntent: PendingIntent) : DriveAuthOutcome()
    data class Failed(val message: String) : DriveAuthOutcome()
}

/**
 * WhatsApp-style private Google Drive appDataFolder backup client.
 * Uses only the least-privilege drive.appdata scope and caches the access token strictly in memory.
 */
object GoogleDriveBackup {
    const val DRIVE_APPDATA_SCOPE = "https://www.googleapis.com/auth/drive.appdata"
    const val BACKUP_FILENAME = "tawakkul_backup_v1.json"

    private const val DRIVE_FILES_URL = "https://www.googleapis.com/drive/v3/files"
    private const val DRIVE_UPLOAD_URL = "https://www.googleapis.com/upload/drive/v3/files"

    private val jsonMediaType = "application/json; charset=UTF-8".toMediaType()

    @Volatile
    private var cachedAccessToken: String? = null

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .build()
    }

    fun getCachedToken(): String? = cachedAccessToken

    fun clearToken() {
        cachedAccessToken = null
    }

    fun requestAuthorization(
        context: Context,
        onOutcome: (DriveAuthOutcome) -> Unit
    ) {
        val request = AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope(DRIVE_APPDATA_SCOPE)))
            .build()

        Identity.getAuthorizationClient(context)
            .authorize(request)
            .addOnSuccessListener { result ->
                val token = result.accessToken
                val resolution = result.pendingIntent
                when {
                    result.hasResolution() && resolution != null -> {
                        onOutcome(DriveAuthOutcome.ResolutionRequired(resolution))
                    }
                    !token.isNullOrBlank() -> {
                        cachedAccessToken = token
                        onOutcome(DriveAuthOutcome.Authorized(token))
                    }
                    else -> {
                        onOutcome(DriveAuthOutcome.Failed("Google Drive did not return an access token."))
                    }
                }
            }
            .addOnFailureListener { err ->
                onOutcome(
                    DriveAuthOutcome.Failed(
                        err.localizedMessage ?: "Google Drive sign-in unavailable on this build."
                    )
                )
            }
    }

    fun handleAuthorizationResult(
        context: Context,
        data: Intent?
    ): DriveAuthOutcome {
        return try {
            val result = Identity.getAuthorizationClient(context)
                .getAuthorizationResultFromIntent(data)
            val token = result.accessToken
            if (!token.isNullOrBlank()) {
                cachedAccessToken = token
                DriveAuthOutcome.Authorized(token)
            } else {
                DriveAuthOutcome.Failed("Permission was not granted.")
            }
        } catch (e: Exception) {
            DriveAuthOutcome.Failed(e.localizedMessage ?: "Google Drive sign-in failed.")
        }
    }

    suspend fun getBackupMeta(accessToken: String): Result<DriveBackupMeta?> = withContext(Dispatchers.IO) {
        runCatching {
            val q = URLEncoder.encode("name='$BACKUP_FILENAME' and trashed=false", "UTF-8")
            val url = "$DRIVE_FILES_URL?spaces=appDataFolder&q=$q&orderBy=modifiedTime%20desc&pageSize=5&fields=files(id,name,modifiedTime,size)"
            val req = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw DriveApiException(resp.code, parseErrorMessage(body, "Could not check Drive backups."))
                }
                val files = JSONObject(body).optJSONArray("files")
                val first = if (files != null && files.length() > 0) files.optJSONObject(0) else null
                if (first == null) null
                else DriveBackupMeta(
                    id = first.optString("id"),
                    name = first.optString("name", BACKUP_FILENAME),
                    modifiedTime = first.optString("modifiedTime", ""),
                    sizeBytes = first.optString("size", "0").toLongOrNull() ?: 0L
                )
            }
        }
    }

    suspend fun uploadBackup(
        accessToken: String,
        jsonText: String,
        existingFileId: String?
    ): Result<DriveBackupMeta> = withContext(Dispatchers.IO) {
        runCatching {
            val req = if (!existingFileId.isNullOrBlank()) {
                val encodedId = URLEncoder.encode(existingFileId, "UTF-8")
                Request.Builder()
                    .url("$DRIVE_UPLOAD_URL/$encodedId?uploadType=media&fields=id,name,modifiedTime,size")
                    .header("Authorization", "Bearer $accessToken")
                    .patch(jsonText.toRequestBody(jsonMediaType))
                    .build()
            } else {
                val boundary = "tawakkul_${System.currentTimeMillis()}"
                val metadata = JSONObject().apply {
                    put("name", BACKUP_FILENAME)
                    put("parents", org.json.JSONArray().put("appDataFolder"))
                    put("mimeType", "application/json")
                }.toString()
                val multipartBody = buildString {
                    append("--$boundary\r\n")
                    append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
                    append(metadata)
                    append("\r\n--$boundary\r\n")
                    append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
                    append(jsonText)
                    append("\r\n--$boundary--")
                }
                Request.Builder()
                    .url("$DRIVE_UPLOAD_URL?uploadType=multipart&fields=id,name,modifiedTime,size")
                    .header("Authorization", "Bearer $accessToken")
                    .post(multipartBody.toRequestBody("multipart/related; boundary=$boundary".toMediaType()))
                    .build()
            }
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw DriveApiException(resp.code, parseErrorMessage(body, "Could not save backup to Drive."))
                }
                val json = JSONObject(body)
                DriveBackupMeta(
                    id = json.optString("id"),
                    name = json.optString("name", BACKUP_FILENAME),
                    modifiedTime = json.optString("modifiedTime", ""),
                    sizeBytes = json.optString("size", "").toLongOrNull()
                        ?: jsonText.toByteArray(Charsets.UTF_8).size.toLong()
                )
            }
        }
    }

    suspend fun downloadBackup(
        accessToken: String,
        fileId: String
    ): Result<JSONObject> = withContext(Dispatchers.IO) {
        runCatching {
            val encodedId = URLEncoder.encode(fileId, "UTF-8")
            val req = Request.Builder()
                .url("$DRIVE_FILES_URL/$encodedId?alt=media")
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw DriveApiException(resp.code, parseErrorMessage(body, "Could not download Drive backup."))
                }
                JSONObject(body)
            }
        }
    }

    suspend fun deleteBackup(
        accessToken: String,
        fileId: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val encodedId = URLEncoder.encode(fileId, "UTF-8")
            val req = Request.Builder()
                .url("$DRIVE_FILES_URL/$encodedId")
                .header("Authorization", "Bearer $accessToken")
                .delete()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful && resp.code != 204) {
                    throw DriveApiException(resp.code, parseErrorMessage(body, "Could not delete Drive backup."))
                }
            }
        }
    }

    fun formatBytesCompact(bytes: Long): String {
        if (bytes <= 0L) return "0 KB"
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        return if (kb < 1024.0) String.format(java.util.Locale.US, "%.1f KB", kb)
        else String.format(java.util.Locale.US, "%.2f MB", kb / 1024.0)
    }

    private fun parseErrorMessage(raw: String, fallback: String): String {
        return runCatching {
            JSONObject(raw).optJSONObject("error")?.optString("message").takeIf { !it.isNullOrBlank() } ?: fallback
        }.getOrDefault(fallback)
    }
}
