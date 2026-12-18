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
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private val DIACRITIC_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")

fun normalizeGermanSearch(input: String): String {
    val lower = input.trim().lowercase(Locale.GERMANY)
        .replace("ä", "ae")
        .replace("ö", "oe")
        .replace("ü", "ue")
        .replace("ß", "ss")
    return Normalizer.normalize(lower, Normalizer.Form.NFD)
        .replace(DIACRITIC_REGEX, "")
}

private fun stripDiacriticsOnly(input: String): String {
    val lower = input.trim().lowercase(Locale.GERMANY).replace("ß", "ss")
    return Normalizer.normalize(lower, Normalizer.Form.NFD)
        .replace(DIACRITIC_REGEX, "")
}

private val NON_ALNUM_REGEX = Regex("[^a-z0-9]+")

private fun compactSearchKey(input: String): String {
    return stripDiacriticsOnly(input).replace(NON_ALNUM_REGEX, "")
}

private fun compactFoldedKey(input: String): String {
    return normalizeGermanSearch(input).replace(NON_ALNUM_REGEX, "")
}

fun birdSearchScore(species: BirdSpecies, rawQuery: String): Int {
    val trimmed = rawQuery.trim()
    if (trimmed.isEmpty()) return 1

    val qRaw = trimmed.lowercase(Locale.GERMANY)
    val qFold = normalizeGermanSearch(trimmed)
    val qPlain = stripDiacriticsOnly(trimmed)
    val qCompactPlain = compactSearchKey(trimmed)
    val qCompactFold = compactFoldedKey(trimmed)

    val nameRaw = species.germanName.lowercase(Locale.GERMANY)
    val nameFold = normalizeGermanSearch(species.germanName)
    val namePlain = stripDiacriticsOnly(species.germanName)
    val nameCompactPlain = compactSearchKey(species.germanName)
    val nameCompactFold = compactFoldedKey(species.germanName)

    val sciRaw = species.scientificName.lowercase(Locale.GERMANY)
    val sciCompact = compactSearchKey(species.scientificName)

    val famPlain = stripDiacriticsOnly(species.family)
    val famFold = normalizeGermanSearch(species.family)
    val habPlain = stripDiacriticsOnly(species.habitat)
    val habFold = normalizeGermanSearch(species.habitat)

    // Exact German name matches always win
    if (nameRaw == qRaw || nameFold == qFold || namePlain == qPlain) return 1000
    // Exact compound match ignoring spaces/hyphens (e.g. "turm falke" == "Turmfalke")
    if (qCompactPlain.isNotEmpty() && (nameCompactPlain == qCompactPlain || nameCompactFold == qCompactFold)) return 950
    // Prefix matches on German name
    if (nameRaw.startsWith(qRaw) || nameFold.startsWith(qFold) || namePlain.startsWith(qPlain)) return 850
    if (qCompactPlain.isNotEmpty() && (nameCompactPlain.startsWith(qCompactPlain) || nameCompactFold.startsWith(qCompactFold))) return 800
    // Substring matches on German name
    if (nameRaw.contains(qRaw) || nameFold.contains(qFold) || namePlain.contains(qPlain)) return 650
    if (qCompactPlain.isNotEmpty() && (nameCompactPlain.contains(qCompactPlain) || nameCompactFold.contains(qCompactFold))) return 600
    // Scientific name matches
    if (sciRaw == qRaw || (qCompactPlain.isNotEmpty() && sciCompact == qCompactPlain)) return 520
    if (sciRaw.startsWith(qRaw) || (qCompactPlain.isNotEmpty() && sciCompact.startsWith(qCompactPlain))) return 470
    if (sciRaw.contains(qRaw) || (qCompactPlain.isNotEmpty() && sciCompact.contains(qCompactPlain))) return 420

    val tokens = trimmed.split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (tokens.isEmpty()) return 1

    fun fieldMatchesToken(raw: String, fold: String, plain: String, token: String): Boolean {
        val rawTok = token.lowercase(Locale.GERMANY)
        val foldTok = normalizeGermanSearch(token)
        val plainTok = stripDiacriticsOnly(token)
        return raw.contains(rawTok) || fold.contains(foldTok) || plain.contains(plainTok)
    }

    if (tokens.all { fieldMatchesToken(nameRaw, nameFold, namePlain, it) }) return 360

    val famRaw = species.family.lowercase(Locale.GERMANY)
    val habRaw = species.habitat.lowercase(Locale.GERMANY)

    if (tokens.all { fieldMatchesToken(famRaw, famFold, famPlain, it) }) return 220
    if (tokens.all { fieldMatchesToken(habRaw, habFold, habPlain, it) }) return 120

    val haystackRaw = "$nameRaw $sciRaw $famRaw $habRaw"
    val haystackFold = "$nameFold ${normalizeGermanSearch(sciRaw)} $famFold $habFold"
    val haystackPlain = "$namePlain ${stripDiacriticsOnly(sciRaw)} $famPlain $habPlain"
    if (tokens.all { fieldMatchesToken(haystackRaw, haystackFold, haystackPlain, it) }) return 80

    return 0
}

