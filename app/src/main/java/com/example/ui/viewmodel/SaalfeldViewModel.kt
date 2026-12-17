package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.BadgeProgress
import com.example.data.model.BirdSpecies
import com.example.data.model.BirdWithProgress
import com.example.data.model.ChallengeProgress
import com.example.data.model.FriendActivityEntry
import com.example.data.model.FriendLinkDoc
import com.example.data.model.FriendRequestDoc
import com.example.data.model.LevelProgress
import com.example.data.model.LevelSystem
import com.example.data.model.PeriodKeys
import com.example.data.model.PersonalStats
import com.example.data.model.PublicBirdProfile
import com.example.data.model.SavedBirdPhoto
import com.example.data.model.SightingEntry
import com.example.data.model.SightingSource
import com.example.data.model.TimeWindows
import com.example.data.model.UserAccount
import com.example.data.remote.BirdRepository
import com.example.data.remote.SightingResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class DiscoveryFilter(val label: String) {
    ALL("Alle"),
    DISCOVERED("Entdeckt"),
    UNDISCOVERED("Unentdeckt")
}

enum class LeaderboardScope(val label: String) {
    ALL_USERS("Gesamtliste"),
    FRIENDS_ONLY("Nur Freunde")
}

data class StatsSummary(
    val todayBirds: Int = 0,
    val todaySpecies: Int = 0,
    val weekBirds: Int = 0,
    val weekSpecies: Int = 0,
    val monthBirds: Int = 0,
    val monthSpecies: Int = 0,
    val totalCatalogSpecies: Int = 340,
    val completionPercent: Float = 0f,
    val topSpecies: List<BirdWithProgress> = emptyList(),
    val rarestDiscovered: List<BirdWithProgress> = emptyList(),
    val dailyLast7Days: List<Pair<String, Int>> = emptyList()
)

