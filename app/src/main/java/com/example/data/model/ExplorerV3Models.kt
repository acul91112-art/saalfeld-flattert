package com.example.data.model

import java.util.Calendar
import java.util.Locale

data class SightingEntry(
    val id: String,
    val userId: String,
    val speciesId: String,
    val count: Int,
    val observedAtMillis: Long,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val locationLabel: String = "Saalfeld/Thüringen",
    val note: String = "",
    val source: SightingSource = SightingSource.REGISTER,
    val photoId: String? = null,
    val shareLocationWithFriends: Boolean = false
)

data class SavedBirdPhoto(
    val id: String,
    val userId: String,
    val speciesId: String?,
    val filePath: String,
    val capturedAtMillis: Long,
    val caption: String = "",
    val sightingId: String? = null
)

enum class FriendRequestStatus {
    PENDING,
    ACCEPTED,
    DECLINED
}

data class FriendRequestDoc(
    val id: String,
    val fromUserId: String,
    val fromUsername: String,
    val toUserId: String,
    val toUsername: String,
    val status: FriendRequestStatus,
    val createdAtMillis: Long
)

data class FriendActivityEntry(
    val id: String,
    val userId: String,
    val username: String,
    val avatarId: String,
    val avatarBase64: String?,
    val speciesId: String,
    val speciesName: String,
    val rarity: Int,
    val count: Int,
    val observedAtMillis: Long,
    val sharedLocationLabel: String?
)

data class BirdDetailsInfo(
    val description: String,
    val diet: String,
    val sizeCm: String,
    val wingspanCm: String,
    val facts: List<String>
)

data class LevelTier(
    val level: Int,
    val title: String,
    val minXp: Long
)

data class LevelProgress(
    val level: Int,
    val title: String,
    val currentXp: Long,
    val levelStartXp: Long,
    val nextLevelXp: Long?,
    val progressFraction: Float,
    val xpToNextLevel: Long
)

data class BadgeProgress(
    val id: String,
    val title: String,
    val description: String,
    val iconKey: String,
    val unlocked: Boolean,
    val currentValue: Int,
    val targetValue: Int
)

