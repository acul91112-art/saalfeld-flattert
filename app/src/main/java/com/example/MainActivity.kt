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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Home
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
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.remote.BirdRepository
import com.example.data.remote.configureAppCheck
import com.example.data.remote.signOutUser
import com.example.ui.components.ForestBackdrop
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BirdRegisterScreen
import com.example.ui.screens.FriendsLeaderboardScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PhotosIdentifyScreen
import com.example.ui.screens.ProfileSetupScreen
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
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

enum class MainTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    HOME(
        label = "Startseite",
        selectedIcon = Icons.Rounded.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "nav_home"
    ),
    FRIENDS(
        label = "Freunde",
        selectedIcon = Icons.Rounded.Group,
        unselectedIcon = Icons.Outlined.Group,
        testTag = "nav_friends"
    ),
    PHOTOS(
        label = "Fotos",
        selectedIcon = Icons.Rounded.PhotoCamera,
        unselectedIcon = Icons.Outlined.PhotoCamera,
        testTag = "nav_photos"
    )
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installCrashDiagnosticHandler(applicationContext)
        super.onCreate(savedInstanceState)
        // App Check MUST be configured before Firebase / ViewModels / setContent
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

private fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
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

    val firebaseReady = remember(context) {
        try {
            FirebaseApp.getApps(context).isNotEmpty() || FirebaseApp.initializeApp(context) != null
        } catch (_: Throwable) {
            false
        }
    }

    if (!firebaseReady) {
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
                    modifier = Modifier.widthIn(max = 460.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Firebase-Konfiguration fehlt",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextWhite,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Diese APK wurde ohne google-services.json gebaut. Hinterlege den Inhalt von app/google-services.json auf GitHub unter Settings -> Secrets -> Actions als GOOGLE_SERVICES_JSON und starte den Build dort neu.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSage,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
        return
    }

    val authInstance = remember {
        try {
            Firebase.auth
        } catch (_: Throwable) {
            null
        }
    }
    if (authInstance == null) {
        return
    }

    val authFlow = remember(authInstance) { authInstance.authStateFlow() }
    val currentUser by authFlow.collectAsStateWithLifecycle(initialValue = authInstance.currentUser)

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
        return
    }

    key(user.uid) {
        AuthenticatedAppShell(user = user)
    }
}

