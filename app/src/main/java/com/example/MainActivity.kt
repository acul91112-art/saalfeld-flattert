package com.example

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.local.LocalAccountStore
import com.example.data.model.SightingSource
import com.example.data.remote.BirdRepository
import com.example.data.remote.configureAppCheck
import com.example.ui.components.ForestBackdrop
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BirdDetailScreen
import com.example.ui.screens.BirdMapScreen
import com.example.ui.screens.BirdRegisterScreen
import com.example.ui.screens.FriendsLeaderboardScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PhotosIdentifyScreen
import com.example.ui.screens.ProfileSetupScreen
import com.example.ui.screens.SightingsHistoryScreen
import com.example.ui.screens.StatsLevelScreen
import com.example.ui.theme.EmeraldDarkContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ErrorContainerDark
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.ForestCanopy
import com.example.ui.theme.ForestDeep
import com.example.ui.theme.ForestOutline
import com.example.ui.theme.ForestSurface
import com.example.ui.theme.MintOnContainer
import com.example.ui.theme.SaalfeldFlattertTheme
import com.example.ui.theme.TextSage
import com.example.ui.theme.TextWhite
import com.example.ui.viewmodel.PhotoIdentifyViewModel
import com.example.ui.viewmodel.SaalfeldViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.FirebaseApp

enum class MainTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    HOME(
        label = "Start",
        selectedIcon = Icons.Rounded.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "nav_home"
    ),
    ALBUM(
        label = "Album",
        selectedIcon = Icons.AutoMirrored.Rounded.MenuBook,
        unselectedIcon = Icons.AutoMirrored.Outlined.MenuBook,
        testTag = "nav_album"
    ),
    MAP(
        label = "Karte",
        selectedIcon = Icons.Rounded.Map,
        unselectedIcon = Icons.Outlined.Map,
        testTag = "nav_map"
    ),
    PHOTOS(
        label = "Fotos",
        selectedIcon = Icons.Rounded.PhotoCamera,
        unselectedIcon = Icons.Outlined.PhotoCamera,
        testTag = "nav_photos"
    ),
    FRIENDS(
        label = "Freunde",
        selectedIcon = Icons.Rounded.Group,
        unselectedIcon = Icons.Outlined.Group,
        testTag = "nav_friends"
    )
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installCrashDiagnosticHandler(applicationContext)
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            SaalfeldFlattertTheme {
                SaalfeldFlattertApp()
            }
        }
    }
}

private const val CRASH_PREFS = "saalfeld_crash_prefs"
private const val CRASH_KEY = "last_crash"
private var crashHandlerInstalled = false

private fun installCrashDiagnosticHandler(appContext: Context) {
    if (crashHandlerInstalled) return
    crashHandlerInstalled = true
    val previous = Thread.getDefaultUncaughtExceptionHandler()
    Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
        try {
            val summary = buildString {
                append(throwable.javaClass.simpleName)
                append(": ")
                append(throwable.message ?: "Unbekannter Fehler")
                val topFrames = throwable.stackTrace.take(6).joinToString("\n") { "  at $it" }
                if (topFrames.isNotEmpty()) {
                    append("\n")
                    append(topFrames)
                }
                throwable.cause?.let { c ->
                    append("\nCause: ")
                    append(c.javaClass.simpleName)
                    append(": ")
                    append(c.message ?: "")
                }
            }.take(1800)
            appContext.getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(CRASH_KEY, summary)
                .commit()
        } catch (_: Throwable) {
        }
        previous?.uncaughtException(thread, throwable)
    }
}