data class ChallengeProgress(
    val id: String,
    val title: String,
    val description: String,
    val isSharedWithFriends: Boolean,
    val currentValue: Int,
    val targetValue: Int,
    val rewardXp: Long
) {
    val completed: Boolean get() = currentValue >= targetValue
    val fraction: Float get() = (currentValue.toFloat() / targetValue.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
}

data class MapLandmark(
    val name: String,
    val lat: Double,
    val lon: Double,
    val kind: String
)

object ThuringiaGeo {
    // Bounding box focused on Saalfeld / Saale-Orla / Thüringer Wald & Thüringen
    const val MIN_LAT = 50.45
    const val MAX_LAT = 51.05
    const val MIN_LON = 10.90
    const val MAX_LON = 11.78

    const val DEFAULT_LAT = 50.6486
    const val DEFAULT_LON = 11.3638

    val landmarks = listOf(
        MapLandmark("Saalfeld (Saale)", 50.6486, 11.3638, "town"),
        MapLandmark("Feengrotten & Wald", 50.6339, 11.3442, "forest"),
        MapLandmark("Rudolstadt", 50.7204, 11.3404, "town"),
        MapLandmark("Hohenwarte-Stausee", 50.6186, 11.4914, "water"),
        MapLandmark("Bad Blankenburg", 50.6805, 11.2735, "forest"),
        MapLandmark("Pößneck", 50.6956, 11.5955, "town"),
        MapLandmark("Jena (Saaletal)", 50.9271, 11.5892, "town"),
        MapLandmark("Ilmenau / Rennsteig", 50.6872, 10.9142, "forest")
    )

    fun nearestLandmarkLabel(lat: Double, lon: Double): String {
        val closest = landmarks.minByOrNull {
            val dLat = it.lat - lat
            val dLon = it.lon - lon
            dLat * dLat + dLon * dLon
        } ?: return "Saalfeld/Thüringen"
        val dLat = closest.lat - lat
        val dLon = closest.lon - lon
        val distSq = dLat * dLat + dLon * dLon
        return if (distSq < 0.003) "Nahe ${closest.name}" else "Thüringen (${String.format(Locale.US, "%.2f, %.2f", lat, lon)})"
    }
}

object LevelSystem {
    val tiers = listOf(
        LevelTier(1, "Spatzenfreund", 0L),
        LevelTier(2, "Waldläufer", 150L),
        LevelTier(3, "Saale-Beobachter", 450L),
        LevelTier(4, "Meisen-Kenner", 950L),
        LevelTier(5, "Eisvogel-Späher", 1_750L),
        LevelTier(6, "Rotmilan-Wächter", 2_900L),
        LevelTier(7, "Thüringen-Ornithologe", 4_500L),
        LevelTier(8, "Meister der Schwingen", 6_800L),
        LevelTier(9, "Saalfeld-Legende", 10_000L),
        LevelTier(10, "Goldadler-Chronist", 14_500L)
    )

    fun xpForSighting(rarity: Int, count: Int, isFirstDiscovery: Boolean, hasPhoto: Boolean): Long {
        val rarityMultiplier = when (rarity) {
            1 -> 15L
            2 -> 30L
            3 -> 60L
            4 -> 120L
            else -> 220L
        }
        val firstBonus = if (isFirstDiscovery) rarity * 75L else 0L
        val photoBonus = if (hasPhoto) 25L else 0L
        return count.toLong() * rarityMultiplier + firstBonus + photoBonus
    }

    fun computeProgress(totalXp: Long): LevelProgress {
        val currentIdx = tiers.indexOfLast { totalXp >= it.minXp }.coerceAtLeast(0)
        val currentTier = tiers[currentIdx]
        val nextTier = tiers.getOrNull(currentIdx + 1)
        val fraction = if (nextTier == null) {
            1f
        } else {
            val span = (nextTier.minXp - currentTier.minXp).coerceAtLeast(1L)
            ((totalXp - currentTier.minXp).toFloat() / span.toFloat()).coerceIn(0f, 1f)
        }
        val toNext = if (nextTier == null) 0L else (nextTier.minXp - totalXp).coerceAtLeast(0L)
        return LevelProgress(
            level = currentTier.level,
            title = currentTier.title,
            currentXp = totalXp,
            levelStartXp = currentTier.minXp,
            nextLevelXp = nextTier?.minXp,
            progressFraction = fraction,
            xpToNextLevel = toNext
        )
    }

    fun computeBadges(
        discoveredSpeciesCount: Int,
        totalBirdsCount: Int,
        rareSpeciesCount: Int,
        photoCount: Int,
        mappedSightingCount: Int,
        friendsCount: Int
    ): List<BadgeProgress> = listOf(
        BadgeProgress(
            id = "first_discovery",
            title = "Erster Flügelschlag",
            description = "Entdecke deine erste Thüringer Vogelart.",
            iconKey = "spark",
            unlocked = discoveredSpeciesCount >= 1,
            currentValue = discoveredSpeciesCount.coerceAtMost(1),
            targetValue = 1
        ),
        BadgeProgress(
            id = "species_15",
            title = "Artenkenner",
            description = "Entdecke 15 verschiedene Vogelarten.",
            iconKey = "book",
            unlocked = discoveredSpeciesCount >= 15,
            currentValue = discoveredSpeciesCount.coerceAtMost(15),
            targetValue = 15
        ),
        BadgeProgress(
            id = "species_50",
            title = "Thüringen-Atlas",
            description = "Entdecke 50 verschiedene Vogelarten.",
            iconKey = "trophy",
            unlocked = discoveredSpeciesCount >= 50,
            currentValue = discoveredSpeciesCount.coerceAtMost(50),
            targetValue = 50
        ),
        BadgeProgress(
            id = "birds_100",
            title = "Schwarmzähler",
            description = "Zähle insgesamt 100 einzelne Vögel.",
            iconKey = "pets",
            unlocked = totalBirdsCount >= 100,
            currentValue = totalBirdsCount.coerceAtMost(100),
            targetValue = 100
        ),
        BadgeProgress(
            id = "rare_finder",
            title = "Seltenheitsjäger",
            description = "Entdecke 3 Arten der Seltenheitsstufe 4 oder 5.",
            iconKey = "star",
            unlocked = rareSpeciesCount >= 3,
            currentValue = rareSpeciesCount.coerceAtMost(3),
            targetValue = 3
        ),
        BadgeProgress(
            id = "photo_chronicler",
            title = "Foto-Chronist",
            description = "Speichere 5 eigene Vogelfotos im Album.",
            iconKey = "camera",
            unlocked = photoCount >= 5,
            currentValue = photoCount.coerceAtMost(5),
            targetValue = 5
        ),
        BadgeProgress(
            id = "saale_cartographer",
            title = "Saale-Kartograf",
            description = "Trage 5 Beobachtungen mit Fundort auf der Karte ein.",
            iconKey = "map",
            unlocked = mappedSightingCount >= 5,
            currentValue = mappedSightingCount.coerceAtMost(5),
            targetValue = 5
        ),
        BadgeProgress(
            id = "friend_circle",
            title = "Vogelgruppe Saalfeld",
            description = "Verbinde dich mit mindestens 1 Freund.",
            iconKey = "group",
            unlocked = friendsCount >= 1,
            currentValue = friendsCount.coerceAtMost(1),
            targetValue = 1
        )
    )

    fun computeChallenges(
        todayBirds: Int,
        weekBirds: Int,
        weekWithFriendsBirds: Int,
        rareDiscoveries: Int,
        photosSaved: Int
    ): List<ChallengeProgress> = listOf(
        ChallengeProgress(
            id = "daily_walk",
            title = "Heutiger Waldspaziergang",
            description = "Zähle heute mindestens 5 Vögel in deiner Umgebung.",
            isSharedWithFriends = false,
            currentValue = todayBirds.coerceAtMost(5),
            targetValue = 5,
            rewardXp = 80L
        ),
        ChallengeProgress(
            id = "shared_saale_week",
            title = "Gemeinsame Saale-Woche",
            description = "Sammle gemeinsam mit deinen Freunden 40 Sichtungen in dieser Woche.",
            isSharedWithFriends = true,
            currentValue = weekWithFriendsBirds.coerceAtMost(40),
            targetValue = 40,
            rewardXp = 220L
        ),
        ChallengeProgress(
            id = "rare_spotting",
            title = "Spurensuche nach Raritäten",
            description = "Entdecke 2 Vogelarten ab Seltenheitsstufe 3.",
            isSharedWithFriends = false,
            currentValue = rareDiscoveries.coerceAtMost(2),
            targetValue = 2,
            rewardXp = 160L
        ),
        ChallengeProgress(
            id = "album_curator",
            title = "Naturfotograf",
            description = "Lege 3 eigene Vogelfotos im persönlichen Album ab.",
            isSharedWithFriends = false,
            currentValue = photosSaved.coerceAtMost(3),
            targetValue = 3,
            rewardXp = 120L
        )
    )
}

object TimeWindows {
    fun isToday(millis: Long, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val target = Calendar.getInstance(Locale.GERMANY).apply { timeInMillis = millis }
        val now = Calendar.getInstance(Locale.GERMANY).apply { timeInMillis = nowMillis }
        return target.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
            target.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR)
    }

    fun isThisWeek(millis: Long, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val target = Calendar.getInstance(Locale.GERMANY).apply {
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
            timeInMillis = millis
        }
        val now = Calendar.getInstance(Locale.GERMANY).apply {
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
            timeInMillis = nowMillis
        }
        return target.weekYear == now.weekYear &&
            target.get(Calendar.WEEK_OF_YEAR) == now.get(Calendar.WEEK_OF_YEAR)
    }

    fun isThisMonth(millis: Long, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val target = Calendar.getInstance(Locale.GERMANY).apply { timeInMillis = millis }
        val now = Calendar.getInstance(Locale.GERMANY).apply { timeInMillis = nowMillis }
        return target.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
            target.get(Calendar.MONTH) == now.get(Calendar.MONTH)
    }

    fun isThisYear(millis: Long, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val target = Calendar.getInstance(Locale.GERMANY).apply { timeInMillis = millis }
        val now = Calendar.getInstance(Locale.GERMANY).apply { timeInMillis = nowMillis }
        return target.get(Calendar.YEAR) == now.get(Calendar.YEAR)
    }
}