class SaalfeldViewModel(
    private val repository: BirdRepository,
    private val currentUserId: String,
    appContext: Context
) : ViewModel() {

    private val appCtx = appContext.applicationContext

    val accountState: StateFlow<UiState<UserAccount?>> = repository.observeAccount(currentUserId)
        .map<UserAccount?, UiState<UserAccount?>> { UiState.Success(it) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = UiState.Loading
        )

    val myPublicProfile: StateFlow<PublicBirdProfile?> = repository.observeMyPublicProfile(currentUserId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = null
        )

    private val initialBirdsSnapshot: List<BirdWithProgress> = repository.getBirdsSnapshot(currentUserId)

    val allBirds: StateFlow<List<BirdWithProgress>> = repository.observeBirdsWithProgress(currentUserId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = initialBirdsSnapshot
        )

    val personalStats: StateFlow<PersonalStats> = repository.observePersonalStats(
        userId = currentUserId,
        publicProfileFlow = myPublicProfile
    ).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = PersonalStats()
    )

    val userSightings: StateFlow<List<SightingEntry>> = repository.observeUserSightings(currentUserId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val userPhotos: StateFlow<List<SavedBirdPhoto>> = repository.observeUserPhotos(currentUserId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val friendRequests: StateFlow<List<FriendRequestDoc>> = repository.observeFriendRequests(currentUserId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val friendActivities: StateFlow<List<FriendActivityEntry>> = repository.observeFriendActivities(currentUserId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val sharedMapSightings: StateFlow<List<SightingEntry>> = repository.observeSharedMapSightings(currentUserId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val shareLocationEnabled: StateFlow<Boolean> = repository.observeShareLocationEnabled(currentUserId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = false
        )

    val publicProfilesState: StateFlow<UiState<List<PublicBirdProfile>>> = repository.observePublicProfiles()
        .map<List<PublicBirdProfile>, UiState<List<PublicBirdProfile>>> { profiles ->
            UiState.Success(
                profiles.sortedWith(
                    compareByDescending<PublicBirdProfile> { it.totalPoints }
                        .thenByDescending { it.totalBirds }
                        .thenBy { it.usernameLower }
                )
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val friendsState: StateFlow<UiState<List<FriendLinkDoc>>> = repository.observeFriends(currentUserId)
        .map<List<FriendLinkDoc>, UiState<List<FriendLinkDoc>>> { UiState.Success(it) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val levelProgress: StateFlow<LevelProgress> = combine(
        userSightings,
        allBirds,
        userPhotos
    ) { sightings, birds, photos ->
        val rarityById = birds.associate { it.species.id to it.species.rarity }
        if (sightings.isEmpty()) {
            val fallbackXp = birds.filter { it.discovered }.sumOf {
                LevelSystem.xpForSighting(it.species.rarity, it.count.coerceAtLeast(1), true, false)
            } + photos.size * 25L
            return@combine LevelSystem.computeProgress(fallbackXp)
        }
        val seenSpecies = mutableSetOf<String>()
        var xp = 0L
        sightings.sortedBy { it.observedAtMillis }.forEach { entry ->
            val first = seenSpecies.add(entry.speciesId)
            val rarity = rarityById[entry.speciesId] ?: 1
            xp += LevelSystem.xpForSighting(
                rarity = rarity,
                count = entry.count,
                isFirstDiscovery = first,
                hasPhoto = entry.photoId != null
            )
        }
        xp += photos.count { it.sightingId == null } * 25L
        LevelSystem.computeProgress(xp)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = LevelSystem.computeProgress(0L)
    )

    val badges: StateFlow<List<BadgeProgress>> = combine(
        allBirds,
        userPhotos,
        userSightings,
        friendsState
    ) { birds, photos, sightings, friendsUi ->
        val discoveredCount = birds.count { it.discovered }
        val totalBirds = birds.sumOf { it.count }
        val rareSpecies = birds.count { it.discovered && it.species.rarity >= 4 }
        val mappedCount = sightings.count { it.latitude != null && it.longitude != null }
        val friendCount = (friendsUi as? UiState.Success)?.data?.size ?: 0
        LevelSystem.computeBadges(
            discoveredSpeciesCount = discoveredCount,
            totalBirdsCount = totalBirds,
            rareSpeciesCount = rareSpecies,
            photoCount = photos.size,
            mappedSightingCount = mappedCount,
            friendsCount = friendCount
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = emptyList()
    )

    val challenges: StateFlow<List<ChallengeProgress>> = combine(
        userSightings,
        friendActivities,
        allBirds,
        userPhotos
    ) { sightings, activities, birds, photos ->
        val todayBirds = sightings.filter { TimeWindows.isToday(it.observedAtMillis) }.sumOf { it.count }
        val weekBirds = sightings.filter { TimeWindows.isThisWeek(it.observedAtMillis) }.sumOf { it.count }
        val friendsWeekBirds = activities.filter { TimeWindows.isThisWeek(it.observedAtMillis) }.sumOf { it.count }
        val rareDisc = birds.count { it.discovered && it.species.rarity >= 3 }
        LevelSystem.computeChallenges(
            todayBirds = todayBirds,
            weekBirds = weekBirds,
            weekWithFriendsBirds = weekBirds + friendsWeekBirds,
            rareDiscoveries = rareDisc,
            photosSaved = photos.size
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = emptyList()
    )

    val statsSummary: StateFlow<StatsSummary> = combine(
        userSightings,
        allBirds
    ) { sightings, birds ->
        val now = System.currentTimeMillis()
        val todayEntries = sightings.filter { TimeWindows.isToday(it.observedAtMillis, now) }
        val weekEntries = sightings.filter { TimeWindows.isThisWeek(it.observedAtMillis, now) }
        val monthEntries = sightings.filter { TimeWindows.isThisMonth(it.observedAtMillis, now) }

        val discovered = birds.filter { it.discovered }
        val totalCatalog = birds.size.coerceAtLeast(340)
        val completionPct = (discovered.size.toFloat() / totalCatalog.toFloat()) * 100f

        val topSpecies = discovered.sortedWith(
            compareByDescending<BirdWithProgress> { it.count }
                .thenByDescending { it.species.rarity }
        ).take(5)

        val rarest = discovered.sortedWith(
            compareByDescending<BirdWithProgress> { it.species.rarity }
                .thenByDescending { it.count }
        ).take(5)

        val dayFormat = SimpleDateFormat("EE", Locale.GERMANY)
        val dailyBars = (6 downTo 0).map { offset ->
            val dayStart = Calendar.getInstance(Locale.GERMANY).apply {
                timeInMillis = now
                add(Calendar.DAY_OF_YEAR, -offset)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val dayEnd = dayStart.timeInMillis + 86_400_000L
            val label = dayFormat.format(dayStart.time).take(2)
            val total = sightings.filter {
                it.observedAtMillis >= dayStart.timeInMillis && it.observedAtMillis < dayEnd
            }.sumOf { it.count }
            label to total
        }

        StatsSummary(
            todayBirds = todayEntries.sumOf { it.count },
            todaySpecies = todayEntries.map { it.speciesId }.distinct().size,
            weekBirds = weekEntries.sumOf { it.count },
            weekSpecies = weekEntries.map { it.speciesId }.distinct().size,
            monthBirds = monthEntries.sumOf { it.count },
            monthSpecies = monthEntries.map { it.speciesId }.distinct().size,
            totalCatalogSpecies = totalCatalog,
            completionPercent = completionPct,
            topSpecies = topSpecies,
            rarestDiscovered = rarest,
            dailyLast7Days = dailyBars
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = StatsSummary()
    )

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedRarity = MutableStateFlow<Int?>(null)
    val selectedRarity: StateFlow<Int?> = _selectedRarity.asStateFlow()

    private val _selectedFamily = MutableStateFlow<String?>(null)
    val selectedFamily: StateFlow<String?> = _selectedFamily.asStateFlow()

    val availableFamilies: StateFlow<List<String>> = allBirds
        .map { list -> list.map { it.species.family }.distinct().sorted() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = initialBirdsSnapshot.map { it.species.family }.distinct().sorted()
        )

    private val _discoveryFilter = MutableStateFlow(DiscoveryFilter.ALL)
    val discoveryFilter: StateFlow<DiscoveryFilter> = _discoveryFilter.asStateFlow()

    val filteredBirds: StateFlow<List<BirdWithProgress>> = combine(
        allBirds,
        _searchQuery,
        _selectedRarity,
        _selectedFamily,
        _discoveryFilter
    ) { birds, query, rarity, family, filter ->
        val q = query.trim().lowercase()
        birds.filter { item ->
            val matchesQuery = q.isEmpty() ||
                item.species.germanName.lowercase().contains(q) ||
                item.species.scientificName.lowercase().contains(q) ||
                item.species.family.lowercase().contains(q) ||
                item.species.habitat.lowercase().contains(q)
            val matchesRarity = rarity == null || item.species.rarity == rarity
            val matchesFamily = family == null || item.species.family == family
            val matchesDiscovery = when (filter) {
                DiscoveryFilter.ALL -> true
                DiscoveryFilter.DISCOVERED -> item.discovered
                DiscoveryFilter.UNDISCOVERED -> !item.discovered
            }
            matchesQuery && matchesRarity && matchesFamily && matchesDiscovery
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = initialBirdsSnapshot
    )

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _profileError = MutableStateFlow<String?>(null)
    val profileError: StateFlow<String?> = _profileError.asStateFlow()

    init {
        viewModelScope.launch {
            repository.migrateLegacyRoomProgressIfAny(currentUserId)
            repository.refreshLocalProfileStats(currentUserId)
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun toggleRarityFilter(rarity: Int?) {
        _selectedRarity.value = if (_selectedRarity.value == rarity) null else rarity
    }

    fun setFamilyFilter(family: String?) {
        _selectedFamily.value = family
    }

    fun setDiscoveryFilter(filter: DiscoveryFilter) {
        _discoveryFilter.value = filter
    }

    fun resetRegisterFilters() {
        _searchQuery.value = ""
        _selectedRarity.value = null
        _selectedFamily.value = null
        _discoveryFilter.value = DiscoveryFilter.ALL
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun clearProfileError() {
        _profileError.value = null
    }

    fun requestSpeciesImage(species: BirdSpecies) {
        if (!species.imageUrl.isNullOrBlank()) return
        viewModelScope.launch {
            repository.imageResolver.resolveImageUrl(
                speciesId = species.id,
                scientificName = species.scientificName,
                existingUrl = species.imageUrl
            )
        }
    }

    fun saveProfile(
        username: String,
        avatarId: String,
        avatarBase64: String?,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            _profileError.value = null
            val result = repository.saveOrUpdateProfile(
                userId = currentUserId,
                usernameInput = username,
                avatarId = avatarId,
                avatarBase64 = avatarBase64
            )
            _isBusy.value = false
            result.onSuccess {
                _feedbackMessage.value = "Profil gespeichert!"
                onSuccess()
            }.onFailure { err ->
                _profileError.value = err.localizedMessage ?: "Profil konnte nicht gespeichert werden."
            }
        }
    }

    fun recordSighting(
        species: BirdSpecies,
        count: Int,
        source: SightingSource,
        observedAtMillis: Long = System.currentTimeMillis(),
        latitude: Double? = null,
        longitude: Double? = null,
        locationLabel: String? = null,
        note: String = "",
        photoId: String? = null,
        onError: (String) -> Unit = {},
        onComplete: (SightingResult) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.recordSighting(
                userId = currentUserId,
                species = species,
                count = count,
                source = source,
                observedAtMillis = observedAtMillis,
                latitude = latitude,
                longitude = longitude,
                locationLabel = locationLabel,
                note = note,
                photoId = photoId
            )
            _isBusy.value = false
            result.onSuccess { outcome ->
                val discoveryNote = if (outcome.isFirstDiscovery) " · Neue Art entdeckt!" else ""
                _feedbackMessage.value =
                    "${outcome.addedCount}× ${species.germanName} (+${outcome.xpEarned} XP)$discoveryNote"
                onComplete(outcome)
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Beobachtung konnte nicht gespeichert werden."
                _feedbackMessage.value = msg
                onError(msg)
            }
        }
    }

    fun updateSighting(
        sightingId: String,
        newCount: Int,
        newObservedAtMillis: Long,
        newLatitude: Double?,
        newLongitude: Double?,
        newLocationLabel: String,
        newNote: String,
        onSuccess: () -> Unit = {}
    ) {
        val result = repository.updateSighting(
            userId = currentUserId,
            sightingId = sightingId,
            newCount = newCount,
            newObservedAtMillis = newObservedAtMillis,
            newLatitude = newLatitude,
            newLongitude = newLongitude,
            newLocationLabel = newLocationLabel,
            newNote = newNote
        )
        result.onSuccess {
            _feedbackMessage.value = "Beobachtung aktualisiert."
            onSuccess()
        }.onFailure { err ->
            _feedbackMessage.value = err.localizedMessage ?: "Beobachtung konnte nicht aktualisiert werden."
        }
    }

    fun deleteSighting(sightingId: String, onSuccess: () -> Unit = {}) {
        val result = repository.deleteSighting(currentUserId, sightingId)
        result.onSuccess {
            _feedbackMessage.value = "Beobachtung gelöscht."
            onSuccess()
        }.onFailure { err ->
            _feedbackMessage.value = err.localizedMessage ?: "Beobachtung konnte nicht gelöscht werden."
        }
    }

    fun saveBirdPhoto(
        bitmap: Bitmap,
        species: BirdSpecies?,
        caption: String = "",
        sightingId: String? = null,
        showFeedback: Boolean = true,
        onError: (String) -> Unit = {},
        onSaved: (SavedBirdPhoto) -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = repository.saveCompressedPhoto(
                userId = currentUserId,
                bitmap = bitmap,
                species = species,
                caption = caption,
                sightingId = sightingId
            )
            result.onSuccess { photo ->
                if (showFeedback) {
                    val label = species?.germanName ?: "Ohne Artzuordnung"
                    _feedbackMessage.value = "Foto gespeichert ($label)."
                }
                onSaved(photo)
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Foto konnte nicht gespeichert werden."
                _feedbackMessage.value = msg
                onError(msg)
            }
        }
    }

    fun assignPhotoToSpecies(photoId: String, species: BirdSpecies?, caption: String? = null) {
        repository.assignPhotoToSpecies(currentUserId, photoId, species?.id, caption)
        val label = species?.germanName ?: "Ohne Zuordnung"
        _feedbackMessage.value = "Foto zugeordnet: $label"
    }

    fun deletePhoto(photoId: String) {
        val result = repository.deletePhoto(currentUserId, photoId)
        result.onSuccess {
            _feedbackMessage.value = "Foto aus Album entfernt."
        }.onFailure { err ->
            _feedbackMessage.value = err.localizedMessage ?: "Foto konnte nicht gelöscht werden."
        }
    }

    fun setShareLocationEnabled(enabled: Boolean) {
        repository.setShareLocationEnabled(currentUserId, enabled)
        _feedbackMessage.value = if (enabled) {
            "Fundorte werden für verbundene Freunde freigegeben."
        } else {
            "Deine Fundorte bleiben jetzt vollständig privat."
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            repository.refreshLocalProfileStats(currentUserId)
            _feedbackMessage.value = "Alle lokalen Daten sind aktuell."
        }
    }

    fun sendFriendRequest(target: PublicBirdProfile) {
        val result = repository.sendFriendRequest(currentUserId, target)
        result.onSuccess {
            _feedbackMessage.value = "Freundschaftsanfrage an ${target.username} gesendet."
        }.onFailure { err ->
            _feedbackMessage.value = err.localizedMessage ?: "Anfrage konnte nicht gesendet werden."
        }
    }

    fun acceptFriendRequest(requestId: String, fromUsername: String) {
        val result = repository.acceptFriendRequest(requestId)
        result.onSuccess {
            _feedbackMessage.value = "$fromUsername ist jetzt mit dir befreundet."
        }.onFailure { err ->
            _feedbackMessage.value = err.localizedMessage ?: "Anfrage konnte nicht angenommen werden."
        }
    }

    fun declineFriendRequest(requestId: String) {
        val result = repository.declineFriendRequest(requestId)
        result.onSuccess {
            _feedbackMessage.value = "Anfrage abgelehnt."
        }
    }

    fun addFriend(target: PublicBirdProfile) {
        sendFriendRequest(target)
    }

    fun removeFriend(friendUid: String, username: String) {
        val result = repository.removeFriend(currentUserId, friendUid)
        result.onSuccess {
            _feedbackMessage.value = "$username aus Freunden entfernt."
        }.onFailure { err ->
            _feedbackMessage.value = err.localizedMessage ?: "Konnte Freund nicht entfernen."
        }
    }

    fun computeWeeklyChampion(profiles: List<PublicBirdProfile>): PublicBirdProfile? {
        val wk = PeriodKeys.currentWeekKey()
        return profiles.filter { it.activeWeekBirds(wk) > 0 }
            .maxWithOrNull(
                compareBy<PublicBirdProfile> { it.activeWeekBirds(wk) }
                    .thenBy { it.activeWeekPoints(wk) }
            )
    }

    fun computeMonthlyChampion(profiles: List<PublicBirdProfile>): PublicBirdProfile? {
        val mk = PeriodKeys.currentMonthKey()
        return profiles.filter { it.activeMonthBirds(mk) > 0 }
            .maxWithOrNull(
                compareBy<PublicBirdProfile> { it.activeMonthBirds(mk) }
                    .thenBy { it.activeMonthPoints(mk) }
            )
    }

    fun computeYearlyChampion(profiles: List<PublicBirdProfile>): PublicBirdProfile? {
        val yk = PeriodKeys.currentYearKey()
        return profiles.filter { it.activeYearBirds(yk) > 0 }
            .maxWithOrNull(
                compareBy<PublicBirdProfile> { it.activeYearBirds(yk) }
                    .thenBy { it.activeYearPoints(yk) }
            )
    }
}
