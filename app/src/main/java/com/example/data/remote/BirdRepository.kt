package com.example.data.remote

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.local.BirdDao
import com.example.data.local.PendingSightingEntity
import com.example.data.local.SaalfeldDatabase
import com.example.data.local.UserSpeciesProgressEntity
import com.example.data.model.BirdSpecies
import com.example.data.model.BirdWithProgress
import com.example.data.model.FriendLinkDoc
import com.example.data.model.PeriodKeys
import com.example.data.model.PersonalStats
import com.example.data.model.PublicBirdProfile
import com.example.data.model.SightingSource
import com.example.data.model.SpeciesProgressDoc
import com.example.data.model.UserAccount
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.UUID

data class SightingResult(
    val species: BirdSpecies,
    val addedCount: Int,
    val newTotalForSpecies: Int,
    val pointsEarned: Long,
    val isFirstDiscovery: Boolean,
    val syncedToCloud: Boolean
)

class BirdRepository(
    private val db: FirebaseFirestore,
    private val birdDao: BirdDao,
    val imageResolver: BirdImageResolver,
    private val databaseId: String = "",
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        birdDao = SaalfeldDatabase.getInstance(context.applicationContext).birdDao(),
        imageResolver = BirdImageResolver(
            SaalfeldDatabase.getInstance(context.applicationContext).birdDao()
        ),
        databaseId = context.applicationContext.getString(R.string.firestore_database_id)
    )

    private val syncMutex = Mutex()

    private val _accountLoadingStep = MutableStateFlow("1/4 Prüfe Sitzung...")
    val accountLoadingStep: StateFlow<String> = _accountLoadingStep.asStateFlow()

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Benutzer muss mit Google angemeldet sein.")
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
            birdDao.observePendingCount(userId),
            publicProfileFlow
        ) { progressList, pendingCount, cloudProfile ->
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
                totalBirds = maxOf(localBirds, cloudProfile?.totalBirds?.toInt() ?: 0),
                discoveredSpecies = maxOf(localSpecies, cloudProfile?.totalSpecies?.toInt() ?: 0),
                totalPoints = maxOf(computedPoints, cloudProfile?.totalPoints ?: 0L),
                speciesByRarity = speciesByRarity,
                birdsByRarity = birdsByRarity,
                pendingSyncCount = pendingCount
            )
        }
    }

    suspend fun loadInitialUserAccount(userId: String): Result<UserAccount?> {
        return try {
            _accountLoadingStep.value = "1/4 Prüfe Google-Sitzung..."
            val uid = requireUserId()
            check(uid == userId) { "Sitzungs-UID stimmt nicht überein." }

            _accountLoadingStep.value = "1b/4 Initialisiere Datenbank..."
            val docRef = db.collection("users").document(userId)

            _accountLoadingStep.value = "2/4 Prüfe lokalen Speicher..."
            val cacheResult = awaitTaskSafely(CACHE_FETCH_TIMEOUT_MS) {
                docRef.get(Source.CACHE)
            }
            val cachedAccount = cacheResult.getOrNull()?.let { cacheSnap ->
                if (cacheSnap.exists()) {
                    runCatching {
                        cacheSnap.toObject(
                            UserAccount::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }.getOrNull()
                } else {
                    null
                }
            }

            if (cachedAccount != null) {
                return Result.success(cachedAccount)
            }

            if (databaseId.isNotBlank()) {
                when (
                    val rest = fetchUserAccountViaRest(
                        auth = auth,
                        databaseId = databaseId,
                        userId = userId,
                        onStep = { step -> _accountLoadingStep.value = step }
                    )
                ) {
                    is RestAccountResult.Found -> return Result.success(rest.account)
                    RestAccountResult.NotFound -> return Result.success(null)
                    is RestAccountResult.Error -> {
                        Log.w(TAG, "REST load failed (${rest.message}); trying Firestore SDK fallback")
                        _accountLoadingStep.value = "4b/4 Cloud-Reserveabfrage (SDK)..."
                        val sdkFallback = awaitTaskSafely(CLOUD_FETCH_TIMEOUT_MS) {
                            docRef.get(Source.SERVER)
                        }
                        sdkFallback.onSuccess { serverSnap ->
                            return Result.success(
                                serverSnap.toObject(
                                    UserAccount::class.java,
                                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                                )
                            )
                        }
                        val err = IllegalStateException(rest.message)
                        handleFirestoreError(err, OperationType.GET, docRef.path)
                        return Result.failure(err)
                    }
                }
            }

            _accountLoadingStep.value = "3/4 Frage Cloud-Datenbank (SDK)..."
            val sdkResult = awaitTaskSafely(CLOUD_FETCH_TIMEOUT_MS) {
                docRef.get(Source.SERVER)
            }
            sdkResult.fold(
                onSuccess = { serverSnap ->
                    Result.success(
                        serverSnap.toObject(
                            UserAccount::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    )
                },
                onFailure = { error ->
                    val err = if (error is TimeoutCancellationException) {
                        IllegalStateException(
                            "Zeitüberschreitung beim Laden deines Cloud-Profils. Bitte Internetverbindung prüfen und erneut versuchen.",
                            error
                        )
                    } else {
                        (error as? Exception) ?: IllegalStateException(
                            error.localizedMessage ?: "Cloud-Profil konnte nicht geladen werden.",
                            error
                        )
                    }
                    handleFirestoreError(err, OperationType.GET, docRef.path)
                    Result.failure(err)
                }
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "users/$userId")
            Result.failure(e)
        }
    }

    fun observeUserAccountSnapshots(userId: String): Flow<UserAccount?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Sitzungs-UID stimmt nicht überein." }
        val docRef = db.collection("users").document(userId)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        UserAccount::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, docRef.path)
                    }
                }
        )
    }

    fun observeMyPublicProfile(userId: String): Flow<PublicBirdProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Sitzungs-UID stimmt nicht überein." }
        val docRef = db.collection("publicProfiles").document(userId)

        var emittedInitial = false
        try {
            val cacheSnap = withTimeoutOrNull(CACHE_FETCH_TIMEOUT_MS) {
                docRef.get(Source.CACHE).await()
            }
            if (cacheSnap != null && cacheSnap.exists()) {
                emit(
                    cacheSnap.toObject(
                        PublicBirdProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                )
                emittedInitial = true
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }

        if (!emittedInitial) {
            try {
                val serverSnap = withTimeout(CLOUD_FETCH_TIMEOUT_MS) {
                    docRef.get(Source.SERVER).await()
                }
                emit(
                    serverSnap.toObject(
                        PublicBirdProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                )
                emittedInitial = true
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.GET, docRef.path)
            }
        }

        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        PublicBirdProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, docRef.path)
                    }
                    if (!emittedInitial) {
                        throw error
                    }
                }
        )
    }

    fun observePublicProfiles(): Flow<List<PublicBirdProfile>> = flow {
        val uid = requireUserId()
        val path = "publicProfiles"
        val query = db.collection(path)
            .whereEqualTo("publicProfile", true)
            .limit(200)

        var emittedInitial = false
        try {
            val cacheSnap = withTimeoutOrNull(CACHE_FETCH_TIMEOUT_MS) {
                query.get(Source.CACHE).await()
            }
            if (cacheSnap != null && !cacheSnap.isEmpty) {
                emit(
                    cacheSnap.toObjects(
                        PublicBirdProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                )
                emittedInitial = true
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }

        if (!emittedInitial) {
            try {
                val serverSnap = withTimeout(CLOUD_FETCH_TIMEOUT_MS) {
                    query.get(Source.SERVER).await()
                }
                emit(
                    serverSnap.toObjects(
                        PublicBirdProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                )
                emittedInitial = true
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                val timeoutError = IllegalStateException(
                    "Bestenliste konnte nicht rechtzeitig geladen werden (12 s).",
                    e
                )
                handleFirestoreError(timeoutError, OperationType.LIST, path)
                throw timeoutError
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.LIST, path)
                throw e
            }
        }

        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PublicBirdProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    if (!emittedInitial) {
                        throw error
                    }
                }
        )
    }

    fun observeFriends(userId: String): Flow<List<FriendLinkDoc>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Sitzungs-UID stimmt nicht überein." }
        val path = "users/$userId/friends"
        val collectionRef = db.collection("users").document(userId).collection("friends")

        var emittedInitial = false
        try {
            val cacheSnap = withTimeoutOrNull(CACHE_FETCH_TIMEOUT_MS) {
                collectionRef.get(Source.CACHE).await()
            }
            if (cacheSnap != null && !cacheSnap.isEmpty) {
                emit(
                    cacheSnap.toObjects(
                        FriendLinkDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                )
                emittedInitial = true
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }

        if (!emittedInitial) {
            try {
                val serverSnap = withTimeout(CLOUD_FETCH_TIMEOUT_MS) {
                    collectionRef.get(Source.SERVER).await()
                }
                emit(
                    serverSnap.toObjects(
                        FriendLinkDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                )
                emittedInitial = true
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                val timeoutError = IllegalStateException(
                    "Freundesliste konnte nicht rechtzeitig geladen werden (12 s).",
                    e
                )
                handleFirestoreError(timeoutError, OperationType.LIST, path)
                throw timeoutError
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.LIST, path)
                throw e
            }
        }

        emitAll(
            collectionRef.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FriendLinkDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    if (!emittedInitial) {
                        throw error
                    }
                }
        )
    }

    suspend fun saveOrUpdateProfile(
        userId: String,
        email: String,
        usernameInput: String,
        avatarId: String,
        avatarBase64: String?
    ): Result<Unit> {
        val username = usernameInput.trim()
        val usernameLower = username.lowercase(Locale.GERMANY)
        if (username.length !in 3..24) {
            return Result.failure(IllegalArgumentException("Benutzername muss 3 bis 24 Zeichen lang sein."))
        }
        if (avatarBase64 != null && avatarBase64.length > 75_000) {
            return Result.failure(IllegalArgumentException("Profilbild ist zu groß. Bitte kleineres Bild wählen."))
        }

        return try {
            val uid = requireUserId()
            check(uid == userId) { "Nicht autorisiert." }

            withTimeout(8_000L) {
                // Prüfe ob Benutzername schon von jemand anderem vergeben ist
                val existingProfiles = db.collection("publicProfiles")
                    .whereEqualTo("publicProfile", true)
                    .limit(200)
                    .get(Source.SERVER)
                    .await()
                    .toObjects(PublicBirdProfile::class.java)

                val conflict = existingProfiles.any {
                    it.usernameLower == usernameLower && it.userId != uid
                }
                if (conflict) {
                    throw IllegalStateException("Dieser Benutzername ist bereits vergeben.")
                }

                val userRef = db.collection("users").document(uid)
                val publicRef = db.collection("publicProfiles").document(uid)
                val userSnap = userRef.get(Source.SERVER).await()
                val publicSnap = publicRef.get(Source.SERVER).await()

                val safeEmail = email.take(160)
                val safeAvatarId = avatarId.ifBlank { "kingfisher" }.take(40)

                if (!userSnap.exists()) {
                    val userPayload = mutableMapOf<String, Any>(
                        "userId" to uid,
                        "username" to username,
                        "usernameLower" to usernameLower,
                        "email" to safeEmail,
                        "avatarId" to safeAvatarId,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (avatarBase64 != null) {
                        userPayload["avatarBase64"] = avatarBase64
                    }
                    userRef.set(userPayload).await()
                } else {
                    val userUpdate = mutableMapOf<String, Any?>(
                        "username" to username,
                        "usernameLower" to usernameLower,
                        "email" to safeEmail,
                        "avatarId" to safeAvatarId,
                        "avatarBase64" to (avatarBase64 ?: FieldValue.delete()),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    userRef.update(userUpdate).await()
                }

                if (!publicSnap.exists()) {
                    val progressList = birdDao.getUserProgressOnce(uid)
                    val statsMap = buildStatsPayloadFromLocal(progressList)
                    val weekKey = PeriodKeys.currentWeekKey()
                    val monthKey = PeriodKeys.currentMonthKey()
                    val yearKey = PeriodKeys.currentYearKey()

                    val publicPayload = mutableMapOf<String, Any>(
                        "userId" to uid,
                        "username" to username,
                        "usernameLower" to usernameLower,
                        "avatarId" to safeAvatarId,
                        "publicProfile" to true,
                        "weekKey" to weekKey,
                        "weekBirds" to statsMap.totalBirds,
                        "weekPoints" to statsMap.totalPoints,
                        "monthKey" to monthKey,
                        "monthBirds" to statsMap.totalBirds,
                        "monthPoints" to statsMap.totalPoints,
                        "yearKey" to yearKey,
                        "yearBirds" to statsMap.totalBirds,
                        "yearPoints" to statsMap.totalPoints,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    publicPayload.putAll(statsMap.toFirestoreMap())
                    if (avatarBase64 != null) {
                        publicPayload["avatarBase64"] = avatarBase64
                    }
                    publicRef.set(publicPayload).await()
                } else {
                    val publicUpdate = mutableMapOf<String, Any?>(
                        "username" to username,
                        "usernameLower" to usernameLower,
                        "avatarId" to safeAvatarId,
                        "avatarBase64" to (avatarBase64 ?: FieldValue.delete()),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    publicRef.update(publicUpdate).await()
                }
            }

            Result.success(Unit)
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            if (databaseId.isNotBlank()) {
                val restResult = saveProfileViaRest(
                    auth = auth,
                    databaseId = databaseId,
                    userId = userId,
                    email = email.take(160),
                    username = username,
                    usernameLower = usernameLower,
                    avatarId = avatarId.ifBlank { "kingfisher" }.take(40),
                    avatarBase64 = avatarBase64,
                    weekKey = PeriodKeys.currentWeekKey(),
                    monthKey = PeriodKeys.currentMonthKey(),
                    yearKey = PeriodKeys.currentYearKey()
                )
                if (restResult.isSuccess) return restResult
            }
            val timeoutErr = IllegalStateException(
                "Zeitüberschreitung beim Speichern des Profils. Bitte Internetverbindung prüfen."
            )
            handleFirestoreError(timeoutErr, OperationType.WRITE, "users/$userId")
            Result.failure(timeoutErr)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val isUnavailable = generateSequence(e as Throwable) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .any { it.code == FirebaseFirestoreException.Code.UNAVAILABLE }
            if (isUnavailable && databaseId.isNotBlank()) {
                val restResult = saveProfileViaRest(
                    auth = auth,
                    databaseId = databaseId,
                    userId = userId,
                    email = email.take(160),
                    username = username,
                    usernameLower = usernameLower,
                    avatarId = avatarId.ifBlank { "kingfisher" }.take(40),
                    avatarBase64 = avatarBase64,
                    weekKey = PeriodKeys.currentWeekKey(),
                    monthKey = PeriodKeys.currentMonthKey(),
                    yearKey = PeriodKeys.currentYearKey()
                )
                if (restResult.isSuccess) return restResult
            }
            handleFirestoreError(e, OperationType.WRITE, "users/$userId")
            Result.failure(e)
        }
    }

    suspend fun syncProgressFromCloud(userId: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Nicht autorisiert." }
            val path = "users/$userId/speciesProgress"
            val cloudDocs = db.collection("users").document(userId)
                .collection("speciesProgress")
                .get()
                .await()
                .toObjects(SpeciesProgressDoc::class.java)

            if (cloudDocs.isNotEmpty()) {
                val localMap = birdDao.getUserProgressOnce(userId).associateBy { it.speciesId }
                val merged = cloudDocs.map { doc ->
                    val local = localMap[doc.speciesId]
                    val mergedCount = maxOf(local?.count ?: 0, doc.count.toInt())
                    val createdMs = doc.createdAt?.toDate()?.time ?: local?.firstDiscoveredAt ?: System.currentTimeMillis()
                    UserSpeciesProgressEntity(
                        userId = userId,
                        speciesId = doc.speciesId,
                        rarity = doc.rarity.toInt().coerceIn(1, 5),
                        count = mergedCount.coerceAtLeast(1),
                        discovered = true,
                        firstDiscoveredAt = createdMs,
                        updatedAt = System.currentTimeMillis()
                    )
                }
                birdDao.upsertAllProgress(merged)
            }
            syncPendingSightings(userId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "users/$userId/speciesProgress")
            Result.failure(e)
        }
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
            val uid = requireUserId()
            check(uid == userId) { "Sitzungs-UID stimmt nicht überein." }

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

            val sightingId = UUID.randomUUID().toString()
            val pending = PendingSightingEntity(
                sightingId = sightingId,
                userId = userId,
                speciesId = species.id,
                germanName = species.germanName.take(80),
                rarity = species.rarity,
                count = count,
                pointsEarned = pointsEarned,
                source = source.value,
                weekKey = PeriodKeys.currentWeekKey(),
                monthKey = PeriodKeys.currentMonthKey(),
                yearKey = PeriodKeys.currentYearKey(),
                createdAtMillis = now,
                synced = false
            )
            birdDao.insertPendingSighting(pending)

            val syncOutcome = syncPendingSightings(userId)
            Result.success(
                SightingResult(
                    species = species,
                    addedCount = count,
                    newTotalForSpecies = newTotal,
                    pointsEarned = pointsEarned,
                    isFirstDiscovery = isFirstDiscovery,
                    syncedToCloud = syncOutcome.isSuccess
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to record sighting", e)
            Result.failure(e)
        }
    }

    suspend fun syncPendingSightings(userId: String): Result<Int> = syncMutex.withLock {
        var currentPath = "users/$userId/sightings"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Nicht autorisiert." }
            val pendingList = birdDao.getPendingSightings(userId)
            if (pendingList.isEmpty()) return Result.success(0)

            val publicRef = db.collection("publicProfiles").document(userId)
            val publicSnap = publicRef.get().await()
            val currentPublic = publicSnap.toObject(PublicBirdProfile::class.java)

            var weekBirds = currentPublic?.activeWeekBirds() ?: 0
            var weekPoints = currentPublic?.activeWeekPoints() ?: 0L
            var monthBirds = currentPublic?.activeMonthBirds() ?: 0
            var monthPoints = currentPublic?.activeMonthPoints() ?: 0L
            var yearBirds = currentPublic?.activeYearBirds() ?: 0
            var yearPoints = currentPublic?.activeYearPoints() ?: 0L

            val activeWeek = PeriodKeys.currentWeekKey()
            val activeMonth = PeriodKeys.currentMonthKey()
            val activeYear = PeriodKeys.currentYearKey()

            var syncedCount = 0
            for (item in pendingList) {
                val sightingRef = db.collection("users").document(userId)
                    .collection("sightings").document(item.sightingId)
                currentPath = sightingRef.path

                val sightingPayload = mapOf(
                    "userId" to userId,
                    "speciesId" to item.speciesId,
                    "germanName" to item.germanName,
                    "rarity" to item.rarity,
                    "count" to item.count,
                    "pointsEarned" to item.pointsEarned,
                    "source" to item.source,
                    "weekKey" to item.weekKey,
                    "monthKey" to item.monthKey,
                    "yearKey" to item.yearKey,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                sightingRef.set(sightingPayload).await()

                val progressRef = db.collection("users").document(userId)
                    .collection("speciesProgress").document(item.speciesId)
                currentPath = progressRef.path
                val localSpeciesProgress = birdDao.getProgressForSpecies(userId, item.speciesId)
                val targetCount = localSpeciesProgress?.count ?: item.count

                val progressSnap = progressRef.get().await()
                if (!progressSnap.exists()) {
                    progressRef.set(
                        mapOf(
                            "userId" to userId,
                            "speciesId" to item.speciesId,
                            "rarity" to item.rarity,
                            "count" to targetCount,
                            "discovered" to true,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    val cloudCount = (progressSnap.getLong("count") ?: 0L).toInt()
                    progressRef.update(
                        mapOf(
                            "count" to maxOf(cloudCount, targetCount),
                            "discovered" to true,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }

                if (item.weekKey == activeWeek) {
                    weekBirds += item.count
                    weekPoints += item.pointsEarned
                }
                if (item.monthKey == activeMonth) {
                    monthBirds += item.count
                    monthPoints += item.pointsEarned
                }
                if (item.yearKey == activeYear) {
                    yearBirds += item.count
                    yearPoints += item.pointsEarned
                }

                birdDao.markSightingSynced(item.sightingId)
                syncedCount++
            }

            if (publicSnap.exists()) {
                currentPath = publicRef.path
                val allLocalProgress = birdDao.getUserProgressOnce(userId)
                val statsMap = buildStatsPayloadFromLocal(allLocalProgress)
                val statsUpdate = mutableMapOf<String, Any>(
                    "weekKey" to activeWeek,
                    "weekBirds" to weekBirds,
                    "weekPoints" to weekPoints,
                    "monthKey" to activeMonth,
                    "monthBirds" to monthBirds,
                    "monthPoints" to monthPoints,
                    "yearKey" to activeYear,
                    "yearBirds" to yearBirds,
                    "yearPoints" to yearPoints,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                statsUpdate.putAll(statsMap.toFirestoreMap())
                publicRef.update(statsUpdate).await()
            }

            Result.success(syncedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun addFriend(userId: String, friend: PublicBirdProfile): Result<Unit> {
        val docPath = "users/$userId/friends/${friend.userId}"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Nicht autorisiert." }
            require(friend.userId != uid) { "Du kannst dich nicht selbst als Freund hinzufügen." }
            db.collection("users").document(uid)
                .collection("friends").document(friend.userId)
                .set(
                    mapOf(
                        "userId" to uid,
                        "friendUid" to friend.userId,
                        "friendUsername" to friend.username,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun removeFriend(userId: String, friendUid: String): Result<Unit> {
        val docPath = "users/$userId/friends/$friendUid"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Nicht autorisiert." }
            db.collection("users").document(uid)
                .collection("friends").document(friendUid)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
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
    ) {
        fun toFirestoreMap(): Map<String, Any> = mapOf(
            "totalBirds" to totalBirds,
            "totalSpecies" to totalSpecies,
            "totalPoints" to totalPoints,
            "rarity1Species" to r1Species,
            "rarity2Species" to r2Species,
            "rarity3Species" to r3Species,
            "rarity4Species" to r4Species,
            "rarity5Species" to r5Species,
            "rarity1Birds" to r1Birds,
            "rarity2Birds" to r2Birds,
            "rarity3Birds" to r3Birds,
            "rarity4Birds" to r4Birds,
            "rarity5Birds" to r5Birds
        )
    }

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
        private const val CACHE_FETCH_TIMEOUT_MS = 1_500L
        private const val CLOUD_FETCH_TIMEOUT_MS = 6_000L
    }
}
