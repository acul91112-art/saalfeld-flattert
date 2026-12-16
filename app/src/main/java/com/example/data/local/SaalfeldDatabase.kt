package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray

@Database(
    entities = [
        BirdSpeciesEntity::class,
        UserSpeciesProgressEntity::class,
        PendingSightingEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class SaalfeldDatabase : RoomDatabase() {
    abstract fun birdDao(): BirdDao

    companion object {
        @Volatile
        private var INSTANCE: SaalfeldDatabase? = null
        private val seedMutex = Mutex()

        fun getInstance(context: Context): SaalfeldDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SaalfeldDatabase::class.java,
                    "saalfeld_flattert.db"
                ).build().also { INSTANCE = it }
            }
        }

        suspend fun ensureCatalogSeeded(context: Context) {
            seedMutex.withLock {
                val db = getInstance(context)
                val dao = db.birdDao()
                if (dao.getSpeciesCount() >= 300) return
                withContext(Dispatchers.IO) {
                    val jsonText = context.applicationContext.assets
                        .open("thuringia_birds.json")
                        .bufferedReader()
                        .use { it.readText() }
                    val array = JSONArray(jsonText)
                    val entities = buildList(array.length()) {
                        for (i in 0 until array.length()) {
                            val obj = array.getJSONObject(i)
                            add(
                                BirdSpeciesEntity(
                                    id = obj.getString("id"),
                                    germanName = obj.getString("germanName"),
                                    scientificName = obj.getString("scientificName"),
                                    family = obj.getString("family"),
                                    rarity = obj.getInt("rarity"),
                                    habitat = obj.getString("habitat")
                                )
                            )
                        }
                    }
                    dao.insertSpecies(entities)
                }
            }
        }
    }
}