object BirdKnowledgeBase {
    private data class FamilyTraits(
        val diet: String,
        val sizeCm: String,
        val wingspanCm: String,
        val summary: String,
        val facts: List<String>
    )

    private val specificSpeciesDetails = mapOf(
        "turdus_merula" to BirdDetailsInfo(
            description = "Die Amsel gehört zu den bekanntesten Singvögeln in Saalfeld. Männchen tragen tiefschwarzes Gefieder mit leuchtend gelbem Schnabel, Weibchen sind warm braun gefärbt.",
            diet = "Regenwürmer, Insekten, Spinnen sowie Beeren und Fallobst im Herbst",
            sizeCm = "24 – 27 cm",
            wingspanCm = "34 – 38 cm",
            facts = listOf(
                "Amselmännchen beginnen oft schon vor Sonnenaufgang mit ihrem flötenden Reviergesang.",
                "In Städten und Gärten singen Amseln wegen der Straßenbeleuchtung meist etwas früher als im Wald.",
                "Durch intensives Lauschen am Boden orten sie Regenwürmer direkt unter der Grasnarbe."
            )
        ),
        "alcedo_atthis" to BirdDetailsInfo(
            description = "Der Eisvogel ist das schillernde Juwel der Saale. Mit seinem kobaltblauen Rücken und der rostorangefarbenen Unterseite blitzt er pfeilschnell dicht über das Wasser.",
            diet = "Kleine Fische (Elritzen, Stichlinge), Kaulquappen und Wasserinsekten",
            sizeCm = "16 – 17 cm",
            wingspanCm = "24 – 26 cm",
            facts = listOf(
                "Eisvögel graben bis zu einem Meter tiefe Bruthöhlen in sandige Steilufer der Saale.",
                "Bei seinen Sturzflügen ins Wasser schützt eine transparente Nickhaut die Augen.",
                "Sein Gefieder wirkt blau durch Lichtbrechung in der Federstruktur, nicht durch blauen Farbstoff."
            )
        ),
        "erithacus_rubecula" to BirdDetailsInfo(
            description = "Das zierliche Rotkehlchen fällt sofort durch seine leuchtend orangerote Kehle und die großen dunklen Augen auf. Es begleitet Spaziergänger oft neugierig im Unterholz.",
            diet = "Kleine Käfer, Larven, Spinnen und im Winter feine Sämereien und Beeren",
            sizeCm = "13 – 14 cm",
            wingspanCm = "20 – 22 cm",
            facts = listOf(
                "Sowohl Männchen als auch Weibchen singen im Winter zur Verteidigung ihres Nahrungsreviers.",
                "Auf dem Zug orientiert sich das Rotkehlchen mithilfe eines Magnetsinns im Auge.",
                "Seine zutrauliche Art rührt daher, dass es früher Wildschweinen bei der Bodensuche folgte."
            )
        ),
        "milvus_milvus" to BirdDetailsInfo(
            description = "Der Rotmilan ist ein eleganter Greifvogel mit charakteristisch tief gegabeltem Stoß. Thüringen trägt eine besondere weltweite Verantwortung für seinen Bestand.",
            diet = "Kleinsäuger, Regenwürmer, Insekten sowie Aas an Feldern und Wegen",
            sizeCm = "60 – 66 cm",
            wingspanCm = "175 – 195 cm",
            facts = listOf(
                "Mehr als die Hälfte des weltweiten Rotmilan-Bestands brütet in Deutschland, häufig im Thüringer Becken und um Saalfeld.",
                "Sein tief gegabelter Schwanz dient als präzises Steuerruder bei Thermikkreisen.",
                "Oft polstert der Rotmilan seinen Horst mit weißen Stoff- oder Papierfunden aus."
            )
        ),
        "cinclus_cinclus" to BirdDetailsInfo(
            description = "Die kompakte Wasseramsel mit schneeweißem Brustlatz bewohnt klare, schnell fließende Gebirgsbäche rund um das Thüringer Schiefergebirge.",
            diet = "Köcherfliegenlarven, Eintagsfliegenlarven und kleine Bachflohkrebse",
            sizeCm = "17 – 20 cm",
            wingspanCm = "25 – 30 cm",
            facts = listOf(
                "Als einziger heimischer Singvogel kann die Wasseramsel unter Wasser schwimmen und am Bachgrund laufen.",
                "Ihre stark ausgeprägte Bürzeldrüse macht das Gefieder vollständig wasserabweisend.",
                "Das kugelige Moosnest wird meist direkt über dem rauschenden Wasser unter Brücken gebaut."
            )
        )
    )

