package com.example.ui.theme

import androidx.compose.ui.graphics.Color

val ForestDeep = Color(0xFF081B12)
val ForestCanopy = Color(0xFF0D2419)
val ForestSurface = Color(0xFF112A1D)
val ForestElevated = Color(0xFF183827)
val ForestCardHighlight = Color(0xFF1F4732)
val ForestOutline = Color(0xFF2B5A41)

val EmeraldPrimary = Color(0xFF34D399)
val EmeraldVibrant = Color(0xFF4ADE80)
val EmeraldDarkContainer = Color(0xFF064E3B)
val MintOnContainer = Color(0xFFD1FAE5)

val CrownGold = Color(0xFFFBBF24)
val CrownGoldSoft = Color(0xFFFDE68A)
val CrownGoldContainer = Color(0xFF3B2A06)

val TextWhite = Color(0xFFF4FAF6)
val TextSage = Color(0xFFA7C4B4)
val TextMuted = Color(0xFF799A88)

val ErrorCoral = Color(0xFFF87171)
val ErrorContainerDark = Color(0xFF4C1414)

// Seltenheitsstufen 1–5 (Thüringen)
val Rarity1Color = Color(0xFF94D2BD) // Sehr häufig
val Rarity2Color = Color(0xFF34D399) // Häufig
val Rarity3Color = Color(0xFF38BDF8) // Gelegentlich
val Rarity4Color = Color(0xFFC084FC) // Selten
val Rarity5Color = Color(0xFFFBBF24) // Sehr selten

fun rarityColor(rarity: Int): Color = when (rarity) {
    1 -> Rarity1Color
    2 -> Rarity2Color
    3 -> Rarity3Color
    4 -> Rarity4Color
    else -> Rarity5Color
}
