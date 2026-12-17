package com.example.data.remote

import android.util.Log
import com.example.data.model.UserAccount
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.resume

internal sealed interface RestAccountResult {
    data class Found(val account: UserAccount) : RestAccountResult
    data object NotFound : RestAccountResult
    data class Error(val message: String) : RestAccountResult
}

private val restExecutor = Executors.newCachedThreadPool()

internal suspend fun <T> awaitTaskSafely(
    timeoutMs: Long,
    taskProvider: () -> Task<T>
): Result<T> {
    return try {
        val value = withTimeout(timeoutMs) {
            suspendCancellableCoroutine<T> { cont ->
                val future = restExecutor.submit {
                    try {
                        val task = taskProvider()
                        task.addOnCompleteListener(restExecutor) { completed ->
                            if (!cont.isActive) return@addOnCompleteListener
                            when {
                                completed.isSuccessful -> {
                                    @Suppress("UNCHECKED_CAST")
                                    cont.resume(completed.result as T)
                                }
                                completed.isCanceled -> {
                                    cont.resumeWith(
                                        Result.failure(
                                            IllegalStateException("Firebase-Anfrage wurde abgebrochen.")
                                        )
                                    )
                                }
                                else -> {
                                    cont.resumeWith(
                                        Result.failure(
                                            completed.exception
                                                ?: IllegalStateException("Unbekannter Firebase-Fehler.")
                                        )
                                    )
                                }
                            }
                        }
                    } catch (t: Throwable) {
                        if (cont.isActive) {
                            cont.resumeWith(Result.failure(t))
                        }
                    }
                }
                cont.invokeOnCancellation {
                    future.cancel(true)
                }
            }
        }
        Result.success(value)
    } catch (e: TimeoutCancellationException) {
        currentCoroutineContext().ensureActive()
        Result.failure(e)
    } catch (e: CancellationException) {
        throw e
    } catch (t: Throwable) {
        Result.failure(t)
    }
}

private suspend fun executeHttpWithHardTimeout(
    timeoutMs: Long,
    block: (onConnectionCreated: (HttpURLConnection) -> Unit) -> Pair<Int, String>
): Pair<Int, String> {
    val activeConn = AtomicReference<HttpURLConnection?>(null)
    return withTimeout(timeoutMs) {
        suspendCancellableCoroutine { cont ->
            val future = restExecutor.submit {
                try {
                    val result = block { conn ->
                        activeConn.set(conn)
                        if (cont.isCancelled) {
                            runCatching { conn.disconnect() }
                        }
                    }
                    if (cont.isActive) {
                        cont.resume(result)
                    }
                } catch (t: Throwable) {
                    if (cont.isActive) {
                        cont.resumeWith(Result.failure(t))
                    }
                }
            }
            cont.invokeOnCancellation {
                future.cancel(true)
                runCatching { activeConn.get()?.disconnect() }
            }
        }
    }
}

