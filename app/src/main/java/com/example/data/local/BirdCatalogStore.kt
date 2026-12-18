package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.example.data.model.BirdSpecies
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray

class BirdCatalogStore private constructor(context: Context) {
    private val appContext = context.applicationContext
    private val imagePrefs: SharedPreferences =
        appContext.getSharedPreferences(IMAGE_PREFS_NAME, Context.MODE_PRIVATE)
    private val lock = Any()

    private val _species = MutableStateFlow<List<BirdSpecies>>(emptyList())
    val species: StateFlow<List<BirdSpecies>> = _species.asStateFlow()

    init {
        loadFromAssetsSync()
    }

    fun getSnapshot(): List<BirdSpecies> {
        if (_species.value.isEmpty()) {
            loadFromAssetsSync()
        }
        return _species.value
    }

    fun updateCachedImageUrl(speciesId: String, url: String) {
        if (url.isBlank()) return
        synchronized(lock) {
            imagePrefs.edit().putString(speciesId, url).apply()
            _species.value = _species.value.map { item ->
                if (item.id == speciesId) item.copy(imageUrl = url) else item
            }
        }
    }

    fun getCachedImageUrl(speciesId: String): String? {
        return imagePrefs.getString(speciesId, null)?.takeIf { it.isNotBlank() }
    }

    private fun loadFromAssetsSync() {
        synchronized(lock) {
            if (_species.value.isNotEmpty()) return
            try {
                val jsonText = appContext.assets
                    .open(ASSET_FILE)
                    .bufferedReader()
                    .use { it.readText() }
                val array = JSONArray(jsonText)
                val cachedUrls = imagePrefs.all
                val parsed = buildList(array.length()) {
                    for (i in 0 until array.length()) {
                        try {
                            val obj = array.getJSONObject(i)
                            val id = obj.getString("id")
                            val bundledUrl = obj.optString("imageUrl", "").takeIf { it.isNotBlank() }
                            val cachedUrl = (cachedUrls[id] as? String)?.takeIf { it.isNotBlank() }
                            val attribution = obj.optString("imageAttribution", "").takeIf { it.isNotBlank() }
                                ?: "Wikipedia / Wikimedia Commons"
                            add(
                                BirdSpecies(
                                    id = id,
                                    germanName = obj.getString("germanName"),
                                    scientificName = obj.getString("scientificName"),
                                    family = obj.getString("family"),
                                    rarity = obj.getInt("rarity"),
                                    habitat = obj.getString("habitat"),
                                    imageUrl = bundledUrl ?: cachedUrl,
                                    imageAttribution = attribution
                                )
                            )
                        } catch (itemErr: Exception) {
                            Log.w(TAG, "Skipping malformed bird entry at index $i", itemErr)
                        }
                    }
                }.sortedWith(
                    compareBy<BirdSpecies> { it.rarity }
                        .thenBy { it.germanName }
                )
                _species.value = parsed
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load $ASSET_FILE", e)
            }
        }
    }

    companion object {
        private const val TAG = "BirdCatalogStore"
        private const val ASSET_FILE = "thuringia_birds.json"
        private const val IMAGE_PREFS_NAME = "saalfeld_image_cache"

        @Volatile
        private var INSTANCE: BirdCatalogStore? = null

        fun getInstance(context: Context): BirdCatalogStore {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: BirdCatalogStore(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