    private val familyTraitsMap = listOf(
        "Meisen" to FamilyTraits(
            diet = "Insekten, Raupen, Spinnen sowie fettreiche Samen und Nüsse im Winter",
            sizeCm = "11 – 15 cm",
            wingspanCm = "17 – 25 cm",
            summary = "Lebhafte, akrobatische Singvögel, die geschickt kopfüber an dünnen Zweigen nach Nahrung turnen.",
            facts = listOf(
                "Meisen ziehen ihre Jungen fast ausschließlich mit tausenden proteinreichen Raupen auf.",
                "Im Winter schließen sich verschiedene Meisenarten oft zu gemischten Trupps zusammen."
            )
        ),
        "Finken" to FamilyTraits(
            diet = "Knospen, Wildkräutersamen, Distelsamen und während der Brutzeit Insekten",
            sizeCm = "12 – 18 cm",
            wingspanCm = "21 – 32 cm",
            summary = "Kräftig gebaute Singvögel mit kegelförmigem Schnabel, der perfekt zum Knacken von Samen geeignet ist.",
            facts = listOf(
                "Der kräftige Kegelschnabel öffnet selbst harte Sonnenblumenkerne oder Buchennüsschen mühelos.",
                "Ihr wellenförmiger Flug ist aus großer Entfernung gut erkennbar."
            )
        ),
        "Spechte" to FamilyTraits(
            diet = "Holzbewohnende Käferlarven, Ameisen, Nüsse und Baumsäfte",
            sizeCm = "15 – 46 cm",
            wingspanCm = "26 – 75 cm",
            summary = "Geschickte Baumkletterer mit Stützschwanz und stoßdämpfendem Schädel zum Trommeln und Höhlenbau.",
            facts = listOf(
                "Die extrem lange Zunge umschlingt den Schädel und besitzt kleine Widerhaken zum Aufspießen von Larven.",
                "Alte Spechthöhlen bieten später Meisen, Kleibern und Eulen wichtigen Unterschlupf."
            )
        ),
        "Greifvögel" to FamilyTraits(
            diet = "Kleinsäuger, Vögel, Reptilien, Großinsekten oder Aas je nach Art",
            sizeCm = "35 – 90 cm",
            wingspanCm = "85 – 230 cm",
            summary = "Tagaktive Jäger mit scharfen Augen, gekrümmtem Hakenschnabel und kräftigen Fängen.",
            facts = listOf(
                "Die Sehschärfe von Greifvögeln übertrifft die des Menschen um ein Vielfaches.",
                "Viele Arten nutzen aufsteigende Warmluft (Thermik) für energiesparendes Kreisen."
            )
        ),
        "Falken" to FamilyTraits(
            diet = "Feldmäuse, Großinsekten oder kleine Singvögel aus der Luft",
            sizeCm = "29 – 50 cm",
            wingspanCm = "65 – 115 cm",
            summary = "Wendige Luftjäger mit schmalen, spitzen Flügeln und hervorragender Flugkontrolle.",
            facts = listOf(
                "Falken bauen keine eigenen Nester, sondern nutzen Felsnischen, Türme oder alte Krähennester.",
                "Der Rüttelflug ermöglicht das punktgenaue Fixieren einer Maus am Boden."
            )
        ),
        "Eulen" to FamilyTraits(
            diet = "Mäuse, Spitzmäuse, Großinsekten und kleinere Vögel in der Dämmerung",
            sizeCm = "19 – 72 cm",
            wingspanCm = "48 – 180 cm",
            summary = "Meist dämmerungs- und nachtaktive Jäger mit weichem Gefieder für völlig lautlosen Flug.",
            facts = listOf(
                "Asymmetrisch angeordnete Ohren ermöglichen Eulen ein dreidimensionales Richtungshören im Dunkeln.",
                "Der Gesichtsschleier bündelt leiseste Geräusche wie ein Parabolspiegel."
            )
        ),
        "Entenvögel" to FamilyTraits(
            diet = "Wasserpflanzen, Algen, Muscheln, Schnecken, Gräser und Wasserinsekten",
            sizeCm = "35 – 160 cm",
            wingspanCm = "60 – 235 cm",
            summary = "An das Leben auf Saale, Teichen und Talsperren angepasste Wasservögel mit Schwimmhäuten.",
            facts = listOf(
                "Feine Lamellen am Schnabelrand filtern Nahrungspartikel wie ein Sieb aus dem Wasser.",
                "Küken sind Nestflüchter und können bereits wenige Stunden nach dem Schlüpfen schwimmen."
            )
        ),
        "Drosseln" to FamilyTraits(
            diet = "Bodeninsekten, Schnecken, Regenwürmer sowie im Herbst Waldbeeren",
            sizeCm = "20 – 29 cm",
            wingspanCm = "33 – 47 cm",
            summary = "Melodische Sänger in Wäldern und Parks mit kräftigen Beinen für die Nahrungssuche am Boden.",
            facts = listOf(
                "Durch das Fressen von Beeren tragen Drosseln entscheidend zur Verbreitung von Wildsträuchern bei.",
                "Singdrosseln nutzen Steine als Amboss, um Schneckenhäuser aufzuklopfen."
            )
        ),
        "Rabenvögel" to FamilyTraits(
            diet = "Allesfresser: Insekten, Sämereien, Nüsse, Beeren und Aas",
            sizeCm = "32 – 65 cm",
            wingspanCm = "65 – 130 cm",
            summary = "Hochintelligente, soziale Vögel mit ausgeprägtem Lern- und Werkzeugverhalten.",
            facts = listOf(
                "Rabenvögel gehören zu den intelligentesten Tiergruppen überhaupt und erkennen sich teils im Spiegel.",
                "Eichelhäher legen tausende versteckte Eichelvorräte an und verjüngen so den Thüringer Wald."
            )
        ),
        "Reiher" to FamilyTraits(
            diet = "Fische, Amphibien, Großinsekten und gelegentlich Feldmäuse",
            sizeCm = "45 – 100 cm",
            wingspanCm = "80 – 195 cm",
            summary = "Langbeinige Schreitvögel an Flüssen und Teichen, die reglos auf Beute lauern.",
            facts = listOf(
                "Im Flug legen Reiher ihren langen Hals typischerweise S-förmig zurück.",
                "Spezielle Puderdunen helfen beim Entfernen von Fischschleim aus dem Gefieder."
            )
        )
    )