internal suspend fun fetchUserAccountViaRest(
    auth: FirebaseAuth,
    databaseId: String,
    userId: String,
    onStep: (String) -> Unit = {}
): RestAccountResult {
    return try {
        val user = auth.currentUser
            ?: return RestAccountResult.Error("Nicht bei Google/Firebase angemeldet.")
        val projectId = FirebaseApp.getInstance().options.projectId
            ?.takeIf { it.isNotBlank() }
            ?: return RestAccountResult.Error("Firebase Project-ID fehlt.")

        onStep("2/3 Hole Anmelde-Token...")
        val tokenResult = awaitTaskSafely(4_000L) { user.getIdToken(false) }
        val idToken = tokenResult.fold(
            onSuccess = { it.token },
            onFailure = { err ->
                if (err is TimeoutCancellationException) {
                    return RestAccountResult.Error("Auth-Token konnte nicht innerhalb von 4 s geladen werden.")
                }
                return RestAccountResult.Error(
                    "Auth-Token-Fehler: ${err.localizedMessage ?: err.javaClass.simpleName}"
                )
            }
        ) ?: return RestAccountResult.Error("Kein Firebase Auth-Token erhalten.")

        val encProject = URLEncoder.encode(projectId, "UTF-8")
        val encDb = URLEncoder.encode(databaseId, "UTF-8")
        val encUid = URLEncoder.encode(userId, "UTF-8")
        val endpoint =
            "https://firestore.googleapis.com/v1/projects/$encProject/databases/$encDb/documents/users/$encUid"

        onStep("3/3 Direkte Cloud-Abfrage (HTTPS)...")
        val (code, body) = try {
            executeHttpWithHardTimeout(5_500L) { registerConn ->
                val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 5_000
                    readTimeout = 5_000
                    setRequestProperty("Authorization", "Bearer $idToken")
                    setRequestProperty("Accept", "application/json")
                }
                registerConn(conn)
                try {
                    val status = conn.responseCode
                    val stream = if (status in 200..299) conn.inputStream else conn.errorStream
                    val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                    status to text
                } finally {
                    conn.disconnect()
                }
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            return RestAccountResult.Error(
                "Cloud-Server (HTTPS) antwortet nach 5 s nicht. Bitte WLAN/Mobilfunk oder VPN/Adblocker prüfen."
            )
        }

        if (code == 200) {
            val root = JSONObject(body)
            val fields = root.optJSONObject("fields")
                ?: return RestAccountResult.NotFound
            fun str(key: String): String =
                fields.optJSONObject(key)?.optString("stringValue", "") ?: ""
            val username = str("username")
            if (username.isBlank()) {
                return RestAccountResult.NotFound
            }
            val avatarBase64 = fields.optJSONObject("avatarBase64")
                ?.optString("stringValue", "")
                ?.takeIf { it.isNotBlank() }
            return RestAccountResult.Found(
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
                return RestAccountResult.Error(
                    "Cloud-Datenbank ($databaseId) nicht gefunden (404)."
                )
            }
            return RestAccountResult.NotFound
        }

        val errMsg = runCatching {
            JSONObject(body).optJSONObject("error")?.optString("message")
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: body.take(180)

        Log.w("FirestoreRest", "REST GET users/$userId failed HTTP $code: $errMsg")
        RestAccountResult.Error("Cloud-Fehler ($code): $errMsg")
    } catch (e: CancellationException) {
        throw e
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
): Result<Unit> {
    return try {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("Nicht angemeldet."))
        val projectId = FirebaseApp.getInstance().options.projectId
            ?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("Firebase Project-ID fehlt."))
        val idToken = awaitTaskSafely(4_000L) { user.getIdToken(false) }
            .getOrElse { err -> return Result.failure(err) }
            .token ?: return Result.failure(IllegalStateException("Kein Auth-Token erhalten."))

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

        fun timestampTransforms() = JSONArray().apply {
            put(JSONObject().put("fieldPath", "createdAt").put("setToServerValue", "REQUEST_TIME"))
            put(JSONObject().put("fieldPath", "updatedAt").put("setToServerValue", "REQUEST_TIME"))
        }

        val writes = JSONArray().apply {
            put(
                JSONObject().apply {
                    put("update", JSONObject().put("name", userDocName).put("fields", userFields))
                    put("updateTransforms", timestampTransforms())
                }
            )
            put(
                JSONObject().apply {
                    put("update", JSONObject().put("name", publicDocName).put("fields", publicFields))
                    put("updateTransforms", timestampTransforms())
                }
            )
        }

        val payload = JSONObject().put("writes", writes).toString()
        val endpoint =
            "https://firestore.googleapis.com/v1/projects/$encProject/databases/$encDb/documents:commit"

        val (code, body) = executeHttpWithHardTimeout(8_000L) { registerConn ->
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 7_000
                readTimeout = 7_000
                doOutput = true
                setRequestProperty("Authorization", "Bearer $idToken")
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }
            registerConn(conn)
            try {
                conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
                val status = conn.responseCode
                val stream = if (status in 200..299) conn.inputStream else conn.errorStream
                val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                status to text
            } finally {
                conn.disconnect()
            }
        }

        if (code in 200..299) {
            Result.success(Unit)
        } else {
            val errMsg = runCatching {
                JSONObject(body).optJSONObject("error")?.optString("message")
            }.getOrNull()?.takeIf { it.isNotBlank() } ?: body.take(180)
            Result.failure(IllegalStateException("Profil-Speicherfehler ($code): $errMsg"))
        }
    } catch (e: TimeoutCancellationException) {
        currentCoroutineContext().ensureActive()
        Result.failure(IllegalStateException("Zeitüberschreitung beim Speichern per HTTPS."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
