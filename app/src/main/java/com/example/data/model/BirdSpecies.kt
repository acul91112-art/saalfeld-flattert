package com.example.data.model

data class BirdSpecies(
    val id: String,
    val germanName: String,
    val scientificName: String,
    val family: String,
    val rarity: Int,
    val habitat: String,
    val imageUrl: String? = null,
    val imageAttribution: String = "Wikipedia / Wikimedia Commons (CC BY-SA)"
) {
    val rarityLabel: String
        get() = rarityDisplayName(rarity)

    val pointsPerBird: Int
        get() = rarity * 10

    val firstDiscoveryBonus: Int
        get() = rarity * 50

    val localPhotoAssetUri: String
        get() = "file:///android_asset/bird_photos/$id.jpg"

    val wikiArticleUrl: String
        get() = "https://de.wikipedia.org/wiki/${scientificName.replace(' ', '_')}"
}

data class BirdWithProgress(
    val species: BirdSpecies,
    val discovered: Boolean,
    val count: Int,
    val firstDiscoveredAt: Long? = null
)

enum class SightingSource(val value: String) {
    REGISTER("REGISTER"),
    PHOTO_AI("PHOTO_AI"),
    PHOTO_MANUAL("PHOTO_MANUAL")
}

fun rarityDisplayName(rarity: Int): String = when (rarity) {
    1 -> "Sehr häufig"
    2 -> "Häufig"
    3 -> "Gelegentlich"
    4 -> "Selten"
    5 -> "Sehr selten"
    else -> "Unbekannt"
}

fun rarityDescription(rarity: Int): String = when (rarity) {
    1 -> "Stufe 1 · Sehr häufig in Thüringen"
    2 -> "Stufe 2 · Häufig in Thüringen"
    3 -> "Stufe 3 · Gelegentlich in Thüringen"
    4 -> "Stufe 4 · Selten in Thüringen"
    5 -> "Stufe 5 · Sehr selten in Thüringen"
    else -> "Stufe $rarity"
}
