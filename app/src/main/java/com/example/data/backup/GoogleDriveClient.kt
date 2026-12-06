package com.example.data.backup

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

data class DriveFileMeta(
    val id: String,
    val name: String,
    val mimeType: String? = null,
    val size: String? = null,
    val md5Checksum: String? = null,
    val modifiedTime: String? = null
)

data class DriveFilesListResponse(
    val files: List<DriveFileMeta> = emptyList()
)

data class DriveUserInfo(
    val email: String? = null,
    val name: String? = null
)

sealed class DriveAuthResult {
    data class Authorized(val accessToken: String) : DriveAuthResult()
    data class NeedsResolution(val pendingIntent: PendingIntent) : DriveAuthResult()
    data class Error(val message: String) : DriveAuthResult()
}

class GoogleDriveClient {
    companion object {
        const val DRIVE_FILE_SCOPE = "https://www.googleapis.com/auth/drive.file"
        const val USERINFO_EMAIL_SCOPE = "https://www.googleapis.com/auth/userinfo.email"
        const val APP_PROPERTY_KEY = "myNotesAppId"
        const val APP_PROPERTY_VALUE = "com.aistudio.mynotes.starem"
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(45, TimeUnit.SECONDS)
        .build()

    private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    private val listAdapter = moshi.adapter(DriveFilesListResponse::class.java)
    private val metaAdapter = moshi.adapter(DriveFileMeta::class.java)
    private val userInfoAdapter = moshi.adapter(DriveUserInfo::class.java)

    suspend fun authorizeDrive(context: Context): DriveAuthResult = suspendCancellableCoroutine { cont ->
        val scopes = listOf(Scope(DRIVE_FILE_SCOPE), Scope(USERINFO_EMAIL_SCOPE))
        val request = AuthorizationRequest.builder()
            .setRequestedScopes(scopes)
            .build()

        Identity.getAuthorizationClient(context)
            .authorize(request)
            .addOnSuccessListener { result ->
                if (!cont.isActive) return@addOnSuccessListener
                if (result.hasResolution() && result.pendingIntent != null) {
                    cont.resume(DriveAuthResult.NeedsResolution(result.pendingIntent!!))
                } else {
                    val token = result.accessToken
                    if (!token.isNullOrBlank()) {
                        cont.resume(DriveAuthResult.Authorized(token))
                    } else {
                        cont.resume(DriveAuthResult.Error("Google Drive did not return an access token"))
                    }
                }
            }
            .addOnFailureListener { e ->
                if (cont.isActive) {
                    cont.resume(DriveAuthResult.Error(e.localizedMessage ?: "Google authorization failed"))
                }
            }
    }

    fun extractTokenFromIntent(context: Context, data: Intent?): String? {
        return runCatching {
            val result = Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(data)
            result.accessToken
        }.getOrNull()
    }

    suspend fun fetchUserEmail(accessToken: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("https://www.googleapis.com/oauth2/v3/userinfo")
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val body = resp.body?.string() ?: return@withContext null
                userInfoAdapter.fromJson(body)?.email
            }
        }.getOrNull()
    }

    suspend fun listFolders(accessToken: String): Result<List<DriveFileMeta>> = withContext(Dispatchers.IO) {
        runCatching {
            val query = "mimeType='application/vnd.google-apps.folder' and trashed=false"
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = "https://www.googleapis.com/drive/v3/files?q=$encoded&fields=files(id,name,modifiedTime)&orderBy=name"
            val req = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.code == 401) throw UnauthorizedDriveException()
                if (!resp.isSuccessful) throw IllegalStateException("Drive error ${resp.code}: ${resp.message}")
                val body = resp.body?.string().orEmpty()
                listAdapter.fromJson(body)?.files ?: emptyList()
            }
        }
    }

    suspend fun findOrCreateFolder(accessToken: String, folderName: String): Result<DriveFileMeta> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanName = folderName.trim().ifBlank { "MyNotesBackups" }
            val existing = listFolders(accessToken).getOrThrow().firstOrNull {
                it.name.equals(cleanName, ignoreCase = true)
            }
            if (existing != null) return@runCatching existing

            val jsonMeta = """
                {
                  "name": "${cleanName.replace("\"", "\\\"")}",
                  "mimeType": "application/vnd.google-apps.folder",
                  "appProperties": { "$APP_PROPERTY_KEY": "$APP_PROPERTY_VALUE" }
                }
            """.trimIndent()
            val req = Request.Builder()
                .url("https://www.googleapis.com/drive/v3/files?fields=id,name,mimeType")
                .header("Authorization", "Bearer $accessToken")
                .post(jsonMeta.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.code == 401) throw UnauthorizedDriveException()
                if (!resp.isSuccessful) throw IllegalStateException("Drive create folder failed (${resp.code})")
                val body = resp.body?.string().orEmpty()
                metaAdapter.fromJson(body) ?: throw IllegalStateException("Invalid Drive folder response")
            }
        }
    }

    suspend fun listBackupFilesInFolder(accessToken: String, folderId: String): Result<List<DriveFileMeta>> = withContext(Dispatchers.IO) {
        runCatching {
            val query = "'$folderId' in parents and trashed=false and name contains 'MyNotes-Backup-'"
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = "https://www.googleapis.com/drive/v3/files?q=$encoded&fields=files(id,name,mimeType,size,md5Checksum,modifiedTime)&orderBy=name desc"
            val req = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.code == 401) throw UnauthorizedDriveException()
                if (!resp.isSuccessful) throw IllegalStateException("Drive list failed (${resp.code})")
                val body = resp.body?.string().orEmpty()
                listAdapter.fromJson(body)?.files ?: emptyList()
            }
        }
    }

    /**
     * Uploads via update-in-place (PATCH) if a file with exact name exists in folderId,
     * otherwise creates a new file (POST). Never creates duplicate same-day files.
     */
    suspend fun uploadOrUpdateFile(
        accessToken: String,
        folderId: String,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
        existingFileId: String? = null
    ): Result<DriveFileMeta> = withContext(Dispatchers.IO) {
        runCatching {
            val targetId = existingFileId ?: listBackupFilesInFolder(accessToken, folderId)
                .getOrNull()
                ?.firstOrNull { it.name == fileName }
                ?.id

            val metadataJson = if (targetId == null) {
                """
                {
                  "name": "$fileName",
                  "parents": ["$folderId"],
                  "appProperties": { "$APP_PROPERTY_KEY": "$APP_PROPERTY_VALUE" }
                }
                """.trimIndent()
            } else {
                """
                {
                  "name": "$fileName",
                  "appProperties": { "$APP_PROPERTY_KEY": "$APP_PROPERTY_VALUE" }
                }
                """.trimIndent()
            }

            val multipartBody = MultipartBody.Builder()
                .setType("multipart/related".toMediaType())
                .addPart(metadataJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .addPart(bytes.toRequestBody(mimeType.toMediaType()))
                .build()

            val url = if (targetId != null) {
                "https://www.googleapis.com/upload/drive/v3/files/$targetId?uploadType=multipart&fields=id,name,mimeType,size,md5Checksum,modifiedTime"
            } else {
                "https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id,name,mimeType,size,md5Checksum,modifiedTime"
            }

            val reqBuilder = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")

            val req = if (targetId != null) reqBuilder.patch(multipartBody).build() else reqBuilder.post(multipartBody).build()

            client.newCall(req).execute().use { resp ->
                if (resp.code == 401) throw UnauthorizedDriveException()
                if (!resp.isSuccessful) throw IllegalStateException("Drive upload failed (${resp.code}): ${resp.message}")
                val body = resp.body?.string().orEmpty()
                metaAdapter.fromJson(body) ?: throw IllegalStateException("Empty Drive metadata response")
            }
        }
    }

    suspend fun downloadFile(accessToken: String, fileId: String): Result<ByteArray> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("https://www.googleapis.com/drive/v3/files/$fileId?alt=media")
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.code == 401) throw UnauthorizedDriveException()
                if (!resp.isSuccessful) throw IllegalStateException("Drive download failed (${resp.code})")
                resp.body?.bytes() ?: throw IllegalStateException("Empty Drive file body")
            }
        }
    }

    suspend fun deleteFile(accessToken: String, fileId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("https://www.googleapis.com/drive/v3/files/$fileId")
                .header("Authorization", "Bearer $accessToken")
                .delete()
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.code == 401) throw UnauthorizedDriveException()
                if (!resp.isSuccessful && resp.code != 404) {
                    throw IllegalStateException("Drive delete failed (${resp.code})")
                }
            }
        }
    }
}

class UnauthorizedDriveException : Exception("Google Drive session expired")
