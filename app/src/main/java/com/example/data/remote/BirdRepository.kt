package com.example.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.example.data.local.BirdCatalogStore
import com.example.data.local.LocalAccountStore
import com.example.data.local.PhotoStorageManager
import com.example.data.local.SaalfeldDatabase
import com.example.data.local.SpeciesProgressRecord
import com.example.data.model.BirdSpecies
import com.example.data.model.BirdWithProgress
import com.example.data.model.FriendActivityEntry
import com.example.data.model.FriendLinkDoc
import com.example.data.model.FriendRequestDoc
import com.example.data.model.PersonalStats
import com.example.data.model.PublicBirdProfile
import com.example.data.model.SavedBirdPhoto
import com.example.data.model.SightingEntry
import com.example.data.model.SightingSource
import com.example.data.model.UserAccount
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.UUID

data class SightingResult(
    val sightingId: String,
    val species: BirdSpecies,
    val addedCount: Int,
    val newTotalForSpecies: Int,
    val pointsEarned: Long,
    val xpEarned: Long,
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

    fun observeUserSightings(userId: String): Flow<List<SightingEntry>> {
        return accountStore.observeUserSightings(userId)
    }

    fun observeSharedMapSightings(currentUserId: String): Flow<List<SightingEntry>> {
        return combine(
            accountStore.observeAllSightings(),
            accountStore.friendsByOwner,
            accountStore.shareLocationsByUser
        ) { allSightings, friendsMap, shareMap ->
            val friendUids = friendsMap[currentUserId].orEmpty().map { it.friendUid }.toSet()
            val ownPins = allSightings[currentUserId].orEmpty()
                .filter { it.latitude != null && it.longitude != null }
            val friendPins = friendUids.flatMap { fid ->
                val friendAllowsSharing = shareMap[fid] == true
                if (!friendAllowsSharing) emptyList()
                else allSightings[fid].orEmpty().filter {
                    it.shareLocationWithFriends && it.latitude != null && it.longitude != null
                }
            }
            (ownPins + friendPins).sortedByDescending { it.observedAtMillis }
        }
    }

    fun observeFriendActivities(currentUserId: String): Flow<List<FriendActivityEntry>> {
        return combine(
            accountStore.observeAllSightings(),
            accountStore.friendsByOwner,
            accountStore.publicProfiles,
            catalogStore.species,
            accountStore.shareLocationsByUser
        ) { allSightings, friendsMap, profiles, catalog, shareMap ->
            val friendUids = friendsMap[currentUserId].orEmpty().map { it.friendUid }.toSet()
            if (friendUids.isEmpty()) return@combine emptyList()
            val profileById = profiles.associateBy { it.userId }
            val speciesById = catalog.associateBy { it.id }

            friendUids.flatMap { fid ->
                val profile = profileById[fid] ?: return@flatMap emptyList()
                val friendAllowsSharing = shareMap[fid] == true
                allSightings[fid].orEmpty().mapNotNull { sighting ->
                    val species = speciesById[sighting.speciesId] ?: return@mapNotNull null
                    val visibleLocation = if (friendAllowsSharing && sighting.shareLocationWithFriends) {
                        sighting.locationLabel
                    } else {
                        null
                    }
                    FriendActivityEntry(
                        id = sighting.id,
                        userId = fid,
                        username = profile.username,
                        avatarId = profile.avatarId,
                        avatarBase64 = profile.avatarBase64,
                        speciesId = species.id,
                        speciesName = species.germanName,
                        rarity = species.rarity,
                        count = sighting.count,
                        observedAtMillis = sighting.observedAtMillis,
                        sharedLocationLabel = visibleLocation
                    )
                }
            }.sortedByDescending { it.observedAtMillis }.take(40)
        }
    }

    fun observeUserPhotos(userId: String): Flow<List<SavedBirdPhoto>> {
        return accountStore.observeUserPhotos(userId)
    }

    fun observeFriendRequests(userId: String): Flow<List<FriendRequestDoc>> {
        return accountStore.observeFriendRequestsForUser(userId)
    }

    fun observeShareLocationEnabled(userId: String): Flow<Boolean> {
        return accountStore.observeShareLocationEnabled(userId)
    }

    fun setShareLocationEnabled(userId: String, enabled: Boolean) {
        accountStore.setShareLocationEnabled(userId, enabled)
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
        source: SightingSource,
        observedAtMillis: Long = System.currentTimeMillis(),
        latitude: Double? = null,
        longitude: Double? = null,
        locationLabel: String? = null,
        note: String = "",
        photoId: String? = null
    ): Result<SightingResult> {
        if (count !in 1..10_000) {
            return Result.failure(IllegalArgumentException("Anzahl muss zwischen 1 und 10.000 liegen."))
        }
        return try {
            val outcome = accountStore.recordSighting(
                userId = userId,
                species = species,
                count = count,
                observedAtMillis = observedAtMillis,
                latitude = latitude,
                longitude = longitude,
                locationLabel = locationLabel,
                note = note,
                source = source,
                photoId = photoId
            )
            Result.success(
                SightingResult(
                    sightingId = outcome.sightingId,
                    species = species,
                    addedCount = count,
                    newTotalForSpecies = outcome.newTotalForSpecies,
                    pointsEarned = outcome.pointsEarned,
                    xpEarned = outcome.xpEarned,
                    isFirstDiscovery = outcome.isFirstDiscovery,
                    syncedToCloud = true
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to record sighting", e)
            Result.failure(e)
        }
    }

    fun updateSighting(
        userId: String,
        sightingId: String,
        newCount: Int,
        newObservedAtMillis: Long,
        newLatitude: Double?,
        newLongitude: Double?,
        newLocationLabel: String,
        newNote: String
    ): Result<Unit> {
        val lookup = catalogStore.getSnapshot().associateBy { it.id }
        return accountStore.updateSighting(
            userId = userId,
            sightingId = sightingId,
            newCount = newCount,
            newObservedAtMillis = newObservedAtMillis,
            newLatitude = newLatitude,
            newLongitude = newLongitude,
            newLocationLabel = newLocationLabel,
            newNote = newNote,
            speciesLookup = lookup
        )
    }

    fun deleteSighting(userId: String, sightingId: String): Result<Unit> {
        val lookup = catalogStore.getSnapshot().associateBy { it.id }
        return accountStore.deleteSighting(
            userId = userId,
            sightingId = sightingId,
            speciesLookup = lookup
        )
    }

    suspend fun saveCompressedPhoto(
        userId: String,
        bitmap: Bitmap,
        species: BirdSpecies?,
        caption: String = "",
        sightingId: String? = null
    ): Result<SavedBirdPhoto> = withContext(Dispatchers.IO) {
        try {
            val photoId = "photo_${UUID.randomUUID().toString().take(12)}"
            val path = PhotoStorageManager.saveCompressedPhoto(
                context = appContext,
                userId = userId,
                photoId = photoId,
                bitmap = bitmap
            ) ?: return@withContext Result.failure(IllegalStateException("Foto konnte nicht gespeichert werden."))

            val record = accountStore.addPhotoRecord(
                userId = userId,
                photoId = photoId,
                speciesId = species?.id,
                filePath = path,
                caption = caption,
                sightingId = sightingId
            )
            Result.success(record)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save compressed photo", e)
            Result.failure(e)
        }
    }

    fun assignPhotoToSpecies(userId: String, photoId: String, speciesId: String?, caption: String? = null) {
        accountStore.assignPhotoToSpecies(userId, photoId, speciesId, caption)
    }

    fun deletePhoto(userId: String, photoId: String): Result<Unit> {
        return try {
            val removedPath = accountStore.deletePhotoRecord(userId, photoId)
            if (removedPath != null) {
                PhotoStorageManager.deletePhotoFile(removedPath)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun sendFriendRequest(userId: String, target: PublicBirdProfile): Result<Unit> {
        return accountStore.sendFriendRequest(userId, target)
    }

    fun acceptFriendRequest(requestId: String): Result<Unit> {
        return accountStore.acceptFriendRequest(requestId)
    }

    fun declineFriendRequest(requestId: String): Result<Unit> {
        return accountStore.declineFriendRequest(requestId)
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
