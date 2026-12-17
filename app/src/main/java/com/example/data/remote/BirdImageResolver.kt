package com.example.data.remote

import android.util.Log
import com.example.data.local.BirdCatalogStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

class BirdImageResolver(private val catalogStore: BirdCatalogStore) {
    private val memoryCache = ConcurrentHashMap<String, String>()
    private val failedIds = ConcurrentHashMap.newKeySet<String>()
    private val networkSemaphore = Semaphore(4)

    suspend fun resolveImageUrl(speciesId: String, scientificName: String, existingUrl: String?): String? {
        if (!existingUrl.isNullOrBlank()) {
            memoryCache[speciesId] = existingUrl
            return existingUrl
        }
        memoryCache[speciesId]?.let { return it }
        catalogStore.getCachedImageUrl(speciesId)?.let { cached ->
            memoryCache[speciesId] = cached
            return cached
        }
        if (failedIds.contains(speciesId)) return null

        return networkSemaphore.withPermit {
            memoryCache[speciesId]?.let { return@withPermit it }
            val resolved = withContext(Dispatchers.IO) {
                fetchWikipediaThumbnail("de", scientificName)
                    ?: fetchWikipediaThumbnail("en", scientificName)
            }
            if (!resolved.isNullOrBlank()) {
                memoryCache[speciesId] = resolved
                try {
                    catalogStore.updateCachedImageUrl(speciesId, resolved)
                } catch (e: Exception) {
                    Log.w(TAG, "Could not persist cached image URL for $speciesId", e)
                }
                resolved
            } else {
                failedIds.add(speciesId)
                null
            }
        }
    }

    private fun fetchWikipediaThumbnail(lang: String, scientificName: String): String? {
        var connection: HttpURLConnection? = null
        return try {
            val encoded = URLEncoder.encode(scientificName.trim().replace(' ', '_'), "UTF-8")
            val url = URL("https://$lang.wikipedia.org/api/rest_v1/page/summary/$encoded")
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 5000
                setRequestProperty("User-Agent", "SaalfeldFlattertApp/3.0 (Android Bird Guide)")
                setRequestProperty("Accept", "application/json")
            }
            if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                val thumb = json.optJSONObject("thumbnail")?.optString("source")
                val original = json.optJSONObject("originalimage")?.optString("source")
                listOfNotNull(thumb, original).firstOrNull { candidate ->
                    val low = candidate.lowercase().substringBefore('?')
                    candidate.startsWith("http") &&
                        !low.endsWith(".svg") &&
                        !low.contains(".svg/") &&
                        !low.contains("range") &&
                        !low.contains("distribution") &&
                        !low.contains("verbreitung")
                }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    companion object {
        private const val TAG = "BirdImageResolver"
    }
}
