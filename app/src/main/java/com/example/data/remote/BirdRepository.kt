package com.example.data.remote

import android.content.Context
import android.util.Log
import com.example.data.local.BirdCatalogStore
import com.example.data.local.LocalAccountStore
import com.example.data.local.SaalfeldDatabase
import com.example.data.local.SpeciesProgressRecord
import com.example.data.model.BirdSpecies
import com.example.data.model.BirdWithProgress
import com.example.data.model.FriendLinkDoc
import com.example.data.model.PersonalStats
import com.example.data.model.PublicBirdProfile
import com.example.data.model.SightingSource
import com.example.data.model.UserAccount
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

data class SightingResult(
    val species: BirdSpecies,
    val addedCount: Int,
    val newTotalForSpecies: Int,
    val pointsEarned: Long,
    val isFirstDiscovery: Boolean,
    val syncedToCloud: Boolean
)

class BirdRepository(
    private val appContext: Context,
    private val accountStore: LocalAccountStore,
    private val catalogStore: BirdCatalogStore,
    val imageResolver: BirdImageResolver
) {
    constructor(context: Context) : this(
        appContext = context.applicationContext,
        accountStore = LocalAccountStore.getInstance(context.applicationContext),
        catalogStore = BirdCatalogStore.getInstance(context.applicationContext),
        imageResolver = BirdImageResolver(
            BirdCatalogStore.getInstance(context.applicationContext)
        )
    )

    fun observeAccount(userId: String): Flow<UserAccount?> {
        return accountStore.accounts.map { list ->
            list.firstOrNull { it.userId == userId }
        }
    }

    fun getBirdsSnapshot(userId: String): List<BirdWithProgress> {
        val speciesList = catalogStore.getSnapshot()
        val progressMap = accountStore.getUserProgressSnapshot(userId)
        return speciesList.map { species ->
            val progress = progressMap[species.id]
            BirdWithProgress(
                species = species,
                discovered = progress?.discovered == true,
                count = progress?.count ?: 0,
                firstDiscoveredAt = progress?.firstDiscoveredAt
            )
        }
    }

    fun observeBirdsWithProgress(userId: String): Flow<List<BirdWithProgress>> {
        return combine(
            catalogStore.species,
            accountStore.observeUserProgress(userId)
        ) { speciesList, progressMap ->
            speciesList.map { species ->
                val progress = progressMap[species.id]
                BirdWithProgress(
                    species = species,
                    discovered = progress?.discovered == true,
                    count = progress?.count ?: 0,
                    firstDiscoveredAt = progress?.firstDiscoveredAt
                )
            }
        }
    }

    fun observePersonalStats(
        userId: String,
        publicProfileFlow: Flow<PublicBirdProfile?>
    ): Flow<PersonalStats> {
        return combine(
            accountStore.observeUserProgress(userId),
            publicProfileFlow
        ) { progressMap, profile ->
            val progressList = progressMap.values
            val localBirds = progressList.sumOf { it.count }
            val localSpecies = progressList.count { it.discovered }
            val speciesByRarity = (1..5).associateWith { rarity ->
                progressList.count { it.discovered && it.rarity == rarity }
            }
            val birdsByRarity = (1..5).associateWith { rarity ->
                progressList.filter { it.rarity == rarity }.sumOf { it.count }
            }
            val computedPoints = progressList.sumOf { item ->
                item.count.toLong() * (item.rarity * 10L) + if (item.discovered) item.rarity * 50L else 0L
            }
            PersonalStats(
                totalBirds = maxOf(localBirds, profile?.totalBirds?.toInt() ?: 0),
                discoveredSpecies = maxOf(localSpecies, profile?.totalSpecies?.toInt() ?: 0),
                totalPoints = maxOf(computedPoints, profile?.totalPoints ?: 0L),
                speciesByRarity = speciesByRarity,
                birdsByRarity = birdsByRarity,
                pendingSyncCount = 0
            )
        }
    }

    fun observeMyPublicProfile(userId: String): Flow<PublicBirdProfile?> {
        return accountStore.publicProfiles.map { list ->
            list.firstOrNull { it.userId == userId }
        }
    }

    fun observePublicProfiles(): Flow<List<PublicBirdProfile>> {
        return accountStore.publicProfiles
    }

    fun observeFriends(userId: String): Flow<List<FriendLinkDoc>> {
        return accountStore.friendsByOwner.map { map ->
            map[userId].orEmpty()
        }
    }

    suspend fun saveOrUpdateProfile(
        userId: String,
        usernameInput: String,
        avatarId: String,
        avatarBase64: String?
    ): Result<Unit> {
        val result = accountStore.updateProfile(
            userId = userId,
            usernameInput = usernameInput,
            avatarId = avatarId,
            avatarBase64 = avatarBase64
        )
        if (result.isSuccess) {
            accountStore.refreshStatsFromProgress(userId)
        }
        return result.map { }
    }

    suspend fun migrateLegacyRoomProgressIfAny(userId: String) {
        withContext(Dispatchers.IO) {
            try {
                val dao = SaalfeldDatabase.getInstance(appContext).birdDao()
                val legacyProgress = dao.getUserProgressOnce(userId)
                if (legacyProgress.isNotEmpty()) {
                    accountStore.importProgressIfMissing(
                        userId = userId,
                        records = legacyProgress.map {
                            SpeciesProgressRecord(
                                speciesId = it.speciesId,
                                rarity = it.rarity,
                                count = it.count,
                                discovered = it.discovered,
                                firstDiscoveredAt = it.firstDiscoveredAt,
                                updatedAt = it.updatedAt
                            )
                        }
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Optional legacy Room progress migration skipped", e)
            }
        }
    }

    fun refreshLocalProfileStats(userId: String) {
        accountStore.refreshStatsFromProgress(userId)
    }

    fun recordSighting(
        userId: String,
        species: BirdSpecies,
        count: Int,
        source: SightingSource
    ): Result<SightingResult> {
        if (count !in 1..10_000) {
            return Result.failure(IllegalArgumentException("Anzahl muss zwischen 1 und 10.000 liegen."))
        }
        return try {
            val outcome = accountStore.recordSighting(
                userId = userId,
                species = species,
                count = count
            )
            Result.success(
                SightingResult(
                    species = species,
                    addedCount = count,
                    newTotalForSpecies = outcome.newTotalForSpecies,
                    pointsEarned = outcome.pointsEarned,
                    isFirstDiscovery = outcome.isFirstDiscovery,
                    syncedToCloud = true
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to record sighting", e)
            Result.failure(e)
        }
    }

    fun addFriend(userId: String, friend: PublicBirdProfile): Result<Unit> {
        return accountStore.addFriend(userId, friend)
    }

    fun removeFriend(userId: String, friendUid: String): Result<Unit> {
        return accountStore.removeFriend(userId, friendUid)
    }

    companion object {
        private const val TAG = "BirdRepository"
    }
}