@Composable
private fun AuthenticatedAppShell(user: FirebaseUser) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val uid = user.uid
    val email = user.email ?: ""

    val saalfeldViewModel: SaalfeldViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                SaalfeldViewModel(
                    repository = BirdRepository(appContext),
                    currentUserId = uid,
                    currentUserEmail = email,
                    appContext = appContext
                )
            }
        }
    )
    val photoViewModel: PhotoIdentifyViewModel = viewModel(key = uid)

    val accountState by saalfeldViewModel.accountState.collectAsStateWithLifecycle()
    val accountLoadingStep by saalfeldViewModel.accountLoadingStep.collectAsStateWithLifecycle()
    val isBusy by saalfeldViewModel.isBusy.collectAsStateWithLifecycle()
    val feedbackMessage by saalfeldViewModel.feedbackMessage.collectAsStateWithLifecycle()
    val profileError by saalfeldViewModel.profileError.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable(uid) { mutableStateOf(MainTab.HOME) }
    var showRegister by rememberSaveable(uid) { mutableStateOf(false) }
    var isEditingProfile by rememberSaveable(uid) { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(feedbackMessage) {
        val msg = feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            saalfeldViewModel.clearFeedback()
        }
    }

    when (val accState = accountState) {
        UiState.Loading -> {
            var elapsedSeconds by remember(uid) { mutableStateOf(0) }
            LaunchedEffect(uid) {
                while (true) {
                    delay(1000L)
                    elapsedSeconds += 1
                }
            }
            ForestBackdrop {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.widthIn(max = 420.dp)
                    ) {
                        CircularProgressIndicator(color = EmeraldPrimary)
                        Text(
                            text = "Lade dein Vogelprofil...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSage
                        )
                        Text(
                            text = "Version 1.0.5",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSage.copy(alpha = 0.55f)
                        )
                        if (elapsedSeconds >= 2) {
                            Text(
                                text = "Verbinde mit Cloud-Datenbank... ($elapsedSeconds s)",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSage.copy(alpha = 0.85f),
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = accountLoadingStep,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSage.copy(alpha = 0.7f),
                                textAlign = TextAlign.Center
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = { saalfeldViewModel.retryLoadAccount() },
                                    border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.6f)),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("Erneut laden", color = EmeraldPrimary)
                                }
                                OutlinedButton(
                                    onClick = { signOutUser(credentialManager, scope) },
                                    border = BorderStroke(1.dp, ForestOutline),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("Abmelden", color = TextSage)
                                }
                            }
                        }
                    }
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
                                text = "Verbindungsproblem",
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
                            Button(
                                onClick = { saalfeldViewModel.retryLoadAccount() },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmeraldPrimary,
                                    contentColor = ForestDeep
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text("Erneut versuchen", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { signOutUser(credentialManager, scope) },
                                border = BorderStroke(1.dp, ForestOutline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text("Abmelden", color = TextSage)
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
                    initialUsername = account?.username ?: suggestUsername(user.displayName, email),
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
            } else if (showRegister) {
                val allBirds by saalfeldViewModel.allBirds.collectAsStateWithLifecycle()
                val filteredBirds by saalfeldViewModel.filteredBirds.collectAsStateWithLifecycle()
                val searchQuery by saalfeldViewModel.searchQuery.collectAsStateWithLifecycle()
                val selectedRarity by saalfeldViewModel.selectedRarity.collectAsStateWithLifecycle()
                val discoveryFilter by saalfeldViewModel.discoveryFilter.collectAsStateWithLifecycle()
                Box(modifier = Modifier.fillMaxSize()) {
                    BirdRegisterScreen(
                        birds = filteredBirds,
                        totalCatalogCount = allBirds.size,
                        searchQuery = searchQuery,
                        selectedRarity = selectedRarity,
                        discoveryFilter = discoveryFilter,
                        onSearchQueryChange = saalfeldViewModel::updateSearchQuery,
                        onToggleRarity = saalfeldViewModel::toggleRarityFilter,
                        onDiscoveryFilterChange = saalfeldViewModel::setDiscoveryFilter,
                        onRequestImage = saalfeldViewModel::requestSpeciesImage,
                        onRecordSighting = { species, count ->
                            saalfeldViewModel.recordSighting(
                                species = species,
                                count = count,
                                source = com.example.data.model.SightingSource.REGISTER
                            )
                        },
                        onBack = { showRegister = false }
                    )

                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(16.dp)
                    ) { data ->
                        SaalfeldSnackbar(data.visuals.message)
                    }
                }
            } else {
                val personalStats by saalfeldViewModel.personalStats.collectAsStateWithLifecycle()
                val allBirds by saalfeldViewModel.allBirds.collectAsStateWithLifecycle()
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
                                                    style = MaterialTheme.typography.labelMedium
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
                                                totalCatalogSpecies = allBirds.size.coerceAtLeast(340),
                                                speciesCountPerRarityInCatalog = speciesCountPerRarity,
                                                onOpenRegister = { showRegister = true },
                                                onSyncNow = { saalfeldViewModel.syncNow() },
                                                onEditProfile = {
                                                    saalfeldViewModel.clearProfileError()
                                                    isEditingProfile = true
                                                },
                                                onSignOut = { signOutUser(credentialManager, scope) },
                                                contentPadding = screenPadding
                                            )
                                        }

                                        MainTab.FRIENDS -> {
                                            FriendsLeaderboardScreen(
                                                currentUserId = uid,
                                                profilesState = publicProfilesState,
                                                friendsState = friendsState,
                                                weeklyChampion = weeklyChampion,
                                                monthlyChampion = monthlyChampion,
                                                yearlyChampion = yearlyChampion,
                                                onAddFriend = saalfeldViewModel::addFriend,
                                                onRemoveFriend = saalfeldViewModel::removeFriend,
                                                contentPadding = screenPadding
                                            )
                                        }

                                        MainTab.PHOTOS -> {
                                            PhotosIdentifyScreen(
                                                stage = photoStage,
                                                allBirds = allBirds,
                                                onPhotoReady = { bitmap ->
                                                    photoViewModel.analyzePhoto(bitmap, allBirds)
                                                },
                                                onSwitchToManual = photoViewModel::switchToManualPicker,
                                                onSelectSpeciesManually = { species, prevCount ->
                                                    photoViewModel.selectSpeciesManually(species, prevCount)
                                                },
                                                onConfirmOkay = { species, count, source ->
                                                    saalfeldViewModel.recordSighting(
                                                        species = species,
                                                        count = count,
                                                        source = source
                                                    ) {
                                                        photoViewModel.resetToCamera()
                                                    }
                                                },
                                                onCancel = photoViewModel::resetToCamera,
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

private fun suggestUsername(displayName: String?, email: String): String {
    val raw = displayName?.trim()?.takeIf { it.isNotEmpty() }
        ?: email.substringBefore("@").trim()
    val cleaned = raw.replace(Regex("\\s+"), " ").take(24)
    return if (cleaned.length >= 3) cleaned else "Vogelfreund"
}
