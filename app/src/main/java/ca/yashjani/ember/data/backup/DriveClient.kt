package ca.yashjani.ember.data.backup

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Task
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

sealed interface DriveAuth {
    data class Token(val accessToken: String) : DriveAuth

    /** The user must pick an account / grant access in a system screen first. */
    data class NeedsConsent(val intent: PendingIntent) : DriveAuth
}

/**
 * Minimal Drive REST v3 client limited to the app's private `appDataFolder` (scope
 * `drive.appdata`): only this app can see the file, and it doesn't appear in the user's Drive list.
 * No Google API client library is bundled.
 */
@Singleton
class DriveClient
@Inject
constructor(@param:ApplicationContext private val context: Context) {
    private val request: AuthorizationRequest =
        AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(SCOPE_APPDATA))).build()

    suspend fun authorize(): DriveAuth {
        val result = Identity.getAuthorizationClient(context).authorize(request).await()
        return result.toAuth()
    }

    fun resultFromIntent(data: Intent?): DriveAuth =
        Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(data).toAuth()

    private fun AuthorizationResult.toAuth(): DriveAuth {
        val pending = pendingIntent
        val token = accessToken
        return when {
            hasResolution() && pending != null -> DriveAuth.NeedsConsent(pending)
            token != null -> DriveAuth.Token(token)
            else -> throw IOException("Google didn't return an access token")
        }
    }

    suspend fun findBackupId(token: String): String? = withContext(Dispatchers.IO) {
        val q = URLEncoder.encode("name = '$FILE_NAME'", "UTF-8")
        val body = http("GET", "$API/files?spaces=appDataFolder&fields=files(id,modifiedTime)&q=$q", token)
        Json
            .parseToJsonElement(body)
            .jsonObject["files"]
            ?.jsonArray
            ?.firstOrNull()
            ?.jsonObject
            ?.get("id")
            ?.jsonPrimitive
            ?.content
    }

    suspend fun upload(token: String, bytes: ByteArray) = withContext(Dispatchers.IO) {
        val existing = findBackupId(token)
        val boundary = "ember-${UUID.randomUUID()}"
        val metadata = if (existing == null) """{"name":"$FILE_NAME","parents":["appDataFolder"]}""" else """{"name":"$FILE_NAME"}"""
        val body =
            "--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$metadata\r\n".toByteArray() +
                "--$boundary\r\nContent-Type: application/octet-stream\r\n\r\n".toByteArray() +
                bytes +
                "\r\n--$boundary--\r\n".toByteArray()
        if (existing == null) {
            http("POST", "$UPLOAD/files?uploadType=multipart", token, body, "multipart/related; boundary=$boundary")
        } else {
            http("PATCH", "$UPLOAD/files/$existing?uploadType=multipart", token, body, "multipart/related; boundary=$boundary")
        }
    }

    suspend fun download(token: String): ByteArray? = withContext(Dispatchers.IO) {
        val id = findBackupId(token) ?: return@withContext null
        httpBytes("GET", "$API/files/$id?alt=media", token)
    }

    suspend fun deleteBackup(token: String) = withContext(Dispatchers.IO) {
        findBackupId(token)?.let { http("DELETE", "$API/files/$it", token) }
    }

    private fun http(method: String, url: String, token: String, body: ByteArray? = null, contentType: String? = null): String =
        httpBytes(method, url, token, body, contentType).decodeToString()

    private fun httpBytes(method: String, url: String, token: String, body: ByteArray? = null, contentType: String? = null): ByteArray {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            // HttpURLConnection has no PATCH; Drive accepts the override header.
            conn.requestMethod = if (method == "PATCH") "POST" else method
            if (method == "PATCH") conn.setRequestProperty("X-HTTP-Method-Override", "PATCH")
            conn.setRequestProperty("Authorization", "Bearer $token")
            conn.connectTimeout = 20_000
            conn.readTimeout = 60_000
            if (body != null) {
                conn.doOutput = true
                contentType?.let { conn.setRequestProperty("Content-Type", it) }
                conn.outputStream.use { it.write(body) }
            }
            val code = conn.responseCode
            if (code !in 200..299) throw IOException("Drive request failed ($code)")
            return conn.inputStream.use { it.readBytes() }
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        const val SCOPE_APPDATA = "https://www.googleapis.com/auth/drive.appdata"
        private const val API = "https://www.googleapis.com/drive/v3"
        private const val UPLOAD = "https://www.googleapis.com/upload/drive/v3"
        private const val FILE_NAME = "ember-backup.bin"
    }
}

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { cont.resume(it) }
    addOnFailureListener { cont.resumeWithException(it) }
    addOnCanceledListener { cont.cancel() }
}
