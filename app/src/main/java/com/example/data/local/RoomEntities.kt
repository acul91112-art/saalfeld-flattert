package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "bird_species")
data class BirdSpeciesEntity(
    @PrimaryKey val id: String,
    val germanName: String,
    val scientificName: String,
    val family: String,
    val rarity: Int,
    val habitat: String,
    val cachedImageUrl: String? = null
)

@Entity(tableName = "user_species_progress", primaryKeys = ["userId", "speciesId"])
data class UserSpeciesProgressEntity(
    val userId: String,
    val speciesId: String,
    val rarity: Int,
    val count: Int,
    val discovered: Boolean,
    val firstDiscoveredAt: Long,
    val updatedAt: Long
)

@Entity(tableName = "pending_sightings")
data class PendingSightingEntity(
    @PrimaryKey val sightingId: String,
    val userId: String,
    val speciesId: String,
    val germanName: String,
    val rarity: Int,
    val count: Int,
    val pointsEarned: Long,
    val source: String,
    val weekKey: String,
    val monthKey: String,
    val yearKey: String,
    val createdAtMillis: Long,
    val synced: Boolean = false
)