@Composable
private fun SaalfeldFlattertApp() {
    val context = LocalContext.current
    var previousCrash by remember(context) {
        mutableStateOf(
            context.getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE)
                .getString(CRASH_KEY, null)
        )
    }

    if (!previousCrash.isNullOrBlank()) {
        ForestBackdrop {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = ForestSurface,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, ErrorCoral.copy(alpha = 0.6f)),
                    modifier = Modifier.widthIn(max = 480.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Startfehler erkannt",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextWhite,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = previousCrash ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSage
                        )
                        Button(
                            onClick = {
                                context.getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE)
                                    .edit()
                                    .remove(CRASH_KEY)
                                    .apply()
                                previousCrash = null
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldPrimary,
                                contentColor = ForestDeep
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text("Neu versuchen", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        return
    }

    remember(context) {
        try {
            if (FirebaseApp.getApps(context).isEmpty()) {
                FirebaseApp.initializeApp(context)
            }
        } catch (_: Throwable) {
        }
        true
    }

    val accountStore = remember(context) {
        LocalAccountStore.getInstance(context.applicationContext)
    }
    val activeUserId by accountStore.activeUserId.collectAsStateWithLifecycle()
    val savedAccounts by accountStore.accounts.collectAsStateWithLifecycle()

    val uid = activeUserId
    if (uid.isNullOrBlank()) {
        AuthScreen(
            existingAccounts = savedAccounts,
            onNameLogin = { name, avatarId ->
                accountStore.signInWithName(nameInput = name, avatarId = avatarId)
            },
            onQuickSelectAccount = { selectedId ->
                accountStore.signInExisting(selectedId)
            }
        )
        return
    }

    key(uid) {
        AuthenticatedAppShell(
            uid = uid,
            accountStore = accountStore
        )
    }
}

@Composable
private fun AuthenticatedAppShell(
    uid: String,
    accountStore: LocalAccountStore
) {
    val context = LocalContext.current
    val appContext = context.applicationContext

    val saalfeldViewModel: SaalfeldViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                SaalfeldViewModel(
                    repository = BirdRepository(appContext),
                    currentUserId = uid,
                    appContext = appContext
                )
            }
        }
    )
    val photoViewModel: PhotoIdentifyViewModel = viewModel(key = uid)

    val accountState by saalfeldViewModel.accountState.collectAsStateWithLifecycle()
    val isBusy by saalfeldViewModel.isBusy.collectAsStateWithLifecycle()
    val profileError by saalfeldViewModel.profileError.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable(uid) { mutableStateOf(MainTab.HOME) }
    var selectedSpeciesIdForDetail by rememberSaveable(uid) { mutableStateOf<String?>(null) }
    var showStatsLevel by rememberSaveable(uid) { mutableStateOf(false) }
    var showHistory by rememberSaveable(uid) { mutableStateOf(false) }
    var isEditingProfile by rememberSaveable(uid) { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(saalfeldViewModel) {
        saalfeldViewModel.feedbackEvents.collect { msg ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    when (val accState = accountState) {
        UiState.Loading -> {
            ForestBackdrop {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = EmeraldPrimary)
                }
            }
        }

        is UiState.Error -> {
            ForestBackdrop {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        color = ForestSurface,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, ErrorCoral.copy(alpha = 0.6f)),
                        modifier = Modifier.widthIn(max = 460.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text(
                                text = "Profilfehler",
                                style = MaterialTheme.typography.titleLarge,
                                color = TextWhite
                            )
                            Surface(
                                color = ErrorContainerDark,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = accState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextWhite,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                            OutlinedButton(
                                onClick = { accountStore.signOut() },
                                border = BorderStroke(1.dp, ForestOutline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text("Zurück zur Anmeldung", color = TextSage)
                            }
                        }
                    }
                }
            }
        }

        is UiState.Success -> {
            val account = accState.data
            if (account == null || isEditingProfile) {
                if (isEditingProfile && account != null) {
                    BackHandler {
                        saalfeldViewModel.clearProfileError()
                        isEditingProfile = false
                    }
                }
                ProfileSetupScreen(
                    initialUsername = account?.username ?: "Vogelfreund",
                    initialAvatarId = account?.avatarId ?: "kingfisher",
                    initialAvatarBase64 = account?.avatarBase64,
                    isSaving = isBusy,
                    errorMessage = profileError,
                    isEditingExisting = isEditingProfile && account != null,
                    onCancelEdit = if (isEditingProfile && account != null) {
                        {
                            saalfeldViewModel.clearProfileError()
                            isEditingProfile = false
                        }
                    } else null,
                    onSave = { username, avatarId, avatarBase64 ->
                        saalfeldViewModel.saveProfile(
                            username = username,
                            avatarId = avatarId,
                            avatarBase64 = avatarBase64,
                            onSuccess = {
                                isEditingProfile = false
                            }
                        )
                    }
                )
            } else {
                val personalStats by saalfeldViewModel.personalStats.collectAsStateWithLifecycle()
                val allBirds by saalfeldViewModel.allBirds.collectAsStateWithLifecycle()
                val filteredBirds by saalfeldViewModel.filteredBirds.collectAsStateWithLifecycle()
                val searchQuery by saalfeldViewModel.searchQuery.collectAsStateWithLifecycle()
                val registerFilterResetKey by saalfeldViewModel.registerFilterResetKey.collectAsStateWithLifecycle()
                val selectedRarity by saalfeldViewModel.selectedRarity.collectAsStateWithLifecycle()
                val selectedFamily by saalfeldViewModel.selectedFamily.collectAsStateWithLifecycle()
                val availableFamilies by saalfeldViewModel.availableFamilies.collectAsStateWithLifecycle()
                val discoveryFilter by saalfeldViewModel.discoveryFilter.collectAsStateWithLifecycle()
                val userSightings by saalfeldViewModel.userSightings.collectAsStateWithLifecycle()
                val userPhotos by saalfeldViewModel.userPhotos.collectAsStateWithLifecycle()
                val sharedMapSightings by saalfeldViewModel.sharedMapSightings.collectAsStateWithLifecycle()
                val unmappedUserSightings by saalfeldViewModel.unmappedUserSightings.collectAsStateWithLifecycle()
                val shareLocationEnabled by saalfeldViewModel.shareLocationEnabled.collectAsStateWithLifecycle()
                val friendRequests by saalfeldViewModel.friendRequests.collectAsStateWithLifecycle()
                val friendActivities by saalfeldViewModel.friendActivities.collectAsStateWithLifecycle()
                val levelProgress by saalfeldViewModel.levelProgress.collectAsStateWithLifecycle()
                val badges by saalfeldViewModel.badges.collectAsStateWithLifecycle()
                val challenges by saalfeldViewModel.challenges.collectAsStateWithLifecycle()
                val statsSummary by saalfeldViewModel.statsSummary.collectAsStateWithLifecycle()
                val publicProfilesState by saalfeldViewModel.publicProfilesState.collectAsStateWithLifecycle()
                val friendsState by saalfeldViewModel.friendsState.collectAsStateWithLifecycle()
                val photoStage by photoViewModel.stage.collectAsStateWithLifecycle()

                val speciesCountPerRarity = remember(allBirds) {
                    (1..5).associateWith { rarity -> allBirds.count { it.species.rarity == rarity } }
                }
                val profilesList = (publicProfilesState as? UiState.Success)?.data ?: emptyList()
                val weeklyChampion = remember(profilesList) {
                    saalfeldViewModel.computeWeeklyChampion(profilesList)
                }
                val monthlyChampion = remember(profilesList) {
                    saalfeldViewModel.computeMonthlyChampion(profilesList)
                }
                val yearlyChampion = remember(profilesList) {
                    saalfeldViewModel.computeYearlyChampion(profilesList)
                }

                val detailBird = remember(selectedSpeciesIdForDetail, allBirds) {
                    selectedSpeciesIdForDetail?.let { sid ->
                        allBirds.firstOrNull { it.species.id == sid }
                    }
                }

                if (detailBird != null) {
                    val speciesSightings = remember(userSightings, detailBird.species.id) {
                        userSightings.filter { it.speciesId == detailBird.species.id }
                    }
                    val speciesPhotos = remember(userPhotos, detailBird.species.id) {
                        userPhotos.filter { it.speciesId == detailBird.species.id }
                    }
                    val navigationList = remember(filteredBirds, allBirds, detailBird.species.id) {
                        if (filteredBirds.any { it.species.id == detailBird.species.id }) filteredBirds else allBirds
                    }
                    val currentDetailIndex = remember(navigationList, detailBird.species.id) {
                        navigationList.indexOfFirst { it.species.id == detailBird.species.id }
                    }
                    val hasPrev = currentDetailIndex > 0
                    val hasNext = currentDetailIndex >= 0 && currentDetailIndex < navigationList.lastIndex
                    val posText = if (currentDetailIndex >= 0 && navigationList.isNotEmpty()) {
                        "${currentDetailIndex + 1} / ${navigationList.size}"
                    } else null

                    Box(modifier = Modifier.fillMaxSize()) {
                        BirdDetailScreen(
                            item = detailBird,
                            speciesSightings = speciesSightings,
                            speciesPhotos = speciesPhotos,
                            speciesPositionText = posText,
                            hasPreviousSpecies = hasPrev,
                            hasNextSpecies = hasNext,
                            onPreviousSpecies = {
                                if (hasPrev) {
                                    selectedSpeciesIdForDetail = navigationList[currentDetailIndex - 1].species.id
                                }
                            },
                            onNextSpecies = {
                                if (hasNext) {
                                    selectedSpeciesIdForDetail = navigationList[currentDetailIndex + 1].species.id
                                }
                            },
                            onRequestImage = saalfeldViewModel::requestSpeciesImage,
                            onCreateSighting = { draft ->
                                saalfeldViewModel.recordSighting(
                                    species = detailBird.species,
                                    count = draft.count,
                                    source = SightingSource.REGISTER,
                                    observedAtMillis = draft.observedAtMillis,
                                    latitude = draft.latitude,
                                    longitude = draft.longitude,
                                    locationLabel = draft.locationLabel,
                                    note = draft.note
                                )
                            },
                            onUpdateSighting = { sightingId, draft ->
                                saalfeldViewModel.updateSighting(
                                    sightingId = sightingId,
                                    newCount = draft.count,
                                    newObservedAtMillis = draft.observedAtMillis,
                                    newLatitude = draft.latitude,
                                    newLongitude = draft.longitude,
                                    newLocationLabel = draft.locationLabel,
                                    newNote = draft.note
                                )
                            },
                            onDeleteSighting = { sightingId ->
                                saalfeldViewModel.deleteSighting(sightingId)
                            },
                            onBack = { selectedSpeciesIdForDetail = null }
                        )
                        SnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(16.dp)
                        ) { data -> SaalfeldSnackbar(data.visuals.message) }
                    }
                } else if (showStatsLevel) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        StatsLevelScreen(
                            stats = personalStats,
                            summary = statsSummary,
                            levelProgress = levelProgress,
                            badges = badges,
                            challenges = challenges,
                            speciesCountPerRarityInCatalog = speciesCountPerRarity,
                            onOpenRarityTier = { rarity ->
                                showStatsLevel = false
                                saalfeldViewModel.openRarityTier(rarity)
                                currentTab = MainTab.ALBUM
                            },
                            onOpenSpeciesDetail = { item ->
                                selectedSpeciesIdForDetail = item.species.id
                            },
                            onBack = { showStatsLevel = false }
                        )
                        SnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(16.dp)
                        ) { data -> SaalfeldSnackbar(data.visuals.message) }
                    }
                } else if (showHistory) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        SightingsHistoryScreen(
                            sightings = userSightings,
                            allBirds = allBirds,
                            onCreateSighting = { species, draft ->
                                saalfeldViewModel.recordSighting(
                                    species = species,
                                    count = draft.count,
                                    source = SightingSource.REGISTER,
                                    observedAtMillis = draft.observedAtMillis,
                                    latitude = draft.latitude,
                                    longitude = draft.longitude,
                                    locationLabel = draft.locationLabel,
                                    note = draft.note
                                )
                            },
                            onUpdateSighting = { sightingId, draft ->
                                saalfeldViewModel.updateSighting(
                                    sightingId = sightingId,
                                    newCount = draft.count,
                                    newObservedAtMillis = draft.observedAtMillis,
                                    newLatitude = draft.latitude,
                                    newLongitude = draft.longitude,
                                    newLocationLabel = draft.locationLabel,
                                    newNote = draft.note
                                )
                            },
                            onDeleteSighting = { sightingId ->
                                saalfeldViewModel.deleteSighting(sightingId)
                            },
                            onOpenSpeciesDetail = { item ->
                                selectedSpeciesIdForDetail = item.species.id
                            },
                            onBack = { showHistory = false }
                        )
                        SnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(16.dp)
                        ) { data -> SaalfeldSnackbar(data.visuals.message) }
                    }
                } else {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val useRail = maxWidth >= 720.dp

                        Scaffold(
                            containerColor = ForestDeep,
                            contentWindowInsets = WindowInsets(0, 0, 0, 0),
                            snackbarHost = {
                                SnackbarHost(hostState = snackbarHostState) { data ->
                                    SaalfeldSnackbar(data.visuals.message)
                                }
                            },
                            bottomBar = {
                                if (!useRail) {
                                    NavigationBar(
                                        containerColor = ForestCanopy,
                                        contentColor = TextWhite
                                    ) {
                                        MainTab.entries.forEach { tab ->
                                            val selected = currentTab == tab
                                            NavigationBarItem(
                                                selected = selected,
                                                onClick = { currentTab = tab },
                                                icon = {
                                                    Icon(
                                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                        contentDescription = tab.label
                                                    )
                                                },
                                                label = {
                                                    Text(
                                                        text = tab.label,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        maxLines = 1
                                                    )
                                                },
                                                colors = NavigationBarItemDefaults.colors(
                                                    selectedIconColor = MintOnContainer,
                                                    selectedTextColor = EmeraldPrimary,
                                                    indicatorColor = EmeraldDarkContainer,
                                                    unselectedIconColor = TextSage,
                                                    unselectedTextColor = TextSage
                                                ),
                                                modifier = Modifier.testTag(tab.testTag)
                                            )
                                        }
                                    }
                                }
                            }
                        ) { innerPadding ->
                            ForestBackdrop {
                                Row(modifier = Modifier.fillMaxSize()) {
                                    if (useRail) {
                                        NavigationRail(
                                            containerColor = ForestCanopy,
                                            contentColor = TextWhite,
                                            modifier = Modifier
                                                .fillMaxHeight()
                                                .statusBarsPadding()
                                                .navigationBarsPadding()
                                        ) {
                                            Spacer(modifier = Modifier.height(16.dp))
                                            MainTab.entries.forEach { tab ->
                                                val selected = currentTab == tab
                                                NavigationRailItem(
                                                    selected = selected,
                                                    onClick = { currentTab = tab },
                                                    icon = {
                                                        Icon(
                                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                            contentDescription = tab.label
                                                        )
                                                    },
                                                    label = { Text(tab.label) },
                                                    colors = NavigationRailItemDefaults.colors(
                                                        selectedIconColor = MintOnContainer,
                                                        selectedTextColor = EmeraldPrimary,
                                                        indicatorColor = EmeraldDarkContainer,
                                                        unselectedIconColor = TextSage,
                                                        unselectedTextColor = TextSage
                                                    ),
                                                    modifier = Modifier.testTag(tab.testTag)
                                                )
                                            }
                                        }
                                    }

                                    val screenPadding = PaddingValues(
                                        top = innerPadding.calculateTopPadding(),
                                        bottom = innerPadding.calculateBottomPadding()
                                    )

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .statusBarsPadding()
                                    ) {
                                        when (currentTab) {
                                            MainTab.HOME -> {
                                                HomeScreen(
                                                    account = account,
                                                    stats = personalStats,
                                                    levelProgress = levelProgress,
                                                    statsSummary = statsSummary,
                                                    totalCatalogSpecies = allBirds.size.coerceAtLeast(340),
                                                    speciesCountPerRarityInCatalog = speciesCountPerRarity,
                                                    shareLocationEnabled = shareLocationEnabled,
                                                    onToggleShareLocation = saalfeldViewModel::setShareLocationEnabled,
                                                    onOpenRegister = { currentTab = MainTab.ALBUM },
                                                    onOpenDiscoveredBirds = {
                                                        saalfeldViewModel.openDiscoveredBirds()
                                                        currentTab = MainTab.ALBUM
                                                    },
                                                    onOpenRarityTier = { rarity ->
                                                        saalfeldViewModel.openRarityTier(rarity)
                                                        currentTab = MainTab.ALBUM
                                                    },
                                                    onOpenStatsLevel = { showStatsLevel = true },
                                                    onOpenHistory = { showHistory = true },
                                                    onSyncNow = { saalfeldViewModel.syncNow() },
                                                    onEditProfile = {
                                                        saalfeldViewModel.clearProfileError()
                                                        isEditingProfile = true
                                                    },
                                                    onSignOut = { accountStore.signOut() },
                                                    contentPadding = screenPadding
                                                )
                                            }

                                            MainTab.ALBUM -> {
                                                BirdRegisterScreen(
                                                    birds = filteredBirds,
                                                    allBirds = allBirds,
                                                    totalCatalogCount = allBirds.size,
                                                    discoveredCount = allBirds.count { it.discovered },
                                                    userPhotos = userPhotos,
                                                    searchQuery = searchQuery,
                                                    filterResetKey = registerFilterResetKey,
                                                    selectedRarity = selectedRarity,
                                                    selectedFamily = selectedFamily,
                                                    availableFamilies = availableFamilies,
                                                    discoveryFilter = discoveryFilter,
                                                    onSearchQueryChange = saalfeldViewModel::updateSearchQuery,
                                                    onToggleRarity = saalfeldViewModel::toggleRarityFilter,
                                                    onSelectFamily = saalfeldViewModel::setFamilyFilter,
                                                    onDiscoveryFilterChange = saalfeldViewModel::setDiscoveryFilter,
                                                    onOnlyRarityTier = saalfeldViewModel::openRarityTier,
                                                    onResetFilters = saalfeldViewModel::resetRegisterFilters,
                                                    onRequestImage = saalfeldViewModel::requestSpeciesImage,
                                                    onOpenSpeciesDetail = { item ->
                                                        selectedSpeciesIdForDetail = item.species.id
                                                    },
                                                    onRecordSighting = { species, count ->
                                                        saalfeldViewModel.recordSighting(
                                                            species = species,
                                                            count = count,
                                                            source = SightingSource.REGISTER
                                                        )
                                                    },
                                                    onCreateSighting = { species, draft ->
                                                        saalfeldViewModel.recordSighting(
                                                            species = species,
                                                            count = draft.count,
                                                            source = SightingSource.REGISTER,
                                                            observedAtMillis = draft.observedAtMillis,
                                                            latitude = draft.latitude,
                                                            longitude = draft.longitude,
                                                            locationLabel = draft.locationLabel,
                                                            note = draft.note
                                                        )
                                                    },
                                                    contentPadding = screenPadding
                                                )
                                            }

                                            MainTab.MAP -> {
                                                BirdMapScreen(
                                                    currentUserId = uid,
                                                    mapSightings = sharedMapSightings,
                                                    unmappedSightings = unmappedUserSightings,
                                                    allBirds = allBirds,
                                                    profiles = profilesList,
                                                    shareLocationEnabled = shareLocationEnabled,
                                                    onToggleShareLocation = saalfeldViewModel::setShareLocationEnabled,
                                                    onOpenSpeciesDetail = { item ->
                                                        selectedSpeciesIdForDetail = item.species.id
                                                    },
                                                    onCreateSighting = { species, draft ->
                                                        saalfeldViewModel.recordSighting(
                                                            species = species,
                                                            count = draft.count,
                                                            source = SightingSource.REGISTER,
                                                            observedAtMillis = draft.observedAtMillis,
                                                            latitude = draft.latitude,
                                                            longitude = draft.longitude,
                                                            locationLabel = draft.locationLabel,
                                                            note = draft.note
                                                        )
                                                    },
                                                    onUpdateSighting = { sightingId, draft ->
                                                        saalfeldViewModel.updateSighting(
                                                            sightingId = sightingId,
                                                            newCount = draft.count,
                                                            newObservedAtMillis = draft.observedAtMillis,
                                                            newLatitude = draft.latitude,
                                                            newLongitude = draft.longitude,
                                                            newLocationLabel = draft.locationLabel,
                                                            newNote = draft.note
                                                        )
                                                    },
                                                    onDeleteSighting = { sightingId ->
                                                        saalfeldViewModel.deleteSighting(sightingId)
                                                    },
                                                    contentPadding = screenPadding
                                                )
                                            }

                                            MainTab.PHOTOS -> {
                                                PhotosIdentifyScreen(
                                                    stage = photoStage,
                                                    allBirds = allBirds,
                                                    savedPhotos = userPhotos,
                                                    onPhotoReady = { bitmap ->
                                                        photoViewModel.analyzePhoto(bitmap, allBirds, appContext)
                                                    },
                                                    onSwitchToManual = photoViewModel::switchToManualPicker,
                                                    onSelectSpeciesManually = { species, prevCount ->
                                                        photoViewModel.selectSpeciesManually(species, prevCount)
                                                    },
                                                    onConfirmOkay = { species, count, source, bitmap ->
                                                        photoViewModel.setConfirmationSaving(true)
                                                        saalfeldViewModel.saveBirdPhoto(
                                                            bitmap = bitmap,
                                                            species = species,
                                                            showFeedback = false,
                                                            onError = { err ->
                                                                photoViewModel.setConfirmationSaving(false, err)
                                                            }
                                                        ) { savedPhoto ->
                                                            saalfeldViewModel.recordSighting(
                                                                species = species,
                                                                count = count,
                                                                source = source,
                                                                photoId = savedPhoto.id,
                                                                onError = { err ->
                                                                    photoViewModel.setConfirmationSaving(false, err)
                                                                }
                                                            ) {
                                                                photoViewModel.resetToCamera()
                                                            }
                                                        }
                                                    },
                                                    onSavePhotoDirectly = { bitmap, species ->
                                                        saalfeldViewModel.saveBirdPhoto(
                                                            bitmap = bitmap,
                                                            species = species,
                                                            showFeedback = true
                                                        )
                                                    },
                                                    onAssignPhotoSpecies = saalfeldViewModel::assignPhotoToSpecies,
                                                    onDeletePhoto = saalfeldViewModel::deletePhoto,
                                                    onOpenSpeciesDetail = { item ->
                                                        selectedSpeciesIdForDetail = item.species.id
                                                    },
                                                    onCancel = photoViewModel::resetToCamera,
                                                    contentPadding = screenPadding
                                                )
                                            }

                                            MainTab.FRIENDS -> {
                                                FriendsLeaderboardScreen(
                                                    currentUserId = uid,
                                                    profilesState = publicProfilesState,
                                                    friendsState = friendsState,
                                                    friendRequests = friendRequests,
                                                    friendActivities = friendActivities,
                                                    sharedChallenges = challenges.filter { it.isSharedWithFriends },
                                                    weeklyChampion = weeklyChampion,
                                                    monthlyChampion = monthlyChampion,
                                                    yearlyChampion = yearlyChampion,
                                                    onSendFriendRequest = saalfeldViewModel::sendFriendRequest,
                                                    onAcceptFriendRequest = saalfeldViewModel::acceptFriendRequest,
                                                    onDeclineFriendRequest = saalfeldViewModel::declineFriendRequest,
                                                    onRemoveFriend = saalfeldViewModel::removeFriend,
                                                    contentPadding = screenPadding
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SaalfeldSnackbar(message: String) {
    Snackbar(
        containerColor = ForestSurface,
        contentColor = TextWhite,
        shape = RoundedCornerShape(14.dp)
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = EmeraldPrimary
        )
    }
}
