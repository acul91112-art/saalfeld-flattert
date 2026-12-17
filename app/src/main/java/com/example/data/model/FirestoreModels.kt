package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import java.util.Calendar
import java.util.Locale

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val docId: String = "",
    val userId: String = "",
    val username: String = "",
    val usernameLower: String = "",
    val email: String = "",
    val avatarId: String = "kingfisher",
    val avatarBase64: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PublicBirdProfile(
    @DocumentId val docId: String = "",
    val userId: String = "",
    val username: String = "",
    val usernameLower: String = "",
    val avatarId: String = "kingfisher",
    val avatarBase64: String? = null,
    val publicProfile: Boolean = true,
    val totalBirds: Long = 0L,
    val totalSpecies: Long = 0L,
    val totalPoints: Long = 0L,
    val totalXp: Long = 0L,
    val rarity1Species: Long = 0L,
    val rarity2Species: Long = 0L,
    val rarity3Species: Long = 0L,
    val rarity4Species: Long = 0L,
    val rarity5Species: Long = 0L,
    val rarity1Birds: Long = 0L,
    val rarity2Birds: Long = 0L,
    val rarity3Birds: Long = 0L,
    val rarity4Birds: Long = 0L,
    val rarity5Birds: Long = 0L,
    val weekKey: String = "",
    val weekBirds: Long = 0L,
    val weekPoints: Long = 0L,
    val monthKey: String = "",
    val monthBirds: Long = 0L,
    val monthPoints: Long = 0L,
    val yearKey: String = "",
    val yearBirds: Long = 0L,
    val yearPoints: Long = 0L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun speciesCountForRarity(rarity: Int): Int = when (rarity) {
        1 -> rarity1Species.toInt()
        2 -> rarity2Species.toInt()
        3 -> rarity3Species.toInt()
        4 -> rarity4Species.toInt()
        5 -> rarity5Species.toInt()
        else -> 0
    }

    fun birdsCountForRarity(rarity: Int): Int = when (rarity) {
        1 -> rarity1Birds.toInt()
        2 -> rarity2Birds.toInt()
        3 -> rarity3Birds.toInt()
        4 -> rarity4Birds.toInt()
        5 -> rarity5Birds.toInt()
        else -> 0
    }

    fun activeWeekBirds(currentWeek: String = PeriodKeys.currentWeekKey()): Int =
        if (weekKey == currentWeek) weekBirds.toInt() else 0

    fun activeWeekPoints(currentWeek: String = PeriodKeys.currentWeekKey()): Long =
        if (weekKey == currentWeek) weekPoints else 0L

    fun activeMonthBirds(currentMonth: String = PeriodKeys.currentMonthKey()): Int =
        if (monthKey == currentMonth) monthBirds.toInt() else 0

    fun activeMonthPoints(currentMonth: String = PeriodKeys.currentMonthKey()): Long =
        if (monthKey == currentMonth) monthPoints else 0L

    fun activeYearBirds(currentYear: String = PeriodKeys.currentYearKey()): Int =
        if (yearKey == currentYear) yearBirds.toInt() else 0

    val effectiveXp: Long
        get() = if (totalXp > 0L) totalXp else totalPoints

    fun activeYearPoints(currentYear: String = PeriodKeys.currentYearKey()): Long =
        if (yearKey == currentYear) yearPoints else 0L
}

@Keep
@IgnoreExtraProperties
data class SpeciesProgressDoc(
    @DocumentId val docId: String = "",
    val userId: String = "",
    val speciesId: String = "",
    val rarity: Long = 1L,
    val count: Long = 0L,
    val discovered: Boolean = true,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FriendLinkDoc(
    @DocumentId val docId: String = "",
    val userId: String = "",
    val friendUid: String = "",
    val friendUsername: String = "",
    val createdAt: Timestamp? = null
)

data class PersonalStats(
    val totalBirds: Int = 0,
    val discoveredSpecies: Int = 0,
    val totalPoints: Long = 0L,
    val speciesByRarity: Map<Int, Int> = (1..5).associateWith { 0 },
    val birdsByRarity: Map<Int, Int> = (1..5).associateWith { 0 },
    val pendingSyncCount: Int = 0
)

enum class BirdAvatarPreset(val id: String, val label: String) {
    KINGFISHER("kingfisher", "Eisvogel"),
    ROBIN("robin", "Rotkehlchen"),
    EAGLE("eagle", "Seeadler"),
    OWL("owl", "Uhu"),
    BLACKBIRD("blackbird", "Amsel"),
    STORK("stork", "Schwarzstorch");

    companion object {
        fun fromId(id: String): BirdAvatarPreset =
            entries.firstOrNull { it.id == id } ?: KINGFISHER
    }
}

object PeriodKeys {
    fun currentWeekKey(): String {
        val cal = Calendar.getInstance(Locale.GERMANY).apply {
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
        }
        val weekYear = cal.weekYear
        val week = cal.get(Calendar.WEEK_OF_YEAR)
        return String.format(Locale.US, "%04d-W%02d", weekYear, week)
    }

    fun currentMonthKey(): String {
        val cal = Calendar.getInstance(Locale.GERMANY)
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        return String.format(Locale.US, "%04d-%02d", year, month)
    }

    fun currentYearKey(): String {
        val cal = Calendar.getInstance(Locale.GERMANY)
        return String.format(Locale.US, "%04d", cal.get(Calendar.YEAR))
    }
}