fun matchesBirdQuery(species: BirdSpecies, rawQuery: String): Boolean {
    return birdSearchScore(species, rawQuery) > 0
}

fun rankBirdsByQuery(birds: List<BirdSpecies>, rawQuery: String): List<BirdSpecies> {
    if (rawQuery.isBlank()) return birds
    return birds.mapNotNull { sp ->
        val score = birdSearchScore(sp, rawQuery)
        if (score > 0) sp to score else null
    }.sortedWith(
        compareByDescending<Pair<BirdSpecies, Int>> { it.second }
            .thenBy { it.first.rarity }
            .thenBy { it.first.germanName }
    ).map { it.first }
}

fun rankBirdProgressByQuery(birds: List<BirdWithProgress>, rawQuery: String): List<BirdWithProgress> {
    if (rawQuery.isBlank()) return birds
    return birds.mapNotNull { item ->
        val score = birdSearchScore(item.species, rawQuery)
        if (score > 0) item to score else null
    }.sortedWith(
        compareByDescending<Pair<BirdWithProgress, Int>> { it.second }
            .thenBy { it.first.species.rarity }
            .thenBy { it.first.species.germanName }
    ).map { it.first }
}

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
        started = SharingStarted.Eagerly,
        initialValue = PersonalStats()
    )

    val userSightings: StateFlow<List<SightingEntry>> = repository.observeUserSightings(currentUserId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = emptyList()
        )

    val userPhotos: StateFlow<List<SavedBirdPhoto>> = repository.observeUserPhotos(currentUserId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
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

    val unmappedUserSightings: StateFlow<List<SightingEntry>> = userSightings
        .map { list -> list.filter { it.latitude == null || it.longitude == null } }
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
        val filtered = birds.filter { item ->
            val matchesRarity = rarity == null || item.species.rarity == rarity
            val matchesFamily = family == null || item.species.family == family
            val matchesDiscovery = when (filter) {
                DiscoveryFilter.ALL -> true
                DiscoveryFilter.DISCOVERED -> item.discovered
                DiscoveryFilter.UNDISCOVERED -> !item.discovered
            }
            matchesRarity && matchesFamily && matchesDiscovery
        }
        if (query.isBlank()) {
            filtered
        } else {
            rankBirdProgressByQuery(filtered, query)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = initialBirdsSnapshot
    )

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _registerFilterResetKey = MutableStateFlow(0)
    val registerFilterResetKey: StateFlow<Int> = _registerFilterResetKey.asStateFlow()

    private val _feedbackEvents = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val feedbackEvents: SharedFlow<String> = _feedbackEvents.asSharedFlow()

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

    fun openDiscoveredBirds() {
        _searchQuery.value = ""
        _selectedRarity.value = null
        _selectedFamily.value = null
        _discoveryFilter.value = DiscoveryFilter.DISCOVERED
        _registerFilterResetKey.value += 1
    }

    fun openRarityTier(rarity: Int) {
        _searchQuery.value = ""
        _selectedFamily.value = null
        _discoveryFilter.value = DiscoveryFilter.ALL
        _selectedRarity.value = rarity
        _registerFilterResetKey.value += 1
    }

    fun resetRegisterFilters() {
        _searchQuery.value = ""
        _selectedRarity.value = null
        _selectedFamily.value = null
        _discoveryFilter.value = DiscoveryFilter.ALL
        _registerFilterResetKey.value += 1
    }

    private fun emitFeedback(message: String) {
        _feedbackEvents.tryEmit(message)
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
                emitFeedback("Profil gespeichert!")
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
                emitFeedback(
                    "${outcome.addedCount}× ${species.germanName} (+${outcome.xpEarned} XP)$discoveryNote"
                )
                onComplete(outcome)
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Beobachtung konnte nicht gespeichert werden."
                emitFeedback(msg)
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
            emitFeedback("Beobachtung aktualisiert.")
            onSuccess()
        }.onFailure { err ->
            emitFeedback(err.localizedMessage ?: "Beobachtung konnte nicht aktualisiert werden.")
        }
    }

    fun deleteSighting(sightingId: String, onSuccess: () -> Unit = {}) {
        val result = repository.deleteSighting(currentUserId, sightingId)
        result.onSuccess {
            emitFeedback("Beobachtung gelöscht.")
            onSuccess()
        }.onFailure { err ->
            emitFeedback(err.localizedMessage ?: "Beobachtung konnte nicht gelöscht werden.")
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
                    emitFeedback("Foto gespeichert ($label).")
                }
                onSaved(photo)
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Foto konnte nicht gespeichert werden."
                emitFeedback(msg)
                onError(msg)
            }
        }
    }

    fun assignPhotoToSpecies(photoId: String, species: BirdSpecies?, caption: String? = null) {
        repository.assignPhotoToSpecies(currentUserId, photoId, species?.id, caption)
        val label = species?.germanName ?: "Ohne Zuordnung"
        emitFeedback("Foto zugeordnet: $label")
    }

    fun deletePhoto(photoId: String) {
        val result = repository.deletePhoto(currentUserId, photoId)
        result.onSuccess {
            emitFeedback("Foto aus Album entfernt.")
        }.onFailure { err ->
            emitFeedback(err.localizedMessage ?: "Foto konnte nicht gelöscht werden.")
        }
    }

    fun setShareLocationEnabled(enabled: Boolean) {
        repository.setShareLocationEnabled(currentUserId, enabled)
        emitFeedback(
            if (enabled) {
                "Fundorte werden für verbundene Freunde freigegeben."
            } else {
                "Deine Fundorte bleiben jetzt vollständig privat."
            }
        )
    }

    fun syncNow() {
        viewModelScope.launch {
            repository.refreshLocalProfileStats(currentUserId)
            emitFeedback("Alle lokalen Daten sind aktuell.")
        }
    }

    fun sendFriendRequest(target: PublicBirdProfile) {
        val result = repository.sendFriendRequest(currentUserId, target)
        result.onSuccess {
            emitFeedback("Freundschaftsanfrage an ${target.username} gesendet.")
        }.onFailure { err ->
            emitFeedback(err.localizedMessage ?: "Anfrage konnte nicht gesendet werden.")
        }
    }

    fun acceptFriendRequest(requestId: String, fromUsername: String) {
        val result = repository.acceptFriendRequest(requestId)
        result.onSuccess {
            emitFeedback("$fromUsername ist jetzt mit dir befreundet.")
        }.onFailure { err ->
            emitFeedback(err.localizedMessage ?: "Anfrage konnte nicht angenommen werden.")
        }
    }

    fun declineFriendRequest(requestId: String) {
        val result = repository.declineFriendRequest(requestId)
        result.onSuccess {
            emitFeedback("Anfrage abgelehnt.")
        }
    }

    fun addFriend(target: PublicBirdProfile) {
        sendFriendRequest(target)
    }

    fun removeFriend(friendUid: String, username: String) {
        val result = repository.removeFriend(currentUserId, friendUid)
        result.onSuccess {
            emitFeedback("$username aus Freunden entfernt.")
        }.onFailure { err ->
            emitFeedback(err.localizedMessage ?: "Konnte Freund nicht entfernen.")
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
