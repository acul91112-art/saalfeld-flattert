package com.example.data.remote

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.BirdSpecies
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

data class BirdIdentificationResult(
    val matchedSpecies: BirdSpecies?,
    val candidateNames: List<BirdSpecies>,
    val confidencePercent: Int,
    val reasoning: String,
    val isBirdDetected: Boolean,
    val rawSuggestedGermanName: String? = null
)

class AiBirdIdentifier {
    private val birdSchema = Schema.obj(
        properties = mapOf(
            "isBirdDetected" to Schema.boolean(description = "True if a bird is visible in the photo"),
            "germanName" to Schema.string(description = "German name of the most likely bird species occurring in Thuringia"),
            "scientificName" to Schema.string(description = "Scientific Latin binomial name of that species"),
            "confidencePercent" to Schema.integer(description = "Confidence from 0 to 100"),
            "alternativeGermanNames" to Schema.array(
                items = Schema.string(),
                description = "Up to 3 alternative German species names from Thuringia"
            ),
            "reasoning" to Schema.string(description = "Short 1-2 sentence explanation in German of key plumage/beak features")
        ),
        optionalProperties = listOf("alternativeGermanNames")
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = birdSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary AI model timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary AI model transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun identifyBird(
        bitmap: Bitmap,
        catalog: List<BirdSpecies>
    ): BirdIdentificationResult {
        val scaledBitmap = scaleBitmapForAi(bitmap)
        val prompt = content {
            image(scaledBitmap)
            text(
                "Du bist ein erfahrener Thüringer Ornithologe für die App 'Saalfeld flattert'. " +
                    "Analysiere dieses Foto und bestimme die wahrscheinlichste in Thüringen (Deutschland) vorkommende Vogelart. " +
                    "Gib den exakten deutschen Artnamen (z. B. 'Amsel', 'Rotkehlchen', 'Eisvogel', 'Kohlmeise') " +
                    "und den wissenschaftlichen Namen an. Wenn kein Vogel erkennbar ist, setze isBirdDetected auf false und confidencePercent auf 0. " +
                    "Erkläre auf Deutsch kurz anhand von Gefieder, Schnabel oder Körperbau."
            )
        }

        val jsonString = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Die KI-Bestimmung hat keine Antwort geliefert.")
        }

        val json = JSONObject(jsonString)
        val isBird = json.optBoolean("isBirdDetected", true)
        val germanName = json.optString("germanName", "").trim()
        val scientificName = json.optString("scientificName", "").trim()
        val confidence = json.optInt("confidencePercent", 0).coerceIn(0, 100)
        val reasoning = json.optString("reasoning", "").trim()

        val altNames = mutableListOf<String>()
        val altArray = json.optJSONArray("alternativeGermanNames")
        if (altArray != null) {
            for (i in 0 until altArray.length()) {
                altArray.optString(i)?.trim()?.takeIf { it.isNotEmpty() }?.let { altNames.add(it) }
            }
        }

        val matched = findCatalogMatch(catalog, germanName, scientificName)
        val candidates = altNames.mapNotNull { findCatalogMatch(catalog, it, "") }
            .filter { it.id != matched?.id }
            .distinctBy { it.id }

        return BirdIdentificationResult(
            matchedSpecies = matched,
            candidateNames = candidates,
            confidencePercent = confidence,
            reasoning = reasoning,
            isBirdDetected = isBird,
            rawSuggestedGermanName = germanName.ifBlank { scientificName }.ifBlank { null }
        )
    }

    private fun findCatalogMatch(
        catalog: List<BirdSpecies>,
        germanName: String,
        scientificName: String
    ): BirdSpecies? {
        if (scientificName.isNotBlank()) {
            catalog.firstOrNull {
                it.scientificName.equals(scientificName, ignoreCase = true)
            }?.let { return it }
        }
        if (germanName.isNotBlank()) {
            catalog.firstOrNull {
                it.germanName.equals(germanName, ignoreCase = true)
            }?.let { return it }
            catalog.firstOrNull {
                it.germanName.contains(germanName, ignoreCase = true) ||
                    germanName.contains(it.germanName, ignoreCase = true)
            }?.let { return it }
        }
        return null
    }

    private fun scaleBitmapForAi(source: Bitmap, maxDimension: Int = 1024): Bitmap {
        val width = source.width
        val height = source.height
        if (width <= maxDimension && height <= maxDimension) return source
        val scale = maxDimension.toFloat() / maxOf(width, height).toFloat()
        val targetW = (width * scale).toInt().coerceAtLeast(1)
        val targetH = (height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }

    companion object {
        private const val TAG = "AiBirdIdentifier"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L
        private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable", "overloaded", "high demand", "resource exhausted",
            "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
        )
    }
}
