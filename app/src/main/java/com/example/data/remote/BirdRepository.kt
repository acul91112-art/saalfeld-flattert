package com.example.data.remote

import android.content.Context
import android.util.Log
import com.example.data.local.BirdDao
import com.example.data.local.LocalAccountStore
import com.example.data.local.SaalfeldDatabase
import com.example.data.local.UserSpeciesProgressEntity
import com.example.data.model.BirdSpecies
import com.example.data.model.BirdWithProgress
import com.example.data.model.FriendLinkDoc
import com.example.data.model.PeriodKeys
import com.example.data.model.PersonalStats
import com.example.data.model.PublicBirdProfile
import com.example.data.model.SightingSource
import com.example.data.model.UserAccount
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

data class SightingResult(
    val species: BirdSpecies,
    val addedCount: Int,
    val newTotalForSpecies: Int,
    val pointsEarned: Long,
    val isFirstDiscovery: Boolean,
    val syncedToCloud: Boolean
)

class BirdRepository(
    private val accountStore: LocalAccountStore,
    private val birdDao: BirdDao,
    val imageResolver: BirdImageResolver
) {
    constructor(context: Context) : this(
        accountStore = LocalAccountStore.getInstance(context.applicationContext),
        birdDao = SaalfeldDatabase.getInstance(context.applicationContext).birdDao(),
        imageResolver = BirdImageResolver(
            SaalfeldDatabase.getInstance(context.applicationContext).birdDao()
        )
    )

    fun observeAccount(userId: String): Flow<UserAccount?> {
        return accountStore.accounts.map { list ->
            list.firstOrNull { it.userId == userId }
        }
    }

    fun observeBirdsWithProgress(userId: String): Flow<List<BirdWithProgress>> {
        return combine(
            birdDao.observeAllSpecies(),
            birdDao.observeUserProgress(userId)
        ) { speciesList, progressList ->
            val progressMap = progressList.associateBy { it.speciesId }
            speciesList.map { entity ->
                val progress = progressMap[entity.id]
                BirdWithProgress(
                    species = BirdSpecies(
                        id = entity.id,
                        germanName = entity.germanName,
                        scientificName = entity.scientificName,
                        family = entity.family,
                        rarity = entity.rarity,
                        habitat = entity.habitat,
                        imageUrl = entity.cachedImageUrl
                    ),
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
            birdDao.observeUserProgress(userId),
            publicProfileFlow
        ) { progressList, profile ->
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
            refreshLocalProfileStats(userId)
        }
        return result.map { }
    }

    suspend fun refreshLocalProfileStats(
        userId: String,
        addedBirds: Int = 0,
        addedPoints: Long = 0L
    ) {
        val progressList = birdDao.getUserProgressOnce(userId)
        val rollup = buildStatsPayloadFromLocal(progressList)
        accountStore.updateStats(
            userId = userId,
            totalBirds = rollup.totalBirds,
            totalSpecies = rollup.totalSpecies,
            totalPoints = rollup.totalPoints,
            r1Species = rollup.r1Species,
            r2Species = rollup.r2Species,
            r3Species = rollup.r3Species,
            r4Species = rollup.r4Species,
            r5Species = rollup.r5Species,
            r1Birds = rollup.r1Birds,
            r2Birds = rollup.r2Birds,
            r3Birds = rollup.r3Birds,
            r4Birds = rollup.r4Birds,
            r5Birds = rollup.r5Birds,
            addedBirds = addedBirds,
            addedPoints = addedPoints,
            weekKey = PeriodKeys.currentWeekKey(),
            monthKey = PeriodKeys.currentMonthKey(),
            yearKey = PeriodKeys.currentYearKey()
        )
    }

    suspend fun recordSighting(
        userId: String,
        species: BirdSpecies,
        count: Int,
        source: SightingSource
    ): Result<SightingResult> {
        if (count !in 1..10_000) {
            return Result.failure(IllegalArgumentException("Anzahl muss zwischen 1 und 10.000 liegen."))
        }
        return try {
            val now = System.currentTimeMillis()
            val existing = birdDao.getProgressForSpecies(userId, species.id)
            val isFirstDiscovery = existing == null || !existing.discovered
            val newTotal = (existing?.count ?: 0) + count
            val pointsEarned = count.toLong() * species.pointsPerBird +
                if (isFirstDiscovery) species.firstDiscoveryBonus.toLong() else 0L

            birdDao.upsertProgress(
                UserSpeciesProgressEntity(
                    userId = userId,
                    speciesId = species.id,
                    rarity = species.rarity,
                    count = newTotal,
                    discovered = true,
                    firstDiscoveredAt = existing?.firstDiscoveredAt ?: now,
                    updatedAt = now
                )
            )

            refreshLocalProfileStats(
                userId = userId,
                addedBirds = count,
                addedPoints = pointsEarned
            )

            Result.success(
                SightingResult(
                    species = species,
                    addedCount = count,
                    newTotalForSpecies = newTotal,
                    pointsEarned = pointsEarned,
                    isFirstDiscovery = isFirstDiscovery,
                    syncedToCloud = true
                )
            )
        } catch (e: CancellationException) {
            throw e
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

    private data class LocalStatsRollup(
        val totalBirds: Int,
        val totalSpecies: Int,
        val totalPoints: Long,
        val r1Species: Int,
        val r2Species: Int,
        val r3Species: Int,
        val r4Species: Int,
        val r5Species: Int,
        val r1Birds: Int,
        val r2Birds: Int,
        val r3Birds: Int,
        val r4Birds: Int,
        val r5Birds: Int
    )

    private fun buildStatsPayloadFromLocal(progressList: List<UserSpeciesProgressEntity>): LocalStatsRollup {
        val totalBirds = progressList.sumOf { it.count }
        val totalSpecies = progressList.count { it.discovered }
        val totalPoints = progressList.sumOf { item ->
            item.count.toLong() * (item.rarity * 10L) + if (item.discovered) item.rarity * 50L else 0L
        }
        return LocalStatsRollup(
            totalBirds = totalBirds,
            totalSpecies = totalSpecies,
            totalPoints = totalPoints,
            r1Species = progressList.count { it.discovered && it.rarity == 1 },
            r2Species = progressList.count { it.discovered && it.rarity == 2 },
            r3Species = progressList.count { it.discovered && it.rarity == 3 },
            r4Species = progressList.count { it.discovered && it.rarity == 4 },
            r5Species = progressList.count { it.discovered && it.rarity == 5 },
            r1Birds = progressList.filter { it.rarity == 1 }.sumOf { it.count },
            r2Birds = progressList.filter { it.rarity == 2 }.sumOf { it.count },
            r3Birds = progressList.filter { it.rarity == 3 }.sumOf { it.count },
            r4Birds = progressList.filter { it.rarity == 4 }.sumOf { it.count },
            r5Birds = progressList.filter { it.rarity == 5 }.sumOf { it.count }
        )
    }

    companion object {
        private const val TAG = "BirdRepository"
    }
}
