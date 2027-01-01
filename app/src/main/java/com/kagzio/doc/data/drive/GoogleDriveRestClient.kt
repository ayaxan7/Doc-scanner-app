package com.kagzio.doc.data.drive

import com.google.gson.Gson
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

class DriveUnauthorizedException(message: String) : IOException(message)
class DrivePermissionException(message: String) : IOException(message)
class DriveRateLimitException(message: String) : IOException(message)
class DriveStorageLimitException(message: String) : IOException(message)
class DriveHashMismatchException(message: String) : IOException(message)
class DriveNotFoundException(message: String) : IOException(message)

@Singleton
class GoogleDriveRestClient @Inject constructor(
    private val gson: Gson,
) {
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    internal var apiBaseUrl: String = "https://www.googleapis.com/drive/v3"
    internal var uploadBaseUrl: String = "https://www.googleapis.com/upload/drive/v3"

    fun findOrCreateFolder(
        accessToken: String,
        name: String,
        parentId: String? = null,
        appProperties: Map<String, String> = emptyMap(),
    ): DriveFileDto {
        return createFolder(accessToken, name, parentId, appProperties)
    }

    @Synchronized
    fun createFolder(
        accessToken: String,
        name: String,
        parentId: String? = null,
        appProperties: Map<String, String> = emptyMap(),
    ): DriveFileDto {
        // Search even when the saved Drive ID is missing (e.g. an interrupted sync).
        // Serialize lookup + creation for all sync callers in this process.
        val parent = sanitizeDriveQueryLiteral(parentId ?: "root")
        val key = com.kagzio.doc.core.util.FolderName.key(sanitizeFileName(name))
        val existing = listFiles(accessToken,
            "'$parent' in parents and mimeType = '$FOLDER_MIME' and trashed = false")
            .filter { com.kagzio.doc.core.util.FolderName.key(it.name) == key }
            .minByOrNull { it.id }
        if (existing != null) return existing
        val meta = buildMap<String, Any> {
            put("name", sanitizeFileName(name))
            put("mimeType", FOLDER_MIME)
            if (parentId != null) put("parents", listOf(parentId))
            if (appProperties.isNotEmpty()) put("appProperties", appProperties)
        }
        val req = Request.Builder()
            .url("$apiBaseUrl/files?fields=id,name,mimeType,parents,trashed,modifiedTime,appProperties")
            .header("Authorization", "Bearer $accessToken")
            .post(gson.toJson(meta).toRequestBody(JSON_MEDIA))
            .build()
        return executeJson(req, DriveFileDto::class.java)
    }

    fun listFiles(
        accessToken: String,
        query: String,
        space: String = DRIVE_SPACE,
    ): List<DriveFileDto> {
        val out = mutableListOf<DriveFileDto>()
        var pageToken: String? = null
        do {
            val urlBuilder = "$apiBaseUrl/files".toHttpUrl().newBuilder()
                .addQueryParameter("q", query)
                .addQueryParameter("spaces", space)
                .addQueryParameter("pageSize", "100")
                .addQueryParameter(
                    "fields",
                    "nextPageToken,files(id,name,mimeType,parents,trashed,modifiedTime,size,md5Checksum,appProperties)",
                )
            if (pageToken != null) urlBuilder.addQueryParameter("pageToken", pageToken)
            val req = Request.Builder()
                .url(urlBuilder.build())
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            val page = executeJson(req, DriveFileListDto::class.java)
            out.addAll(page.files)
            pageToken = page.nextPageToken
        } while (pageToken != null)
        return out
    }

    fun getFileMetadata(accessToken: String, fileId: String): DriveFileDto? {
        val req = Request.Builder()
            .url("$apiBaseUrl/files/$fileId?fields=id,name,mimeType,parents,trashed,modifiedTime,size,md5Checksum,appProperties")
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()
        client.newCall(req).execute().use { resp ->
            if (resp.code == 404 || resp.code == 410) return null
            checkResponse(resp)
            val body = resp.body?.string().orEmpty()
            return gson.fromJson(body, DriveFileDto::class.java)
        }
    }

    fun updateMetadata(
        accessToken: String,
        fileId: String,
        newName: String? = null,
        addParentId: String? = null,
        removeParentId: String? = null,
        appProperties: Map<String, String>? = null,
    ): DriveFileDto {
        val urlBuilder = "$apiBaseUrl/files/$fileId".toHttpUrl().newBuilder()
            .addQueryParameter("fields", "id,name,mimeType,parents,trashed,modifiedTime,appProperties")
        if (!addParentId.isNullOrBlank()) urlBuilder.addQueryParameter("addParents", addParentId)
        if (!removeParentId.isNullOrBlank() && removeParentId != addParentId) {
            urlBuilder.addQueryParameter("removeParents", removeParentId)
        }
        val meta = buildMap<String, Any> {
            if (!newName.isNullOrBlank()) put("name", sanitizeFileName(newName))
            if (!appProperties.isNullOrEmpty()) put("appProperties", appProperties)
        }
        val req = Request.Builder()
            .url(urlBuilder.build())
            .header("Authorization", "Bearer $accessToken")
            .patch(gson.toJson(meta).toRequestBody(JSON_MEDIA))
            .build()
        return executeJson(req, DriveFileDto::class.java)
    }

    fun uploadJson(
        accessToken: String,
        existingFileId: String?,
        name: String,
        parentId: String,
        jsonBody: String,
        appProperties: Map<String, String> = emptyMap(),
        space: String = DRIVE_SPACE,
    ): DriveFileDto {
        val tmp = File.createTempFile("kagzio_meta_", ".json")
        return try {
            tmp.writeText(jsonBody, Charsets.UTF_8)
            uploadFile(
                accessToken = accessToken,
                existingFileId = existingFileId,
                name = name,
                parentId = parentId,
                mimeType = "application/json",
                file = tmp,
                appProperties = appProperties,
                space = space,
            )
        } finally {
            tmp.delete()
        }
    }

    fun uploadFile(
        accessToken: String,
        existingFileId: String?,
        name: String,
        parentId: String,
        mimeType: String,
        file: File,
        appProperties: Map<String, String> = emptyMap(),
        space: String = DRIVE_SPACE,
    ): DriveFileDto {
        require(file.isFile) { "Missing file for Drive upload: ${file.absolutePath}" }
        val meta = buildMap<String, Any> {
            put("name", sanitizeFileName(name))
            if (existingFileId == null) put("parents", listOf(parentId))
            if (appProperties.isNotEmpty()) put("appProperties", appProperties)
        }
        val metaPart = gson.toJson(meta).toRequestBody(JSON_MEDIA)
        val filePart = file.asRequestBody(mimeType.toMediaType())

        val multipart = MultipartBody.Builder()
            .setType("multipart/related".toMediaType())
            .addPart(metaPart)
            .addPart(filePart)
            .build()

        val url = if (existingFileId == null) {
            "$uploadBaseUrl/files?uploadType=multipart&fields=id,name,mimeType,parents,trashed,modifiedTime,size,md5Checksum,appProperties"
        } else {
            "$uploadBaseUrl/files/$existingFileId?uploadType=multipart&fields=id,name,mimeType,parents,trashed,modifiedTime,size,md5Checksum,appProperties"
        }

        val builder = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
        val req = if (existingFileId == null) builder.post(multipart).build() else builder.patch(multipart).build()
        return executeJson(req, DriveFileDto::class.java)
    }

    fun downloadText(accessToken: String, fileId: String): String {
        val req = Request.Builder()
            .url("$apiBaseUrl/files/$fileId?alt=media")
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()
        client.newCall(req).execute().use { resp ->
            checkResponse(resp)
            return resp.body?.string().orEmpty()
        }
    }

    /**
     * Streams a Drive file into a temporary file, verifies SHA-256 against [expectedSha256]
     * if provided, and atomically replaces [destFile].
     */
    fun downloadFileAtomic(
        accessToken: String,
        fileId: String,
        destFile: File,
        expectedSha256: String? = null,
    ): String {
        destFile.parentFile?.mkdirs()
        val tempFile = File(destFile.parentFile, "${destFile.name}.${System.nanoTime()}.tmp")
        val req = Request.Builder()
            .url("$apiBaseUrl/files/$fileId?alt=media")
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()

        try {
            client.newCall(req).execute().use { resp ->
                checkResponse(resp)
                val body = resp.body ?: throw IOException("Empty response body for Drive file $fileId")
                val digest = MessageDigest.getInstance("SHA-256")
                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            digest.update(buffer, 0, read)
                            output.write(buffer, 0, read)
                        }
                        output.fd.sync()
                    }
                }
                val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
                if (!expectedSha256.isNullOrBlank() && !actualSha.equals(expectedSha256, ignoreCase = true)) {
                    throw DriveHashMismatchException(
                        "Hash mismatch for Drive file $fileId (expected $expectedSha256, got $actualSha)",
                    )
                }
                if (destFile.exists()) destFile.delete()
                if (!tempFile.renameTo(destFile)) {
                    tempFile.copyTo(destFile, overwrite = true)
                    tempFile.delete()
                }
                return actualSha
            }
        } catch (e: Exception) {
            tempFile.delete()
            throw e
        }
    }

    /**
     * Permanently deletes a file from Google Drive.
     * Treats 404 / 410 as idempotent success.
     */
    fun deleteFile(accessToken: String, fileId: String) {
        val req = Request.Builder()
            .url("$apiBaseUrl/files/$fileId")
            .header("Authorization", "Bearer $accessToken")
            .delete()
            .build()
        client.newCall(req).execute().use { resp ->
            if (resp.code == 404 || resp.code == 410) return
            checkResponse(resp)
        }
    }

    private fun <T> executeJson(request: Request, clazz: Class<T>): T {
        client.newCall(request).execute().use { resp ->
            checkResponse(resp)
            val body = resp.body?.string().orEmpty()
            return gson.fromJson(body, clazz)
        }
    }

    private fun checkResponse(resp: okhttp3.Response) {
        if (resp.isSuccessful) return
        val errBody = runCatching { resp.body?.string().orEmpty() }.getOrDefault("")
        when (resp.code) {
            401 -> throw DriveUnauthorizedException("Google Drive authorization expired or revoked (401).")
            403 -> {
                if (errBody.contains("storageQuotaExceeded", ignoreCase = true)) {
                    throw DriveStorageLimitException("Google Drive storage quota exceeded.")
                }
                if (errBody.contains("rateLimitExceeded", ignoreCase = true) ||
                    errBody.contains("userRateLimitExceeded", ignoreCase = true)
                ) {
                    throw DriveRateLimitException("Google Drive rate limit exceeded.")
                }
                // A forbidden operation does not mean the OAuth token expired.
                // Preserve the token and report the actual category instead.
                android.util.Log.w("KagzioDrive", "Drive request rejected: HTTP 403")
                if (errBody.contains("accessNotConfigured", ignoreCase = true) ||
                    errBody.contains("SERVICE_DISABLED", ignoreCase = true)
                ) {
                    throw DrivePermissionException("Google Drive API is disabled for this app. Please contact support.")
                }
                if (errBody.contains("insufficientPermissions", ignoreCase = true) ||
                    errBody.contains("ACCESS_TOKEN_SCOPE_INSUFFICIENT", ignoreCase = true)
                ) {
                    throw DrivePermissionException("Google Drive needs additional permissions. Reconnect and allow both Drive permissions.")
                }
                throw DrivePermissionException("Google Drive denied access to a file or folder. Check the linked account and its permissions.")
            }
            404, 410 -> throw DriveNotFoundException(
                "A synced file or folder could not be found in Google Drive. Try reconnecting your Google account."
            )
            429 -> throw DriveRateLimitException("Google Drive rate limit exceeded (429).")
            else -> {
                android.util.Log.w("KagzioDrive", "Drive API error HTTP ${resp.code}: $errBody")
                throw IOException("Google Drive couldn't complete the sync right now. Try reconnecting your Google account.")
            }
        }
    }

    companion object {
        const val DRIVE_SPACE = "drive"
        const val APP_DATA_SPACE = "appDataFolder"
        const val APP_DATA_FOLDER_ID = "appDataFolder"
        const val FOLDER_MIME = "application/vnd.google-apps.folder"
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

        fun sha256(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val r = input.read(buf)
                    if (r <= 0) break
                    digest.update(buf, 0, r)
                }
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }

        fun sanitizeFileName(raw: String): String =
            raw.replace(Regex("[/\\\\:*?\"<>|\\u0000-\\u001F]"), "_").trim().ifBlank { "kagzio_file" }

        private fun sanitizeDriveQueryLiteral(raw: String): String =
            raw.replace("\\", "\\\\").replace("'", "\\'")
    }
}
