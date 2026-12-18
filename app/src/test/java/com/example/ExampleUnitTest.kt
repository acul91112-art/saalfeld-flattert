package com.example

import com.example.data.model.BirdKnowledgeBase
import com.example.data.model.BirdSpecies
import com.example.data.model.LevelSystem
import com.example.data.model.ThuringiaGeo
import com.example.data.model.TimeWindows
import com.example.ui.components.MapProjection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Locale

class ExampleUnitTest {

    @Test
    fun rareBirdsAndPhotosAwardHigherXp() {
        val commonNoPhoto = LevelSystem.xpForSighting(
            rarity = 1,
            count = 1,
            isFirstDiscovery = false,
            hasPhoto = false
        )
        val rareNoPhoto = LevelSystem.xpForSighting(
            rarity = 5,
            count = 1,
            isFirstDiscovery = false,
            hasPhoto = false
        )
        val rareFirstWithPhoto = LevelSystem.xpForSighting(
            rarity = 5,
            count = 1,
            isFirstDiscovery = true,
            hasPhoto = true
        )

        assertTrue(rareNoPhoto > commonNoPhoto)
        assertTrue(rareFirstWithPhoto > rareNoPhoto)
        assertEquals(15L, commonNoPhoto)
        assertEquals(220L, rareNoPhoto)
        assertEquals(220L + 375L + 25L, rareFirstWithPhoto)
    }

    @Test
    fun levelProgressAdvancesAndCapsAtMaxTier() {
        val start = LevelSystem.computeProgress(0L)
        assertEquals(1, start.level)
        assertEquals("Spatzenfreund", start.title)
        assertEquals(150L, start.xpToNextLevel)

        val mid = LevelSystem.computeProgress(300L)
        assertEquals(2, mid.level)
        assertEquals("Waldläufer", mid.title)
        assertEquals(0.5f, mid.progressFraction, 0.01f)
        assertEquals(150L, mid.xpToNextLevel)

        val max = LevelSystem.computeProgress(20_000L)
        assertEquals(10, max.level)
        assertEquals("Goldadler-Chronist", max.title)
        assertEquals(1.0f, max.progressFraction, 0.001f)
        assertEquals(0L, max.xpToNextLevel)
    }

    @Test
    fun badgesAndChallengesTrackMilestones() {
        val badges = LevelSystem.computeBadges(
            discoveredSpeciesCount = 16,
            totalBirdsCount = 120,
            rareSpeciesCount = 3,
            photoCount = 5,
            mappedSightingCount = 5,
            friendsCount = 2
        )
        assertTrue(badges.first { it.id == "first_discovery" }.unlocked)
        assertTrue(badges.first { it.id == "species_15" }.unlocked)
        assertFalse(badges.first { it.id == "species_50" }.unlocked)
        assertTrue(badges.first { it.id == "birds_100" }.unlocked)
        assertTrue(badges.first { it.id == "rare_finder" }.unlocked)
        assertTrue(badges.first { it.id == "photo_chronicler" }.unlocked)
        assertTrue(badges.first { it.id == "saale_cartographer" }.unlocked)
        assertTrue(badges.first { it.id == "friend_circle" }.unlocked)

        val challenges = LevelSystem.computeChallenges(
            todayBirds = 6,
            weekBirds = 15,
            weekWithFriendsBirds = 42,
            rareDiscoveries = 1,
            photosSaved = 3
        )
        assertTrue(challenges.first { it.id == "daily_walk" }.completed)
        assertTrue(challenges.first { it.id == "shared_saale_week" }.completed)
        assertFalse(challenges.first { it.id == "rare_spotting" }.completed)
        assertTrue(challenges.first { it.id == "album_curator" }.completed)
    }

    @Test
    fun birdKnowledgeBaseReturnsSpecificAndFallbackDetails() {
        val kingfisher = BirdSpecies(
            id = "alcedo_atthis",
            germanName = "Eisvogel",
            scientificName = "Alcedo atthis",
            family = "Eisvögel",
            rarity = 3,
            habitat = "Flüsse und Bäche"
        )
        val specific = BirdKnowledgeBase.detailsFor(kingfisher)
        assertTrue(specific.description.contains("Saale"))
        assertTrue(specific.facts.size >= 3)

        val woodPigeon = BirdSpecies(
            id = "columba_palumbus",
            germanName = "Ringeltaube",
            scientificName = "Columba palumbus",
            family = "Tauben",
            rarity = 1,
            habitat = "Wälder, Parks und Gärten"
        )
        val fallback = BirdKnowledgeBase.detailsFor(woodPigeon)
        assertTrue(fallback.description.contains("Ringeltaube"))
        assertTrue(fallback.facts.isNotEmpty())
        assertTrue(fallback.sizeCm.isNotBlank())
    }

