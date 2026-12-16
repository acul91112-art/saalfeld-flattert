package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BirdDao {
    @Query("SELECT COUNT(*) FROM bird_species")
    suspend fun getSpeciesCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSpecies(species: List<BirdSpeciesEntity>)

    @Query("SELECT * FROM bird_species ORDER BY rarity ASC, germanName ASC")
    fun observeAllSpecies(): Flow<List<BirdSpeciesEntity>>

    @Query("SELECT * FROM bird_species ORDER BY rarity ASC, germanName ASC")
    suspend fun getAllSpeciesOnce(): List<BirdSpeciesEntity>

    @Query("SELECT * FROM bird_species WHERE id = :speciesId LIMIT 1")
    suspend fun getSpeciesById(speciesId: String): BirdSpeciesEntity?

    @Query("UPDATE bird_species SET cachedImageUrl = :url WHERE id = :speciesId")
    suspend fun updateCachedImageUrl(speciesId: String, url: String)

    @Query("SELECT * FROM user_species_progress WHERE userId = :userId")
    fun observeUserProgress(userId: String): Flow<List<UserSpeciesProgressEntity>>

    @Query("SELECT * FROM user_species_progress WHERE userId = :userId")
    suspend fun getUserProgressOnce(userId: String): List<UserSpeciesProgressEntity>

    @Query("SELECT * FROM user_species_progress WHERE userId = :userId AND speciesId = :speciesId LIMIT 1")
    suspend fun getProgressForSpecies(userId: String, speciesId: String): UserSpeciesProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgress(progress: UserSpeciesProgressEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAllProgress(progressList: List<UserSpeciesProgressEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPendingSighting(sighting: PendingSightingEntity)

    @Query("SELECT * FROM pending_sightings WHERE userId = :userId AND synced = 0 ORDER BY createdAtMillis ASC")
    suspend fun getPendingSightings(userId: String): List<PendingSightingEntity>

    @Query("SELECT COUNT(*) FROM pending_sightings WHERE userId = :userId AND synced = 0")
    fun observePendingCount(userId: String): Flow<Int>

    @Query("UPDATE pending_sightings SET synced = 1 WHERE sightingId = :sightingId")
    suspend fun markSightingSynced(sightingId: String)
}
