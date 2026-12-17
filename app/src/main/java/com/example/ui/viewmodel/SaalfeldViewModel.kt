package com.example.ui.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.SaalfeldDatabase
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
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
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
    val currentUserEmail: String,
    appContext: Context
) : ViewModel() {

    private val appCtx = appContext.applicationContext

    private val accountReloadTrigger = MutableStateFlow(0)
    val accountLoadingStep: StateFlow<String> = repository.accountLoadingStep

    private val _accountState = MutableStateFlow<UiState<UserAccount?>>(UiState.Loading)
    val accountState: StateFlow<UiState<UserAccount?>> = _accountState.asStateFlow()

    private var accountLoadJob: Job? = null
    private var accountWatchdogJob: Job? = null
    private var accountSnapshotJob: Job? = null

    @OptIn(ExperimentalCoroutinesApi::class)
    private val myPublicProfileFlow = accountReloadTrigger.flatMapLatest {
        repository.observeMyPublicProfile(currentUserId)
            .catch { error ->
                val firestoreError = unwrapFirestoreError(error)
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing own public profile", firestoreError ?: error)
                emit(null)
            }
    }

    val myPublicProfile: StateFlow<PublicBirdProfile?> = myPublicProfileFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = null
        )

    val allBirds: StateFlow<List<BirdWithProgress>> = repository.observeBirdsWithProgress(currentUserId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val personalStats: StateFlow<PersonalStats> = repository.observePersonalStats(
        userId = currentUserId,
        publicProfileFlow = myPublicProfile
    ).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = PersonalStats()
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val publicProfilesState: StateFlow<UiState<List<PublicBirdProfile>>> = accountReloadTrigger
        .flatMapLatest {
            repository.observePublicProfiles()
                .map<List<PublicBirdProfile>, UiState<List<PublicBirdProfile>>> { profiles ->
                    UiState.Success(
                        profiles.sortedWith(
                            compareByDescending<PublicBirdProfile> { it.totalPoints }
                                .thenByDescending { it.totalBirds }
                                .thenBy { it.usernameLower }
                        )
                    )
                }
                .onStart { emit(UiState.Loading) }
                .catch { error ->
                    val firestoreError = unwrapFirestoreError(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing leaderboard", rootError)
                    emit(UiState.Error(rootError.message ?: "Bestenliste konnte nicht geladen werden."))
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val friendsState: StateFlow<UiState<List<FriendLinkDoc>>> = accountReloadTrigger
        .flatMapLatest {
            repository.observeFriends(currentUserId)
                .map<List<FriendLinkDoc>, UiState<List<FriendLinkDoc>>> { UiState.Success(it) }
                .onStart { emit(UiState.Loading) }
                .catch { error ->
                    val firestoreError = unwrapFirestoreError(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing friends", rootError)
                    emit(UiState.Error(rootError.message ?: "Freundesliste konnte nicht geladen werden."))
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    // Register search & filter state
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
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = emptyList()
    )

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _profileError = MutableStateFlow<String?>(null)
    val profileError: StateFlow<String?> = _profileError.asStateFlow()

    init {
        loadAccountNow()
        viewModelScope.launch {
            SaalfeldDatabase.ensureCatalogSeeded(appCtx)
        }
    }

    private fun loadAccountNow() {
        accountLoadJob?.cancel()
        accountWatchdogJob?.cancel()
        accountSnapshotJob?.cancel()
        _accountState.value = UiState.Loading
        accountWatchdogJob = viewModelScope.launch {
            delay(12_000L)
            if (_accountState.value is UiState.Loading) {
                _accountState.value = UiState.Error(
                    "Zeitüberschreitung bei Schritt „${repository.accountLoadingStep.value}“. Bitte Internetverbindung prüfen und erneut versuchen."
                )
                accountLoadJob?.cancel()
            }
        }
        accountLoadJob = viewModelScope.launch {
            try {
                val result = repository.loadInitialUserAccount(currentUserId)
                accountWatchdogJob?.cancel()
                result.onSuccess { account ->
                    _accountState.value = UiState.Success(account)
                    if (account != null) {
                        launch {
                            repository.syncProgressFromCloud(currentUserId)
                        }
                    }
                    accountSnapshotJob = viewModelScope.launch {
                        repository.observeUserAccountSnapshots(currentUserId).collect { liveAccount ->
                            if (liveAccount != null) {
                                _accountState.value = UiState.Success(liveAccount)
                            }
                        }
                    }
                }.onFailure { error ->
                    val firestoreError = unwrapFirestoreError(error)
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error loading user account", rootError)
                    _accountState.value = UiState.Error(
                        rootError.message ?: "Konto konnte nicht geladen werden."
                    )
                }
            } catch (t: Throwable) {
                accountWatchdogJob?.cancel()
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Unexpected throwable loading account", t)
                _accountState.value = UiState.Error(
                    t.localizedMessage ?: "Konto konnte nicht geladen werden (${t.javaClass.simpleName})."
                )
            }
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

    fun retryLoadAccount() {
        accountReloadTrigger.value += 1
        loadAccountNow()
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
                email = currentUserEmail,
                usernameInput = username,
                avatarId = avatarId,
                avatarBase64 = avatarBase64
            )
            _isBusy.value = false
            result.onSuccess {
                val trimmedUsername = username.trim()
                _accountState.value = UiState.Success(
                    UserAccount(
                        docId = currentUserId,
                        userId = currentUserId,
                        username = trimmedUsername,
                        usernameLower = trimmedUsername.lowercase(),
                        email = currentUserEmail,
                        avatarId = avatarId.ifBlank { "kingfisher" },
                        avatarBase64 = avatarBase64
                    )
                )
                _feedbackMessage.value = "Profil gespeichert!"
                repository.syncPendingSightings(currentUserId)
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
                val syncNote = if (outcome.syncedToCloud) "" else " (offline zwischengespeichert)"
                val discoveryNote = if (outcome.isFirstDiscovery) " · Neue Art entdeckt!" else ""
                _feedbackMessage.value =
                    "${outcome.addedCount}× ${species.germanName} (+${outcome.pointsEarned} Pkt)$discoveryNote$syncNote"
                onComplete(outcome)
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Beobachtung konnte nicht gespeichert werden."
            }
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.syncPendingSightings(currentUserId)
            _isBusy.value = false
            res.onSuccess { count ->
                _feedbackMessage.value = if (count > 0) {
                    "$count gespeicherte Beobachtung(en) synchronisiert."
                } else {
                    "Alle Daten sind aktuell."
                }
            }.onFailure {
                _feedbackMessage.value = "Keine Verbindung zur Synchronisation – bleibt lokal gesichert."
            }
        }
    }

    fun addFriend(target: PublicBirdProfile) {
        viewModelScope.launch {
            val result = repository.addFriend(currentUserId, target)
            result.onSuccess {
                _feedbackMessage.value = "${target.username} als Freund hinzugefügt."
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Freund konnte nicht hinzugefügt werden."
            }
        }
    }

    fun removeFriend(friendUid: String, username: String) {
        viewModelScope.launch {
            val result = repository.removeFriend(currentUserId, friendUid)
            result.onSuccess {
                _feedbackMessage.value = "$username aus Freunden entfernt."
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Konnte Freund nicht entfernen."
            }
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

    private fun unwrapFirestoreError(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    companion object {
        private const val TAG = "SaalfeldVM"
    }
}