    fun detailsFor(species: BirdSpecies): BirdDetailsInfo {
        specificSpeciesDetails[species.id]?.let { return it }

        val traits = familyTraitsMap.firstOrNull { (key, _) ->
            species.family.contains(key, ignoreCase = true)
        }?.second ?: FamilyTraits(
            diet = "Insekten, Spinnen, Larven sowie jahreszeitlich Samen und Beeren",
            sizeCm = when {
                species.rarity >= 4 -> "25 – 75 cm (artabhängig)"
                species.family.contains("Schwalben", true) || species.family.contains("Laubsänger", true) -> "11 – 18 cm"
                else -> "14 – 32 cm"
            },
            wingspanCm = when {
                species.rarity >= 4 -> "45 – 150 cm"
                species.family.contains("Schwalben", true) || species.family.contains("Laubsänger", true) -> "18 – 32 cm"
                else -> "22 – 52 cm"
            },
            summary = "Ein Vertreter aus der Familie der ${species.family}, der in passenden Lebensräumen Thüringens beobachtet werden kann.",
            facts = listOf(
                "In Thüringen bevorzugt diese Art insbesondere ${species.habitat.replaceFirstChar { it.lowercase(Locale.GERMANY) }}.",
                "Sichtungen der Stufe ${species.rarity} (${rarityDisplayName(species.rarity)}) bringen besonders wertvolle Beobachtungspunkte."
            )
        )

        return BirdDetailsInfo(
            description = "${species.germanName} (${species.scientificName}) gehört zur Familie der ${species.family}. ${traits.summary}",
            diet = traits.diet,
            sizeCm = traits.sizeCm,
            wingspanCm = traits.wingspanCm,
            facts = traits.facts + "Typischer Lebensraum rund um Saalfeld und Thüringen: ${species.habitat}."
        )
    }
}
