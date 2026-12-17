package com.example.data.remote

import android.util.Log
import com.example.data.model.UserAccount
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

internal sealed interface RestAccountResult {
    data class Found(val account: UserAccount) : RestAccountResult
    data object NotFound : RestAccountResult
    data class Error(val message: String) : RestAccountResult
}

internal suspend fun fetchUserAccountViaRest(
    auth: FirebaseAuth,
    databaseId: String,
    userId: String
): RestAccountResult = withContext(Dispatchers.IO) {
    try {
        val user = auth.currentUser
            ?: return@withContext RestAccountResult.Error("Nicht bei Google/Firebase angemeldet.")
        val projectId = FirebaseApp.getInstance().options.projectId
            ?.takeIf { it.isNotBlank() }
            ?: return@withContext RestAccountResult.Error("Firebase Project-ID fehlt.")
        val idToken = user.getIdToken(false).await().token
            ?: return@withContext RestAccountResult.Error("Kein Firebase Auth-Token erhalten.")

        val encProject = URLEncoder.encode(projectId, "UTF-8")
        val encDb = URLEncoder.encode(databaseId, "UTF-8")
        val encUid = URLEncoder.encode(userId, "UTF-8")
        val endpoint =
            "https://firestore.googleapis.com/v1/projects/$encProject/databases/$encDb/documents/users/$encUid"

        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 6_000
            readTimeout = 6_000
            setRequestProperty("Authorization", "Bearer $idToken")
            setRequestProperty("Accept", "application/json")
        }
        try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()

            if (code == 200) {
                val root = JSONObject(body)
                val fields = root.optJSONObject("fields")
                    ?: return@withContext RestAccountResult.NotFound
                fun str(key: String): String =
                    fields.optJSONObject(key)?.optString("stringValue", "") ?: ""
                val username = str("username")
                if (username.isBlank()) {
                    return@withContext RestAccountResult.NotFound
                }
                val avatarBase64 = fields.optJSONObject("avatarBase64")
                    ?.optString("stringValue", "")
                    ?.takeIf { it.isNotBlank() }
                return@withContext RestAccountResult.Found(
                    UserAccount(
                        docId = userId,
                        userId = str("userId").ifBlank { userId },
                        username = username,
                        usernameLower = str("usernameLower").ifBlank { username.lowercase() },
                        email = str("email"),
                        avatarId = str("avatarId").ifBlank { "kingfisher" },
                        avatarBase64 = avatarBase64
                    )
                )
            }

            if (code == 404) {
                val lower = body.lowercase()
                if (lower.contains("database") && lower.contains("does not exist")) {
                    return@withContext RestAccountResult.Error(
                        "Cloud-Datenbank ($databaseId) nicht gefunden (404)."
                    )
                }
                return@withContext RestAccountResult.NotFound
            }

            val errMsg = runCatching {
                JSONObject(body).optJSONObject("error")?.optString("message")
            }.getOrNull()?.takeIf { it.isNotBlank() } ?: body.take(180)

            Log.w("FirestoreRest", "REST GET users/$userId failed HTTP $code: $errMsg")
            RestAccountResult.Error("Cloud-Fehler ($code): $errMsg")
        } finally {
            conn.disconnect()
        }
    } catch (e: Exception) {
        Log.w("FirestoreRest", "REST GET users/$userId exception", e)
        RestAccountResult.Error(
            "Netzwerkfehler beim Laden des Profils: ${e.localizedMessage ?: e.javaClass.simpleName}"
        )
    }
}