    @Test
    fun timeWindowsAndMapProjectionWorkConsistently() {
        val fixedNow = Calendar.getInstance(Locale.GERMANY).apply {
            set(2026, Calendar.MAY, 14, 15, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val earlierSameDay = fixedNow - 3 * 3600_000L
        val twoDaysEarlierSameWeek = fixedNow - 2 * 24 * 3600_000L
        val threeWeeksEarlier = fixedNow - 21 * 24 * 3600_000L

        assertTrue(TimeWindows.isToday(earlierSameDay, fixedNow))
        assertTrue(TimeWindows.isThisWeek(twoDaysEarlierSameWeek, fixedNow))
        assertFalse(TimeWindows.isToday(twoDaysEarlierSameWeek, fixedNow))
        assertFalse(TimeWindows.isThisWeek(threeWeeksEarlier, fixedNow))
        assertFalse(TimeWindows.isThisMonth(threeWeeksEarlier, fixedNow))
        assertTrue(TimeWindows.isThisYear(threeWeeksEarlier, fixedNow))

        val previousYear = Calendar.getInstance(Locale.GERMANY).apply {
            set(2025, Calendar.DECEMBER, 31, 23, 59, 0)
        }.timeInMillis
        assertFalse(TimeWindows.isThisYear(previousYear, fixedNow))

        val label = ThuringiaGeo.nearestLandmarkLabel(50.6486, 11.3638)
        assertTrue(label.contains("Saalfeld"))

        val (nx, ny) = MapProjection.latLonToNormalized(50.6486, 11.3638)
        val (lat, lon) = MapProjection.normalizedToLatLon(nx, ny)
        assertEquals(50.6486, lat, 0.01)
        assertEquals(11.3638, lon, 0.01)
    }

    @Test
    fun publicProfileEffectiveXpAndPeriodKeysBehaveConsistently() {
        val currentWeek = com.example.data.model.PeriodKeys.currentWeekKey()
        val currentMonth = com.example.data.model.PeriodKeys.currentMonthKey()
        val currentYear = com.example.data.model.PeriodKeys.currentYearKey()

        val withXp = com.example.data.model.PublicBirdProfile(
            userId = "u1",
            username = "Beobachter",
            totalPoints = 400L,
            totalXp = 625L,
            weekKey = currentWeek,
            weekBirds = 7L,
            weekPoints = 180L,
            monthKey = currentMonth,
            monthBirds = 14L,
            monthPoints = 320L,
            yearKey = currentYear,
            yearBirds = 22L,
            yearPoints = 400L
        )
        assertEquals(625L, withXp.effectiveXp)
        assertEquals(7, withXp.activeWeekBirds(currentWeek))
        assertEquals(14, withXp.activeMonthBirds(currentMonth))
        assertEquals(22, withXp.activeYearBirds(currentYear))
        assertEquals(0, withXp.activeWeekBirds("2020-W01"))
        assertEquals(0, withXp.activeMonthBirds("2020-01"))
        assertEquals(0, withXp.activeYearBirds("2020"))

        val legacyWithoutXp = withXp.copy(totalXp = 0L)
        assertEquals(400L, legacyWithoutXp.effectiveXp)
    }

    @Test
    fun rarityScoringScalesStrictlyAcrossAllFiveTiers() {
        val speciesByTier = (1..5).map { rarity ->
            BirdSpecies(
                id = "sp_$rarity",
                germanName = "Vogel $rarity",
                scientificName = "Avis $rarity",
                family = "Finken",
                rarity = rarity,
                habitat = "Thüringer Wald"
            )
        }
        for (i in 0 until speciesByTier.lastIndex) {
            assertTrue(speciesByTier[i + 1].pointsPerBird > speciesByTier[i].pointsPerBird)
            assertTrue(speciesByTier[i + 1].firstDiscoveryBonus > speciesByTier[i].firstDiscoveryBonus)
        }
        val details = BirdKnowledgeBase.detailsFor(speciesByTier.first())
        assertTrue(details.description.contains("Finken"))
        assertTrue(details.facts.size >= 3)
    }

    @Test
    fun matchesBirdQuerySupportsGermanUmlautsAndMultiTokenQueries() {
        val blackcap = BirdSpecies(
            id = "sylvia_atricapilla",
            germanName = "Mönchsgrasmücke",
            scientificName = "Sylvia atricapilla",
            family = "Grasmückenartige",
            rarity = 1,
            habitat = "Laubwälder und Gärten"
        )
        val whiteStork = BirdSpecies(
            id = "ciconia_ciconia",
            germanName = "Weißstorch",
            scientificName = "Ciconia ciconia",
            family = "Störche",
            rarity = 3,
            habitat = "Feuchtwiesen und Auen"
        )

        assertTrue(com.example.ui.viewmodel.matchesBirdQuery(blackcap, "Mönchsgrasmücke"))
        assertTrue(com.example.ui.viewmodel.matchesBirdQuery(blackcap, "moenchs"))
        assertTrue(com.example.ui.viewmodel.matchesBirdQuery(blackcap, "monchs"))
        assertTrue(com.example.ui.viewmodel.matchesBirdQuery(blackcap, "grasmuecke"))
        assertTrue(com.example.ui.viewmodel.matchesBirdQuery(blackcap, "grasmucke"))
        assertTrue(com.example.ui.viewmodel.matchesBirdQuery(blackcap, "sylvia wald"))
        assertTrue(com.example.ui.viewmodel.matchesBirdQuery(blackcap, "   "))
        assertFalse(com.example.ui.viewmodel.matchesBirdQuery(blackcap, "eisvogel"))

        assertTrue(com.example.ui.viewmodel.matchesBirdQuery(whiteStork, "weissstorch"))
        assertTrue(com.example.ui.viewmodel.matchesBirdQuery(whiteStork, "stoerche"))
        assertTrue(com.example.ui.viewmodel.matchesBirdQuery(whiteStork, "feuchtwiesen"))
    }

    @Test
    fun rankBirdsByQueryPlacesTurmfalkeFirstForTurmFalke() {
        val baumfalke = BirdSpecies("falco_subbuteo", "Baumfalke", "Falco subbuteo", "Falken", 2, "Wälder")
        val wanderfalke = BirdSpecies("falco_peregrinus", "Wanderfalke", "Falco peregrinus", "Falken", 3, "Felsen")
        val rotfussfalke = BirdSpecies("falco_vespertinus", "Rotfußfalke", "Falco vespertinus", "Falken", 5, "Felder")
        val sakerfalke = BirdSpecies("falco_cherrug", "Sakerfalke", "Falco cherrug", "Falken", 5, "Offenland")
        val turmfalke = BirdSpecies("falco_tinnunculus", "Turmfalke", "Falco tinnunculus", "Falken", 1, "Türme und Felder")
        val sturmmoewe = BirdSpecies("larus_canus", "Sturmmöwe", "Larus canus", "Möwen", 3, "Gewässer")

        val list = listOf(baumfalke, wanderfalke, rotfussfalke, sakerfalke, sturmmoewe, turmfalke)
        val ranked = com.example.ui.viewmodel.rankBirdsByQuery(list, "turm falke")

        assertEquals(1, ranked.size)
        assertEquals("Turmfalke", ranked.first().germanName)

        val rankedFalke = com.example.ui.viewmodel.rankBirdsByQuery(list, "falke")
        assertTrue(rankedFalke.size >= 5)
        assertFalse(rankedFalke.any { it.germanName == "Sturmmöwe" })

        val rankedExact = com.example.ui.viewmodel.rankBirdsByQuery(list, "rotfuss falke")
        assertEquals("Rotfußfalke", rankedExact.first().germanName)
    }

    @Test
    fun webMercatorProjectionRoundTripsSaalfeldCoordinates() {
        val lat = 50.6486
        val lon = 11.3638
        val zoom = 13
        val (wx, wy) = com.example.ui.components.WebMercatorProjection.latLonToWorldPixel(lat, lon, zoom)
        val (outLat, outLon) = com.example.ui.components.WebMercatorProjection.worldPixelToLatLon(wx, wy, zoom)
        assertEquals(lat, outLat, 1e-6)
        assertEquals(lon, outLon, 1e-6)

        val centerScreen = com.example.ui.components.WebMercatorProjection.latLonToScreen(
            lat, lon, lat, lon, zoom, 800f, 600f
        )
        assertEquals(400f, centerScreen.x, 0.5f)
        assertEquals(300f, centerScreen.y, 0.5f)
    }
}

