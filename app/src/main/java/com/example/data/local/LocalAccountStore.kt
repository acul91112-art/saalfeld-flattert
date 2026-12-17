package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import com.example.data.model.BirdSpecies
import com.example.data.model.FriendLinkDoc
import com.example.data.model.PeriodKeys
import com.example.data.model.PublicBirdProfile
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

data class SpeciesProgressRecord(
    val speciesId: String,
    val rarity: Int,
    val count: Int,
    val discovered: Boolean,
    val firstDiscoveredAt: Long,
    val updatedAt: Long
)

data class SightingProgressOutcome(
    val newTotalForSpecies: Int,
    val pointsEarned: Long,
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

    init {
        loadFromPrefs()
    }

    fun observeUserProgress(userId: String): Flow<Map<String, SpeciesProgressRecord>> {
        return progressByUser.map { it[userId].orEmpty() }
    }

    fun getUserProgressSnapshot(userId: String): Map<String, SpeciesProgressRecord> {
        return _progressByUser.value[userId].orEmpty()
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

    fun recordSighting(
        userId: String,
        species: BirdSpecies,
        count: Int
    ): SightingProgressOutcome {
        val now = System.currentTimeMillis()
        synchronized(lock) {
            val currentMap = _progressByUser.value.toMutableMap()
            val userMap = currentMap[userId].orEmpty().toMutableMap()
            val existing = userMap[species.id]
            val isFirstDiscovery = existing == null || !existing.discovered
            val newTotal = (existing?.count ?: 0) + count
            val pointsEarned = count.toLong() * species.pointsPerBird +
                if (isFirstDiscovery) species.firstDiscoveryBonus.toLong() else 0L

            userMap[species.id] = SpeciesProgressRecord(
                speciesId = species.id,
                rarity = species.rarity,
                count = newTotal,
                discovered = true,
                firstDiscoveredAt = existing?.firstDiscoveredAt ?: now,
                updatedAt = now
            )
            currentMap[userId] = userMap
            _progressByUser.value = currentMap

            recomputeStatsLocked(
                userId = userId,
                progressList = userMap.values.toList(),
                addedBirds = count,
                addedPoints = pointsEarned
            )
            saveToPrefsLocked()
            return SightingProgressOutcome(
                newTotalForSpecies = newTotal,
                pointsEarned = pointsEarned,
                isFirstDiscovery = isFirstDiscovery
            )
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
            val progressList = _progressByUser.value[userId].orEmpty().values.toList()
            recomputeStatsLocked(
                userId = userId,
                progressList = progressList,
                addedBirds = 0,
                addedPoints = 0L
            )
            saveToPrefsLocked()
        }
    }

    private fun recomputeStatsLocked(
        userId: String,
        progressList: List<SpeciesProgressRecord>,
        addedBirds: Int,
        addedPoints: Long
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

        val weekKey = PeriodKeys.currentWeekKey()
        val monthKey = PeriodKeys.currentMonthKey()
        val yearKey = PeriodKeys.currentYearKey()

        val acc = _accounts.value.firstOrNull { it.userId == userId } ?: return
        ensurePublicProfileExistsLocked(acc)
        _publicProfiles.value = _publicProfiles.value.map { profile ->
            if (profile.userId != userId) {
                profile
            } else {
                val baseWeekBirds = if (profile.weekKey == weekKey) profile.weekBirds else 0L
                val baseWeekPoints = if (profile.weekKey == weekKey) profile.weekPoints else 0L
                val baseMonthBirds = if (profile.monthKey == monthKey) profile.monthBirds else 0L
                val baseMonthPoints = if (profile.monthKey == monthKey) profile.monthPoints else 0L
                val baseYearBirds = if (profile.yearKey == yearKey) profile.yearBirds else 0L
                val baseYearPoints = if (profile.yearKey == yearKey) profile.yearPoints else 0L

                val nextWeekBirds = maxOf(
                    baseWeekBirds + addedBirds,
                    if (totalBirds > 0 && baseWeekBirds == 0L && addedBirds == 0) totalBirds.toLong() else 0L
                )
                val nextWeekPoints = maxOf(
                    baseWeekPoints + addedPoints,
                    if (totalPoints > 0L && baseWeekPoints == 0L && addedPoints == 0L) totalPoints else 0L
                )
                val nextMonthBirds = maxOf(
                    baseMonthBirds + addedBirds,
                    if (totalBirds > 0 && baseMonthBirds == 0L && addedBirds == 0) totalBirds.toLong() else 0L
                )
                val nextMonthPoints = maxOf(
                    baseMonthPoints + addedPoints,
                    if (totalPoints > 0L && baseMonthPoints == 0L && addedPoints == 0L) totalPoints else 0L
                )
                val nextYearBirds = maxOf(
                    baseYearBirds + addedBirds,
                    if (totalBirds > 0 && baseYearBirds == 0L && addedBirds == 0) totalBirds.toLong() else 0L
                )
                val nextYearPoints = maxOf(
                    baseYearPoints + addedPoints,
                    if (totalPoints > 0L && baseYearPoints == 0L && addedPoints == 0L) totalPoints else 0L
                )

                profile.copy(
                    totalBirds = totalBirds.toLong(),
                    totalSpecies = totalSpecies.toLong(),
                    totalPoints = totalPoints,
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
            val currentMap = _friendsByOwner.value.toMutableMap()
            val list = currentMap[userId].orEmpty().toMutableList()
            if (list.none { it.friendUid == target.userId }) {
                list.add(
                    FriendLinkDoc(
                        docId = target.userId,
                        userId = userId,
                        friendUid = target.userId,
                        friendUsername = target.username
                    )
                )
            }
            currentMap[userId] = list
            _friendsByOwner.value = currentMap
            saveToPrefsLocked()
        }
        return Result.success(Unit)
    }

    fun removeFriend(userId: String, friendUid: String): Result<Unit> {
        synchronized(lock) {
            val currentMap = _friendsByOwner.value.toMutableMap()
            val list = currentMap[userId].orEmpty().filterNot { it.friendUid == friendUid }
            currentMap[userId] = list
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

            _accounts.value = loadedAccounts
            _publicProfiles.value = loadedProfiles
            _friendsByOwner.value = loadedFriends
            _progressByUser.value = loadedProgress
            _activeUserId.value = active?.takeIf { uid -> loadedAccounts.any { it.userId == uid } }
        } catch (_: Exception) {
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

        val root = JSONObject().apply {
            put("activeUserId", _activeUserId.value ?: "")
            put("accounts", accArr)
            put("publicProfiles", profArr)
            put("friendsByOwner", friendsObj)
            put("progressByUser", progressObj)
        }

        prefs.edit().putString(KEY_STATE_JSON, root.toString()).apply()
    }

    companion object {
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