internal suspend fun saveProfileViaRest(
    auth: FirebaseAuth,
    databaseId: String,
    userId: String,
    email: String,
    username: String,
    usernameLower: String,
    avatarId: String,
    avatarBase64: String?,
    weekKey: String,
    monthKey: String,
    yearKey: String
): Result<Unit> = withContext(Dispatchers.IO) {
    try {
        val user = auth.currentUser
            ?: return@withContext Result.failure(IllegalStateException("Nicht angemeldet."))
        val projectId = FirebaseApp.getInstance().options.projectId
            ?.takeIf { it.isNotBlank() }
            ?: return@withContext Result.failure(IllegalStateException("Firebase Project-ID fehlt."))
        val idToken = user.getIdToken(false).await().token
            ?: return@withContext Result.failure(IllegalStateException("Kein Auth-Token erhalten."))

        val encProject = URLEncoder.encode(projectId, "UTF-8")
        val encDb = URLEncoder.encode(databaseId, "UTF-8")
        val basePath = "projects/$projectId/databases/$databaseId/documents"
        val userDocName = "$basePath/users/$userId"
        val publicDocName = "$basePath/publicProfiles/$userId"

        fun strField(value: String) = JSONObject().put("stringValue", value)
        fun intField(value: Long) = JSONObject().put("integerValue", value.toString())
        fun boolField(value: Boolean) = JSONObject().put("booleanValue", value)

        val userFields = JSONObject().apply {
            put("userId", strField(userId))
            put("username", strField(username))
            put("usernameLower", strField(usernameLower))
            put("email", strField(email))
            put("avatarId", strField(avatarId))
            if (avatarBase64 != null) put("avatarBase64", strField(avatarBase64))
        }

        val publicFields = JSONObject().apply {
            put("userId", strField(userId))
            put("username", strField(username))
            put("usernameLower", strField(usernameLower))
            put("avatarId", strField(avatarId))
            if (avatarBase64 != null) put("avatarBase64", strField(avatarBase64))
            put("publicProfile", boolField(true))
            put("totalBirds", intField(0))
            put("totalSpecies", intField(0))
            put("totalPoints", intField(0))
            put("rarity1Species", intField(0))
            put("rarity2Species", intField(0))
            put("rarity3Species", intField(0))
            put("rarity4Species", intField(0))
            put("rarity5Species", intField(0))
            put("rarity1Birds", intField(0))
            put("rarity2Birds", intField(0))
            put("rarity3Birds", intField(0))
            put("rarity4Birds", intField(0))
            put("rarity5Birds", intField(0))
            put("weekKey", strField(weekKey))
            put("weekBirds", intField(0))
            put("weekPoints", intField(0))
            put("monthKey", strField(monthKey))
            put("monthBirds", intField(0))
            put("monthPoints", intField(0))
            put("yearKey", strField(yearKey))
            put("yearBirds", intField(0))
            put("yearPoints", intField(0))
        }

        fun timestampTransforms(docPath: String) = JSONArray().apply {
            put(JSONObject().put("fieldPath", "createdAt").put("setToServerValue", "REQUEST_TIME"))
            put(JSONObject().put("fieldPath", "updatedAt").put("setToServerValue", "REQUEST_TIME"))
        }

        val writes = JSONArray().apply {
            put(
                JSONObject().apply {
                    put("update", JSONObject().put("name", userDocName).put("fields", userFields))
                    put("updateTransforms", timestampTransforms(userDocName))
                }
            )
            put(
                JSONObject().apply {
                    put("update", JSONObject().put("name", publicDocName).put("fields", publicFields))
                    put("updateTransforms", timestampTransforms(publicDocName))
                }
            )
        }

        val payload = JSONObject().put("writes", writes).toString()
        val endpoint =
            "https://firestore.googleapis.com/v1/projects/$encProject/databases/$encDb/documents:commit"
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 8_000
            readTimeout = 8_000
            doOutput = true
            setRequestProperty("Authorization", "Bearer $idToken")
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        }
        try {
            conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code in 200..299) {
                Result.success(Unit)
            } else {
                val errMsg = runCatching {
                    JSONObject(body).optJSONObject("error")?.optString("message")
                }.getOrNull()?.takeIf { it.isNotBlank() } ?: body.take(180)
                Result.failure(IllegalStateException("Profil-Speicherfehler ($code): $errMsg"))
            }
        } finally {
            conn.disconnect()
        }
    } catch (e: Exception) {
        Result.failure(e)
    }
}
