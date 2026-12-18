package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.example.data.model.BirdSpecies
import com.example.data.model.FriendLinkDoc
import com.example.data.model.FriendRequestDoc
import com.example.data.model.FriendRequestStatus
import com.example.data.model.LevelSystem
import com.example.data.model.PeriodKeys
import com.example.data.model.PublicBirdProfile
import com.example.data.model.SavedBirdPhoto
import com.example.data.model.SightingEntry
import com.example.data.model.SightingSource
import com.example.data.model.ThuringiaGeo
import com.example.data.model.TimeWindows
import com.example.data.model.UserAccount
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID

data class SpeciesProgressRecord(
    val speciesId: String,
    val rarity: Int,
    val count: Int,
    val discovered: Boolean,
    val firstDiscoveredAt: Long,
    val updatedAt: Long
)

data class SightingProgressOutcome(
    val sightingId: String,
    val newTotalForSpecies: Int,
    val pointsEarned: Long,
    val xpEarned: Long,
    val isFirstDiscovery: Boolean
)

class LocalAccountStore private constructor(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val lock = Any()

    private val _activeUserId = MutableStateFlow<String?>(null)
    val activeUserId: StateFlow<String?> = _activeUserId.asStateFlow()

    private val _accounts = MutableStateFlow<List<UserAccount>>(emptyList())
    val accounts: StateFlow<List<UserAccount>> = _accounts.asStateFlow()

    private val _publicProfiles = MutableStateFlow<List<PublicBirdProfile>>(emptyList())
    val publicProfiles: StateFlow<List<PublicBirdProfile>> = _publicProfiles.asStateFlow()

    private val _friendsByOwner = MutableStateFlow<Map<String, List<FriendLinkDoc>>>(emptyMap())
    val friendsByOwner: StateFlow<Map<String, List<FriendLinkDoc>>> = _friendsByOwner.asStateFlow()

    private val _progressByUser = MutableStateFlow<Map<String, Map<String, SpeciesProgressRecord>>>(emptyMap())
    val progressByUser: StateFlow<Map<String, Map<String, SpeciesProgressRecord>>> = _progressByUser.asStateFlow()

    private val _sightingsByUser = MutableStateFlow<Map<String, List<SightingEntry>>>(emptyMap())
    val sightingsByUser: StateFlow<Map<String, List<SightingEntry>>> = _sightingsByUser.asStateFlow()

    private val _photosByUser = MutableStateFlow<Map<String, List<SavedBirdPhoto>>>(emptyMap())
    val photosByUser: StateFlow<Map<String, List<SavedBirdPhoto>>> = _photosByUser.asStateFlow()

    private val _friendRequests = MutableStateFlow<List<FriendRequestDoc>>(emptyList())
    val friendRequests: StateFlow<List<FriendRequestDoc>> = _friendRequests.asStateFlow()

    private val _shareLocationsByUser = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    val shareLocationsByUser: StateFlow<Map<String, Boolean>> = _shareLocationsByUser.asStateFlow()

    init {
        loadFromPrefs()
    }

    fun observeUserProgress(userId: String): Flow<Map<String, SpeciesProgressRecord>> {
        return progressByUser.map { it[userId].orEmpty() }
    }

    fun getUserProgressSnapshot(userId: String): Map<String, SpeciesProgressRecord> {
        return _progressByUser.value[userId].orEmpty()
    }

    fun observeUserSightings(userId: String): Flow<List<SightingEntry>> {
        return sightingsByUser.map { map ->
            map[userId].orEmpty().sortedByDescending { it.observedAtMillis }
        }
    }

    fun observeAllSightings(): Flow<Map<String, List<SightingEntry>>> {
        return sightingsByUser
    }

    fun observeUserPhotos(userId: String): Flow<List<SavedBirdPhoto>> {
        return photosByUser.map { map ->
            map[userId].orEmpty().sortedByDescending { it.capturedAtMillis }
        }
    }

    fun observeFriendRequestsForUser(userId: String): Flow<List<FriendRequestDoc>> {
        return friendRequests.map { list ->
            list.filter { it.fromUserId == userId || it.toUserId == userId }
                .sortedByDescending { it.createdAtMillis }
        }
    }

    fun observeShareLocationEnabled(userId: String): Flow<Boolean> {
        return shareLocationsByUser.map { it[userId] ?: false }
    }

    fun signInWithName(
        nameInput: String,
        avatarId: String = "kingfisher",
        avatarBase64: String? = null
    ): Result<UserAccount> {
        val cleanName = nameInput.trim()
        if (cleanName.length !in 3..24) {
            return Result.failure(IllegalArgumentException("Bitte gib 3 bis 24 Zeichen für deinen Namen ein."))
        }
        val lower = cleanName.lowercase(Locale.GERMANY)
        val safeAvatar = avatarId.ifBlank { "kingfisher" }.take(40)

        synchronized(lock) {
            val currentAccounts = _accounts.value.toMutableList()
            val existing = currentAccounts.firstOrNull { it.usernameLower == lower }
            if (existing != null) {
                ensurePublicProfileExistsLocked(existing)
                _activeUserId.value = existing.userId
                saveToPrefsLocked()
                return Result.success(existing)
            }

            val uid = buildUserId(lower)
            val newAccount = UserAccount(
                docId = uid,
                userId = uid,
                username = cleanName,
                usernameLower = lower,
                email = "",
                avatarId = safeAvatar,
                avatarBase64 = avatarBase64
            )
            currentAccounts.add(newAccount)
            _accounts.value = currentAccounts
            ensurePublicProfileExistsLocked(newAccount)
            _activeUserId.value = uid
            saveToPrefsLocked()
            return Result.success(newAccount)
        }
    }

    fun signInExisting(userId: String): Result<UserAccount> {
        synchronized(lock) {
            val existing = _accounts.value.firstOrNull { it.userId == userId }
                ?: return Result.failure(IllegalStateException("Profil wurde nicht gefunden."))
            ensurePublicProfileExistsLocked(existing)
            _activeUserId.value = existing.userId
            saveToPrefsLocked()
            return Result.success(existing)
        }
    }

    fun signOut() {
        synchronized(lock) {
            _activeUserId.value = null
            saveToPrefsLocked()
        }
    }

    fun updateProfile(
        userId: String,
        usernameInput: String,
        avatarId: String,
        avatarBase64: String?
    ): Result<UserAccount> {
        val cleanName = usernameInput.trim()
        if (cleanName.length !in 3..24) {
            return Result.failure(IllegalArgumentException("Benutzername muss 3 bis 24 Zeichen lang sein."))
        }
        if (avatarBase64 != null && avatarBase64.length > 75_000) {
            return Result.failure(IllegalArgumentException("Profilbild ist zu groß. Bitte kleineres Bild wählen."))
        }
        val lower = cleanName.lowercase(Locale.GERMANY)
        val safeAvatar = avatarId.ifBlank { "kingfisher" }.take(40)

        synchronized(lock) {
            val conflict = _accounts.value.any { it.usernameLower == lower && it.userId != userId }
            if (conflict) {
                return Result.failure(IllegalStateException("Dieser Name ist bereits auf diesem Gerät vergeben."))
            }

            val updatedAccounts = _accounts.value.map { acc ->
                if (acc.userId == userId) {
                    acc.copy(
                        username = cleanName,
                        usernameLower = lower,
                        avatarId = safeAvatar,
                        avatarBase64 = avatarBase64
                    )
                } else {
                    acc
                }
            }
            val updatedAccount = updatedAccounts.firstOrNull { it.userId == userId }
                ?: UserAccount(
                    docId = userId,
                    userId = userId,
                    username = cleanName,
                    usernameLower = lower,
                    email = "",
                    avatarId = safeAvatar,
                    avatarBase64 = avatarBase64
                )

            _accounts.value = if (updatedAccounts.any { it.userId == userId }) {
                updatedAccounts
            } else {
                updatedAccounts + updatedAccount
            }

            val updatedProfiles = _publicProfiles.value.map { profile ->
                if (profile.userId == userId) {
                    profile.copy(
                        username = cleanName,
                        usernameLower = lower,
                        avatarId = safeAvatar,
                        avatarBase64 = avatarBase64
                    )
                } else {
                    profile
                }
            }
            _publicProfiles.value = updatedProfiles
            if (_publicProfiles.value.none { it.userId == userId }) {
                ensurePublicProfileExistsLocked(updatedAccount)
            }
            saveToPrefsLocked()
            return Result.success(updatedAccount)
        }
    }

    fun setShareLocationEnabled(userId: String, enabled: Boolean) {
        synchronized(lock) {
            val nextMap = _shareLocationsByUser.value.toMutableMap()
            nextMap[userId] = enabled
            _shareLocationsByUser.value = nextMap

            val sightingsMap = _sightingsByUser.value.toMutableMap()
            val updatedList = sightingsMap[userId].orEmpty().map {
                it.copy(shareLocationWithFriends = enabled)
            }
            sightingsMap[userId] = updatedList
            _sightingsByUser.value = sightingsMap
            saveToPrefsLocked()
        }
    }

    fun recordSighting(
        userId: String,
        species: BirdSpecies,
        count: Int,
        observedAtMillis: Long = System.currentTimeMillis(),
        latitude: Double? = null,
        longitude: Double? = null,
        locationLabel: String? = null,
        note: String = "",
        source: SightingSource = SightingSource.REGISTER,
        photoId: String? = null,
        shareLocationWithFriends: Boolean? = null
    ): SightingProgressOutcome {
        val now = System.currentTimeMillis()
        synchronized(lock) {
            val currentProgressMap = _progressByUser.value.toMutableMap()
            val userProgressMap = currentProgressMap[userId].orEmpty().toMutableMap()
            val existing = userProgressMap[species.id]
            val isFirstDiscovery = existing == null || !existing.discovered
            val newTotal = (existing?.count ?: 0) + count
            val pointsEarned = count.toLong() * species.pointsPerBird +
                if (isFirstDiscovery) species.firstDiscoveryBonus.toLong() else 0L
            val xpEarned = LevelSystem.xpForSighting(
                rarity = species.rarity,
                count = count,
                isFirstDiscovery = isFirstDiscovery,
                hasPhoto = photoId != null
            )

            val resolvedLabel = when {
                !locationLabel.isNullOrBlank() -> locationLabel.trim().take(60)
                latitude != null && longitude != null -> ThuringiaGeo.nearestLandmarkLabel(latitude, longitude)
                else -> "Saalfeld/Thüringen"
            }
            val effectiveShare = shareLocationWithFriends ?: (_shareLocationsByUser.value[userId] ?: false)
            val sightingId = "sight_${UUID.randomUUID().toString().take(12)}"

            val entry = SightingEntry(
                id = sightingId,
                userId = userId,
                speciesId = species.id,
                count = count,
                observedAtMillis = observedAtMillis,
                latitude = latitude,
                longitude = longitude,
                locationLabel = resolvedLabel,
                note = note.trim().take(240),
                source = source,
                photoId = photoId,
                shareLocationWithFriends = effectiveShare
            )

            val sightingsMap = _sightingsByUser.value.toMutableMap()
            val userSightings = sightingsMap[userId].orEmpty().toMutableList()
            userSightings.add(0, entry)
            sightingsMap[userId] = userSightings
            _sightingsByUser.value = sightingsMap

            if (photoId != null) {
                val photosMap = _photosByUser.value.toMutableMap()
                val updatedPhotos = photosMap[userId].orEmpty().map { p ->
                    if (p.id == photoId) p.copy(speciesId = species.id, sightingId = sightingId) else p
                }
                photosMap[userId] = updatedPhotos
                _photosByUser.value = photosMap
            }

            userProgressMap[species.id] = SpeciesProgressRecord(
                speciesId = species.id,
                rarity = species.rarity,
                count = newTotal,
                discovered = true,
                firstDiscoveredAt = existing?.firstDiscoveredAt ?: observedAtMillis.coerceAtMost(now),
                updatedAt = now
            )
            currentProgressMap[userId] = userProgressMap
            _progressByUser.value = currentProgressMap

            recomputeStatsLocked(
                userId = userId,
                progressList = userProgressMap.values.toList(),
                addedBirds = count,
                addedPoints = pointsEarned
            )
            saveToPrefsLocked()
            return SightingProgressOutcome(
                sightingId = sightingId,
                newTotalForSpecies = newTotal,
                pointsEarned = pointsEarned,
                xpEarned = xpEarned,
                isFirstDiscovery = isFirstDiscovery
            )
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
        newNote: String,
        speciesLookup: Map<String, BirdSpecies>
    ): Result<Unit> {
        if (newCount !in 1..10_000) {
            return Result.failure(IllegalArgumentException("Anzahl muss zwischen 1 und 10.000 liegen."))
        }
        synchronized(lock) {
            val sightingsMap = _sightingsByUser.value.toMutableMap()
            val list = sightingsMap[userId].orEmpty()
            if (list.none { it.id == sightingId }) {
                return Result.failure(IllegalStateException("Beobachtung wurde nicht gefunden."))
            }
            val resolvedLabel = when {
                newLocationLabel.isNotBlank() -> newLocationLabel.trim().take(60)
                newLatitude != null && newLongitude != null -> ThuringiaGeo.nearestLandmarkLabel(newLatitude, newLongitude)
                else -> "Saalfeld/Thüringen"
            }
            sightingsMap[userId] = list.map { item ->
                if (item.id == sightingId) {
                    item.copy(
                        count = newCount,
                        observedAtMillis = newObservedAtMillis,
                        latitude = newLatitude,
                        longitude = newLongitude,
                        locationLabel = resolvedLabel,
                        note = newNote.trim().take(240)
                    )
                } else {
                    item
                }
            }
            _sightingsByUser.value = sightingsMap
            rebuildProgressAndStatsFromSightingsLocked(userId, speciesLookup)
            saveToPrefsLocked()
            return Result.success(Unit)
        }
    }

    fun deleteSighting(
        userId: String,
        sightingId: String,
        speciesLookup: Map<String, BirdSpecies>
    ): Result<Unit> {
        synchronized(lock) {
            val sightingsMap = _sightingsByUser.value.toMutableMap()
            val list = sightingsMap[userId].orEmpty()
            val next = list.filterNot { it.id == sightingId }
            if (next.size == list.size) {
                return Result.failure(IllegalStateException("Beobachtung wurde nicht gefunden."))
            }
            sightingsMap[userId] = next
            _sightingsByUser.value = sightingsMap
            rebuildProgressAndStatsFromSightingsLocked(userId, speciesLookup)
            saveToPrefsLocked()
            return Result.success(Unit)
        }
    }

    fun addPhotoRecord(
        userId: String,
        photoId: String,
        speciesId: String?,
        filePath: String,
        caption: String = "",
        sightingId: String? = null
    ): SavedBirdPhoto {
        val record = SavedBirdPhoto(
            id = photoId,
            userId = userId,
            speciesId = speciesId,
            filePath = filePath,
            capturedAtMillis = System.currentTimeMillis(),
            caption = caption.trim().take(120),
            sightingId = sightingId
        )
        synchronized(lock) {
            val map = _photosByUser.value.toMutableMap()
            val list = map[userId].orEmpty().toMutableList()
            list.add(0, record)
            map[userId] = list
            _photosByUser.value = map
            val progressList = _progressByUser.value[userId].orEmpty().values.toList()
            recomputeStatsLocked(userId = userId, progressList = progressList)
            saveToPrefsLocked()
        }
        return record
    }

    fun assignPhotoToSpecies(userId: String, photoId: String, speciesId: String?, caption: String? = null) {
        synchronized(lock) {
            val map = _photosByUser.value.toMutableMap()
            val updated = map[userId].orEmpty().map { photo ->
                if (photo.id == photoId) {
                    photo.copy(
                        speciesId = speciesId,
                        caption = caption?.trim()?.take(120) ?: photo.caption
                    )
                } else {
                    photo
                }
            }
            map[userId] = updated
            _photosByUser.value = map
            saveToPrefsLocked()
        }
    }

    fun deletePhotoRecord(userId: String, photoId: String): String? {
        var removedPath: String? = null
        synchronized(lock) {
            val map = _photosByUser.value.toMutableMap()
            val existing = map[userId].orEmpty()
            removedPath = existing.firstOrNull { it.id == photoId }?.filePath
            map[userId] = existing.filterNot { it.id == photoId }
            _photosByUser.value = map

            val sightingsMap = _sightingsByUser.value.toMutableMap()
            sightingsMap[userId] = sightingsMap[userId].orEmpty().map { s ->
                if (s.photoId == photoId) s.copy(photoId = null) else s
            }
            _sightingsByUser.value = sightingsMap
            val progressList = _progressByUser.value[userId].orEmpty().values.toList()
            recomputeStatsLocked(userId = userId, progressList = progressList)
            saveToPrefsLocked()
        }
        return removedPath
    }

    fun sendFriendRequest(fromUserId: String, target: PublicBirdProfile): Result<Unit> {
        if (target.userId == fromUserId) {
            return Result.failure(IllegalArgumentException("Du kannst dir keine Anfrage an dich selbst senden."))
        }
        synchronized(lock) {
            val currentFriends = _friendsByOwner.value[fromUserId].orEmpty()
            if (currentFriends.any { it.friendUid == target.userId }) {
                return Result.failure(IllegalStateException("${target.username} ist bereits mit dir befreundet."))
            }
            val sender = _accounts.value.firstOrNull { it.userId == fromUserId }
                ?: return Result.failure(IllegalStateException("Aktives Profil nicht gefunden."))

            // If target already sent us a pending request, accept it immediately!
            val incoming = _friendRequests.value.firstOrNull {
                it.fromUserId == target.userId && it.toUserId == fromUserId && it.status == FriendRequestStatus.PENDING
            }
            if (incoming != null) {
                acceptFriendRequestLocked(incoming.id)
                saveToPrefsLocked()
                return Result.success(Unit)
            }

            val alreadyPending = _friendRequests.value.any {
                it.fromUserId == fromUserId && it.toUserId == target.userId && it.status == FriendRequestStatus.PENDING
            }
            if (alreadyPending) {
                return Result.failure(IllegalStateException("Freundschaftsanfrage an ${target.username} wartet bereits."))
            }

            val req = FriendRequestDoc(
                id = "freq_${UUID.randomUUID().toString().take(10)}",
                fromUserId = fromUserId,
                fromUsername = sender.username,
                toUserId = target.userId,
                toUsername = target.username,
                status = FriendRequestStatus.PENDING,
                createdAtMillis = System.currentTimeMillis()
            )
            _friendRequests.value = listOf(req) + _friendRequests.value
            saveToPrefsLocked()
            return Result.success(Unit)
        }
    }

    fun acceptFriendRequest(requestId: String): Result<Unit> {
        synchronized(lock) {
            acceptFriendRequestLocked(requestId)
            saveToPrefsLocked()
        }
        return Result.success(Unit)
    }

    fun declineFriendRequest(requestId: String): Result<Unit> {
        synchronized(lock) {
            _friendRequests.value = _friendRequests.value.map { req ->
                if (req.id == requestId) req.copy(status = FriendRequestStatus.DECLINED) else req
            }
            saveToPrefsLocked()
        }
        return Result.success(Unit)
    }

    private fun acceptFriendRequestLocked(requestId: String) {
        val targetReq = _friendRequests.value.firstOrNull { it.id == requestId } ?: return
        _friendRequests.value = _friendRequests.value.map { req ->
            if (req.id == requestId) req.copy(status = FriendRequestStatus.ACCEPTED) else req
        }
        addFriendLinkLocked(targetReq.fromUserId, targetReq.toUserId, targetReq.toUsername)
        addFriendLinkLocked(targetReq.toUserId, targetReq.fromUserId, targetReq.fromUsername)
    }

    private fun addFriendLinkLocked(ownerUid: String, friendUid: String, friendUsername: String) {
        val map = _friendsByOwner.value.toMutableMap()
        val list = map[ownerUid].orEmpty().toMutableList()
        if (list.none { it.friendUid == friendUid }) {
            list.add(
                FriendLinkDoc(
                    docId = friendUid,
                    userId = ownerUid,
                    friendUid = friendUid,
                    friendUsername = friendUsername
                )
            )
            map[ownerUid] = list
            _friendsByOwner.value = map
        }
    }

    fun importProgressIfMissing(userId: String, records: List<SpeciesProgressRecord>) {
        if (records.isEmpty()) return
        synchronized(lock) {
            val currentMap = _progressByUser.value.toMutableMap()
            val userMap = currentMap[userId].orEmpty().toMutableMap()
            var changed = false
            records.forEach { incoming ->
                val existing = userMap[incoming.speciesId]
                if (existing == null || incoming.count > existing.count) {
                    userMap[incoming.speciesId] = incoming
                    changed = true
                }
            }
            if (changed) {
                currentMap[userId] = userMap
                _progressByUser.value = currentMap
                ensureSightingsBackfilledLocked(userId, userMap)
                recomputeStatsLocked(
                    userId = userId,
                    progressList = userMap.values.toList(),
                    addedBirds = 0,
                    addedPoints = 0L
                )
                saveToPrefsLocked()
            }
        }
    }

    fun refreshStatsFromProgress(userId: String) {
        synchronized(lock) {
            val userMap = _progressByUser.value[userId].orEmpty()
            ensureSightingsBackfilledLocked(userId, userMap)
            recomputeStatsLocked(
                userId = userId,
                progressList = userMap.values.toList(),
                addedBirds = 0,
                addedPoints = 0L
            )
            saveToPrefsLocked()
        }
    }

    private fun ensureSightingsBackfilledLocked(
        userId: String,
        progressMap: Map<String, SpeciesProgressRecord>
    ) {
        if (progressMap.isEmpty()) return
        val existingSightings = _sightingsByUser.value[userId].orEmpty()
        if (existingSightings.isNotEmpty()) return

        val backfilled = progressMap.values
            .filter { it.discovered && it.count > 0 }
            .map { rec ->
                SightingEntry(
                    id = "legacy_${rec.speciesId}",
                    userId = userId,
                    speciesId = rec.speciesId,
                    count = rec.count,
                    observedAtMillis = rec.updatedAt.takeIf { it > 0L } ?: System.currentTimeMillis(),
                    latitude = null,
                    longitude = null,
                    locationLabel = "Saalfeld/Thüringen",
                    note = "Übernommene Beobachtung",
                    source = SightingSource.REGISTER,
                    photoId = null,
                    shareLocationWithFriends = false
                )
            }
        if (backfilled.isNotEmpty()) {
            val map = _sightingsByUser.value.toMutableMap()
            map[userId] = backfilled
            _sightingsByUser.value = map
        }
    }

    private fun rebuildProgressAndStatsFromSightingsLocked(
        userId: String,
        speciesLookup: Map<String, BirdSpecies>
    ) {
        val sightings = _sightingsByUser.value[userId].orEmpty()
        val grouped = sightings.groupBy { it.speciesId }
        val rebuiltMap = mutableMapOf<String, SpeciesProgressRecord>()
        grouped.forEach { (speciesId, entries) ->
            val totalCount = entries.sumOf { it.count }
            if (totalCount > 0) {
                val rarity = speciesLookup[speciesId]?.rarity
                    ?: _progressByUser.value[userId]?.get(speciesId)?.rarity
                    ?: 1
                rebuiltMap[speciesId] = SpeciesProgressRecord(
                    speciesId = speciesId,
                    rarity = rarity,
                    count = totalCount,
                    discovered = true,
                    firstDiscoveredAt = entries.minOf { it.observedAtMillis },
                    updatedAt = entries.maxOf { it.observedAtMillis }
                )
            }
        }
        val currentProgressMap = _progressByUser.value.toMutableMap()
        currentProgressMap[userId] = rebuiltMap
        _progressByUser.value = currentProgressMap
        recomputeStatsLocked(
            userId = userId,
            progressList = rebuiltMap.values.toList(),
            addedBirds = 0,
            addedPoints = 0L,
            recomputePeriodFromSightings = true
        )
    }

    private fun recomputeStatsLocked(
        userId: String,
        progressList: List<SpeciesProgressRecord>,
        addedBirds: Int = 0,
        addedPoints: Long = 0L,
        recomputePeriodFromSightings: Boolean = false
    ) {
        val totalBirds = progressList.sumOf { it.count }
        val totalSpecies = progressList.count { it.discovered }
        val totalPoints = progressList.sumOf { item ->
            item.count.toLong() * (item.rarity * 10L) + if (item.discovered) item.rarity * 50L else 0L
        }
        val r1Species = progressList.count { it.discovered && it.rarity == 1 }
        val r2Species = progressList.count { it.discovered && it.rarity == 2 }
        val r3Species = progressList.count { it.discovered && it.rarity == 3 }
        val r4Species = progressList.count { it.discovered && it.rarity == 4 }
        val r5Species = progressList.count { it.discovered && it.rarity == 5 }
        val r1Birds = progressList.filter { it.rarity == 1 }.sumOf { it.count }
        val r2Birds = progressList.filter { it.rarity == 2 }.sumOf { it.count }
        val r3Birds = progressList.filter { it.rarity == 3 }.sumOf { it.count }
        val r4Birds = progressList.filter { it.rarity == 4 }.sumOf { it.count }
        val r5Birds = progressList.filter { it.rarity == 5 }.sumOf { it.count }

        val now = System.currentTimeMillis()
        val weekKey = PeriodKeys.currentWeekKey()
        val monthKey = PeriodKeys.currentMonthKey()
        val yearKey = PeriodKeys.currentYearKey()
        val userSightings = _sightingsByUser.value[userId].orEmpty()
        val userPhotos = _photosByUser.value[userId].orEmpty()
        val rarityById = progressList.associate { it.speciesId to it.rarity }

        var nextWeekBirds = 0L
        var nextWeekPoints = 0L
        var nextMonthBirds = 0L
        var nextMonthPoints = 0L
        var nextYearBirds = 0L
        var nextYearPoints = 0L
        var computedXp = 0L

        if (userSightings.isNotEmpty()) {
            val seenSpecies = mutableSetOf<String>()
            userSightings.sortedBy { it.observedAtMillis }.forEach { entry ->
                val isFirst = seenSpecies.add(entry.speciesId)
                val rarity = rarityById[entry.speciesId] ?: 1
                val entryPoints = entry.count.toLong() * (rarity * 10L) +
                    if (isFirst) rarity * 50L else 0L
                val entryXp = LevelSystem.xpForSighting(
                    rarity = rarity,
                    count = entry.count,
                    isFirstDiscovery = isFirst,
                    hasPhoto = entry.photoId != null
                )
                computedXp += entryXp
                if (TimeWindows.isThisWeek(entry.observedAtMillis, now)) {
                    nextWeekBirds += entry.count
                    nextWeekPoints += entryPoints
                }
                if (TimeWindows.isThisMonth(entry.observedAtMillis, now)) {
                    nextMonthBirds += entry.count
                    nextMonthPoints += entryPoints
                }
                if (TimeWindows.isThisYear(entry.observedAtMillis, now)) {
                    nextYearBirds += entry.count
                    nextYearPoints += entryPoints
                }
            }
            computedXp += userPhotos.count { it.sightingId == null } * 25L
        } else {
            computedXp = progressList.filter { it.discovered }.sumOf { item ->
                LevelSystem.xpForSighting(item.rarity, item.count.coerceAtLeast(1), true, false)
            } + userPhotos.size * 25L
            progressList.filter { it.discovered && it.count > 0 && it.updatedAt > 0L }.forEach { item ->
                val pts = item.count.toLong() * (item.rarity * 10L) + item.rarity * 50L
                if (TimeWindows.isThisWeek(item.updatedAt, now)) {
                    nextWeekBirds += item.count
                    nextWeekPoints += pts
                }
                if (TimeWindows.isThisMonth(item.updatedAt, now)) {
                    nextMonthBirds += item.count
                    nextMonthPoints += pts
                }
                if (TimeWindows.isThisYear(item.updatedAt, now)) {
                    nextYearBirds += item.count
                    nextYearPoints += pts
                }
            }
        }

        val acc = _accounts.value.firstOrNull { it.userId == userId } ?: return
        ensurePublicProfileExistsLocked(acc)
        _publicProfiles.value = _publicProfiles.value.map { profile ->
            if (profile.userId != userId) {
                profile
            } else {
                profile.copy(
                    totalBirds = totalBirds.toLong(),
                    totalSpecies = totalSpecies.toLong(),
                    totalPoints = totalPoints,
                    totalXp = computedXp,
                    rarity1Species = r1Species.toLong(),
                    rarity2Species = r2Species.toLong(),
                    rarity3Species = r3Species.toLong(),
                    rarity4Species = r4Species.toLong(),
                    rarity5Species = r5Species.toLong(),
                    rarity1Birds = r1Birds.toLong(),
                    rarity2Birds = r2Birds.toLong(),
                    rarity3Birds = r3Birds.toLong(),
                    rarity4Birds = r4Birds.toLong(),
                    rarity5Birds = r5Birds.toLong(),
                    weekKey = weekKey,
                    weekBirds = nextWeekBirds,
                    weekPoints = nextWeekPoints,
                    monthKey = monthKey,
                    monthBirds = nextMonthBirds,
                    monthPoints = nextMonthPoints,
                    yearKey = yearKey,
                    yearBirds = nextYearBirds,
                    yearPoints = nextYearPoints
                )
            }
        }
    }

    fun addFriend(userId: String, target: PublicBirdProfile): Result<Unit> {
        if (target.userId == userId) {
            return Result.failure(IllegalArgumentException("Du kannst dich nicht selbst als Freund hinzufügen."))
        }
        synchronized(lock) {
            addFriendLinkLocked(userId, target.userId, target.username)
            saveToPrefsLocked()
        }
        return Result.success(Unit)
    }

    fun removeFriend(userId: String, friendUid: String): Result<Unit> {
        synchronized(lock) {
            val currentMap = _friendsByOwner.value.toMutableMap()
            currentMap[userId] = currentMap[userId].orEmpty().filterNot { it.friendUid == friendUid }
            currentMap[friendUid] = currentMap[friendUid].orEmpty().filterNot { it.friendUid == userId }
            _friendsByOwner.value = currentMap
            saveToPrefsLocked()
        }
        return Result.success(Unit)
    }

    private fun ensurePublicProfileExistsLocked(account: UserAccount) {
        if (_publicProfiles.value.any { it.userId == account.userId }) return
        val newProfile = PublicBirdProfile(
            docId = account.userId,
            userId = account.userId,
            username = account.username,
            usernameLower = account.usernameLower,
            avatarId = account.avatarId,
            avatarBase64 = account.avatarBase64,
            publicProfile = true,
            weekKey = PeriodKeys.currentWeekKey(),
            monthKey = PeriodKeys.currentMonthKey(),
            yearKey = PeriodKeys.currentYearKey()
        )
        _publicProfiles.value = _publicProfiles.value + newProfile
    }

    private fun buildUserId(usernameLower: String): String {
        val slug = usernameLower.replace(Regex("[^a-z0-9]"), "").take(12).ifBlank { "user" }
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(usernameLower.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
            .take(10)
        return "local_${slug}_$digest"
    }

    private fun loadFromPrefs() {
        val raw = prefs.getString(KEY_STATE_JSON, null)
        if (raw.isNullOrBlank()) return
        try {
            val root = JSONObject(raw)
            val active = root.optString("activeUserId", "").takeIf { it.isNotBlank() }

            val accArr = root.optJSONArray("accounts") ?: JSONArray()
            val loadedAccounts = buildList(accArr.length()) {
                for (i in 0 until accArr.length()) {
                    val obj = accArr.getJSONObject(i)
                    add(
                        UserAccount(
                            docId = obj.optString("userId"),
                            userId = obj.optString("userId"),
                            username = obj.optString("username"),
                            usernameLower = obj.optString("usernameLower"),
                            email = "",
                            avatarId = obj.optString("avatarId", "kingfisher"),
                            avatarBase64 = obj.optString("avatarBase64", "").takeIf { it.isNotBlank() }
                        )
                    )
                }
            }

            val profArr = root.optJSONArray("publicProfiles") ?: JSONArray()
            val loadedProfiles = buildList(profArr.length()) {
                for (i in 0 until profArr.length()) {
                    val obj = profArr.getJSONObject(i)
                    add(
                        PublicBirdProfile(
                            docId = obj.optString("userId"),
                            userId = obj.optString("userId"),
                            username = obj.optString("username"),
                            usernameLower = obj.optString("usernameLower"),
                            avatarId = obj.optString("avatarId", "kingfisher"),
                            avatarBase64 = obj.optString("avatarBase64", "").takeIf { it.isNotBlank() },
                            publicProfile = true,
                            totalBirds = obj.optLong("totalBirds", 0L),
                            totalSpecies = obj.optLong("totalSpecies", 0L),
                            totalPoints = obj.optLong("totalPoints", 0L),
                            totalXp = obj.optLong("totalXp", 0L),
                            rarity1Species = obj.optLong("rarity1Species", 0L),
                            rarity2Species = obj.optLong("rarity2Species", 0L),
                            rarity3Species = obj.optLong("rarity3Species", 0L),
                            rarity4Species = obj.optLong("rarity4Species", 0L),
                            rarity5Species = obj.optLong("rarity5Species", 0L),
                            rarity1Birds = obj.optLong("rarity1Birds", 0L),
                            rarity2Birds = obj.optLong("rarity2Birds", 0L),
                            rarity3Birds = obj.optLong("rarity3Birds", 0L),
                            rarity4Birds = obj.optLong("rarity4Birds", 0L),
                            rarity5Birds = obj.optLong("rarity5Birds", 0L),
                            weekKey = obj.optString("weekKey", ""),
                            weekBirds = obj.optLong("weekBirds", 0L),
                            weekPoints = obj.optLong("weekPoints", 0L),
                            monthKey = obj.optString("monthKey", ""),
                            monthBirds = obj.optLong("monthBirds", 0L),
                            monthPoints = obj.optLong("monthPoints", 0L),
                            yearKey = obj.optString("yearKey", ""),
                            yearBirds = obj.optLong("yearBirds", 0L),
                            yearPoints = obj.optLong("yearPoints", 0L)
                        )
                    )
                }
            }

            val friendsObj = root.optJSONObject("friendsByOwner") ?: JSONObject()
            val loadedFriends = mutableMapOf<String, List<FriendLinkDoc>>()
            val keys = friendsObj.keys()
            while (keys.hasNext()) {
                val ownerUid = keys.next()
                val arr = friendsObj.optJSONArray(ownerUid) ?: JSONArray()
                val list = buildList(arr.length()) {
                    for (i in 0 until arr.length()) {
                        val item = arr.getJSONObject(i)
                        add(
                            FriendLinkDoc(
                                docId = item.optString("friendUid"),
                                userId = ownerUid,
                                friendUid = item.optString("friendUid"),
                                friendUsername = item.optString("friendUsername")
                            )
                        )
                    }
                }
                loadedFriends[ownerUid] = list
            }

            val progressObj = root.optJSONObject("progressByUser") ?: JSONObject()
            val loadedProgress = mutableMapOf<String, Map<String, SpeciesProgressRecord>>()
            val pUsers = progressObj.keys()
            while (pUsers.hasNext()) {
                val uid = pUsers.next()
                val arr = progressObj.optJSONArray(uid) ?: JSONArray()
                val map = mutableMapOf<String, SpeciesProgressRecord>()
                for (i in 0 until arr.length()) {
                    val item = arr.getJSONObject(i)
                    val sid = item.optString("speciesId")
                    if (sid.isNotBlank()) {
                        map[sid] = SpeciesProgressRecord(
                            speciesId = sid,
                            rarity = item.optInt("rarity", 1),
                            count = item.optInt("count", 0),
                            discovered = item.optBoolean("discovered", false),
                            firstDiscoveredAt = item.optLong("firstDiscoveredAt", 0L),
                            updatedAt = item.optLong("updatedAt", 0L)
                        )
                    }
                }
                loadedProgress[uid] = map
            }

            val sightingsObj = root.optJSONObject("sightingsByUser") ?: JSONObject()
            val loadedSightings = mutableMapOf<String, List<SightingEntry>>()
            val sUsers = sightingsObj.keys()
            while (sUsers.hasNext()) {
                val uid = sUsers.next()
                val arr = sightingsObj.optJSONArray(uid) ?: JSONArray()
                val list = buildList(arr.length()) {
                    for (i in 0 until arr.length()) {
                        val item = arr.getJSONObject(i)
                        val srcName = item.optString("source", SightingSource.REGISTER.name)
                        val src = SightingSource.entries.firstOrNull { it.name == srcName } ?: SightingSource.REGISTER
                        val hasLat = item.has("latitude") && !item.isNull("latitude")
                        val hasLon = item.has("longitude") && !item.isNull("longitude")
                        add(
                            SightingEntry(
                                id = item.optString("id"),
                                userId = uid,
                                speciesId = item.optString("speciesId"),
                                count = item.optInt("count", 1),
                                observedAtMillis = item.optLong("observedAtMillis", 0L),
                                latitude = if (hasLat) item.optDouble("latitude") else null,
                                longitude = if (hasLon) item.optDouble("longitude") else null,
                                locationLabel = item.optString("locationLabel", "Saalfeld/Thüringen"),
                                note = item.optString("note", ""),
                                source = src,
                                photoId = item.optString("photoId", "").takeIf { it.isNotBlank() },
                                shareLocationWithFriends = item.optBoolean("shareLocationWithFriends", false)
                            )
                        )
                    }
                }
                loadedSightings[uid] = list
            }

            val photosObj = root.optJSONObject("photosByUser") ?: JSONObject()
            val loadedPhotos = mutableMapOf<String, List<SavedBirdPhoto>>()
            val phUsers = photosObj.keys()
            while (phUsers.hasNext()) {
                val uid = phUsers.next()
                val arr = photosObj.optJSONArray(uid) ?: JSONArray()
                val list = buildList(arr.length()) {
                    for (i in 0 until arr.length()) {
                        val item = arr.getJSONObject(i)
                        add(
                            SavedBirdPhoto(
                                id = item.optString("id"),
                                userId = uid,
                                speciesId = item.optString("speciesId", "").takeIf { it.isNotBlank() },
                                filePath = item.optString("filePath"),
                                capturedAtMillis = item.optLong("capturedAtMillis", 0L),
                                caption = item.optString("caption", ""),
                                sightingId = item.optString("sightingId", "").takeIf { it.isNotBlank() }
                            )
                        )
                    }
                }
                loadedPhotos[uid] = list
            }

            val reqArr = root.optJSONArray("friendRequests") ?: JSONArray()
            val loadedRequests = buildList(reqArr.length()) {
                for (i in 0 until reqArr.length()) {
                    val item = reqArr.getJSONObject(i)
                    val stName = item.optString("status", FriendRequestStatus.PENDING.name)
                    val st = FriendRequestStatus.entries.firstOrNull { it.name == stName } ?: FriendRequestStatus.PENDING
                    add(
                        FriendRequestDoc(
                            id = item.optString("id"),
                            fromUserId = item.optString("fromUserId"),
                            fromUsername = item.optString("fromUsername"),
                            toUserId = item.optString("toUserId"),
                            toUsername = item.optString("toUsername"),
                            status = st,
                            createdAtMillis = item.optLong("createdAtMillis", 0L)
                        )
                    )
                }
            }

            val shareObj = root.optJSONObject("shareLocationsByUser") ?: JSONObject()
            val loadedShare = mutableMapOf<String, Boolean>()
            val shKeys = shareObj.keys()
            while (shKeys.hasNext()) {
                val uid = shKeys.next()
                loadedShare[uid] = shareObj.optBoolean(uid, false)
            }

            _accounts.value = loadedAccounts
            _publicProfiles.value = loadedProfiles
            _friendsByOwner.value = loadedFriends
            _progressByUser.value = loadedProgress
            _sightingsByUser.value = loadedSightings
            _photosByUser.value = loadedPhotos
            _friendRequests.value = loadedRequests
            _shareLocationsByUser.value = loadedShare
            _activeUserId.value = active?.takeIf { uid -> loadedAccounts.any { it.userId == uid } }

            // Backfill legacy progress into sightings if needed
            loadedAccounts.forEach { acc ->
                ensureSightingsBackfilledLocked(acc.userId, _progressByUser.value[acc.userId].orEmpty())
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load local account state from SharedPreferences", e)
        }
    }

    private fun saveToPrefsLocked() {
        val accArr = JSONArray().apply {
            _accounts.value.forEach { acc ->
                put(
                    JSONObject().apply {
                        put("userId", acc.userId)
                        put("username", acc.username)
                        put("usernameLower", acc.usernameLower)
                        put("avatarId", acc.avatarId)
                        if (acc.avatarBase64 != null) put("avatarBase64", acc.avatarBase64)
                    }
                )
            }
        }

        val profArr = JSONArray().apply {
            _publicProfiles.value.forEach { p ->
                put(
                    JSONObject().apply {
                        put("userId", p.userId)
                        put("username", p.username)
                        put("usernameLower", p.usernameLower)
                        put("avatarId", p.avatarId)
                        if (p.avatarBase64 != null) put("avatarBase64", p.avatarBase64)
                        put("totalBirds", p.totalBirds)
                        put("totalSpecies", p.totalSpecies)
                        put("totalPoints", p.totalPoints)
                        put("totalXp", p.totalXp)
                        put("rarity1Species", p.rarity1Species)
                        put("rarity2Species", p.rarity2Species)
                        put("rarity3Species", p.rarity3Species)
                        put("rarity4Species", p.rarity4Species)
                        put("rarity5Species", p.rarity5Species)
                        put("rarity1Birds", p.rarity1Birds)
                        put("rarity2Birds", p.rarity2Birds)
                        put("rarity3Birds", p.rarity3Birds)
                        put("rarity4Birds", p.rarity4Birds)
                        put("rarity5Birds", p.rarity5Birds)
                        put("weekKey", p.weekKey)
                        put("weekBirds", p.weekBirds)
                        put("weekPoints", p.weekPoints)
                        put("monthKey", p.monthKey)
                        put("monthBirds", p.monthBirds)
                        put("monthPoints", p.monthPoints)
                        put("yearKey", p.yearKey)
                        put("yearBirds", p.yearBirds)
                        put("yearPoints", p.yearPoints)
                    }
                )
            }
        }

        val friendsObj = JSONObject().apply {
            _friendsByOwner.value.forEach { (ownerUid, list) ->
                val arr = JSONArray().apply {
                    list.forEach { f ->
                        put(
                            JSONObject().apply {
                                put("friendUid", f.friendUid)
                                put("friendUsername", f.friendUsername)
                            }
                        )
                    }
                }
                put(ownerUid, arr)
            }
        }

        val progressObj = JSONObject().apply {
            _progressByUser.value.forEach { (uid, map) ->
                val arr = JSONArray().apply {
                    map.values.forEach { rec ->
                        put(
                            JSONObject().apply {
                                put("speciesId", rec.speciesId)
                                put("rarity", rec.rarity)
                                put("count", rec.count)
                                put("discovered", rec.discovered)
                                put("firstDiscoveredAt", rec.firstDiscoveredAt)
                                put("updatedAt", rec.updatedAt)
                            }
                        )
                    }
                }
                put(uid, arr)
            }
        }

        val sightingsObj = JSONObject().apply {
            _sightingsByUser.value.forEach { (uid, list) ->
                val arr = JSONArray().apply {
                    list.forEach { s ->
                        put(
                            JSONObject().apply {
                                put("id", s.id)
                                put("speciesId", s.speciesId)
                                put("count", s.count)
                                put("observedAtMillis", s.observedAtMillis)
                                if (s.latitude != null) put("latitude", s.latitude)
                                if (s.longitude != null) put("longitude", s.longitude)
                                put("locationLabel", s.locationLabel)
                                put("note", s.note)
                                put("source", s.source.name)
                                if (s.photoId != null) put("photoId", s.photoId)
                                put("shareLocationWithFriends", s.shareLocationWithFriends)
                            }
                        )
                    }
                }
                put(uid, arr)
            }
        }

        val photosObj = JSONObject().apply {
            _photosByUser.value.forEach { (uid, list) ->
                val arr = JSONArray().apply {
                    list.forEach { ph ->
                        put(
                            JSONObject().apply {
                                put("id", ph.id)
                                if (ph.speciesId != null) put("speciesId", ph.speciesId)
                                put("filePath", ph.filePath)
                                put("capturedAtMillis", ph.capturedAtMillis)
                                put("caption", ph.caption)
                                if (ph.sightingId != null) put("sightingId", ph.sightingId)
                            }
                        )
                    }
                }
                put(uid, arr)
            }
        }

        val reqArr = JSONArray().apply {
            _friendRequests.value.forEach { req ->
                put(
                    JSONObject().apply {
                        put("id", req.id)
                        put("fromUserId", req.fromUserId)
                        put("fromUsername", req.fromUsername)
                        put("toUserId", req.toUserId)
                        put("toUsername", req.toUsername)
                        put("status", req.status.name)
                        put("createdAtMillis", req.createdAtMillis)
                    }
                )
            }
        }

        val shareObj = JSONObject().apply {
            _shareLocationsByUser.value.forEach { (uid, enabled) ->
                put(uid, enabled)
            }
        }

        val root = JSONObject().apply {
            put("activeUserId", _activeUserId.value ?: "")
            put("accounts", accArr)
            put("publicProfiles", profArr)
            put("friendsByOwner", friendsObj)
            put("progressByUser", progressObj)
            put("sightingsByUser", sightingsObj)
            put("photosByUser", photosObj)
            put("friendRequests", reqArr)
            put("shareLocationsByUser", shareObj)
        }

        val committed = prefs.edit().putString(KEY_STATE_JSON, root.toString()).commit()
        if (!committed) {
            Log.e(TAG, "SharedPreferences commit() returned false while saving local state")
        }
    }

    companion object {
        private const val TAG = "LocalAccountStore"
        private const val PREFS_NAME = "saalfeld_local_accounts"
        private const val KEY_STATE_JSON = "state_v1"

        @Volatile
        private var INSTANCE: LocalAccountStore? = null

        fun getInstance(context: Context): LocalAccountStore {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: LocalAccountStore(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
