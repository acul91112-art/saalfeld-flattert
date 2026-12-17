package com.example.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.BirdSpecies
import com.example.data.model.BirdWithProgress
import com.example.data.model.FriendLinkDoc
import com.example.data.model.PeriodKeys
import com.example.data.model.PersonalStats
import com.example.data.model.PublicBirdProfile
import com.example.data.model.SightingSource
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

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedRarity = MutableStateFlow<Int?>(null)
    val selectedRarity: StateFlow<Int?> = _selectedRarity.asStateFlow()

    private val _discoveryFilter = MutableStateFlow(DiscoveryFilter.ALL)
    val discoveryFilter: StateFlow<DiscoveryFilter> = _discoveryFilter.asStateFlow()

    val filteredBirds: StateFlow<List<BirdWithProgress>> = combine(
        allBirds,
        _searchQuery,
        _selectedRarity,
        _discoveryFilter
    ) { birds, query, rarity, filter ->
        val q = query.trim().lowercase()
        birds.filter { item ->
            val matchesQuery = q.isEmpty() ||
                item.species.germanName.lowercase().contains(q) ||
                item.species.scientificName.lowercase().contains(q) ||
                item.species.family.lowercase().contains(q)
            val matchesRarity = rarity == null || item.species.rarity == rarity
            val matchesDiscovery = when (filter) {
                DiscoveryFilter.ALL -> true
                DiscoveryFilter.DISCOVERED -> item.discovered
                DiscoveryFilter.UNDISCOVERED -> !item.discovered
            }
            matchesQuery && matchesRarity && matchesDiscovery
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

    fun setDiscoveryFilter(filter: DiscoveryFilter) {
        _discoveryFilter.value = filter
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
        onComplete: (SightingResult) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.recordSighting(
                userId = currentUserId,
                species = species,
                count = count,
                source = source
            )
            _isBusy.value = false
            result.onSuccess { outcome ->
                val discoveryNote = if (outcome.isFirstDiscovery) " · Neue Art entdeckt!" else ""
                _feedbackMessage.value =
                    "${outcome.addedCount}× ${species.germanName} (+${outcome.pointsEarned} Pkt)$discoveryNote"
                onComplete(outcome)
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Beobachtung konnte nicht gespeichert werden."
            }
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            repository.refreshLocalProfileStats(currentUserId)
            _feedbackMessage.value = "Alle lokalen Daten sind aktuell."
        }
    }

    fun addFriend(target: PublicBirdProfile) {
        val result = repository.addFriend(currentUserId, target)
        result.onSuccess {
            _feedbackMessage.value = "${target.username} als Freund hinzugefügt."
        }.onFailure { err ->
            _feedbackMessage.value = err.localizedMessage ?: "Freund konnte nicht hinzugefügt werden."
        }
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
