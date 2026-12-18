package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.BadgeProgress
import com.example.data.model.BirdWithProgress
import com.example.data.model.ChallengeProgress
import com.example.data.model.LevelProgress
import com.example.data.model.LevelSystem
import com.example.data.model.PersonalStats
import com.example.ui.components.ForestBackdrop
import com.example.ui.components.RarityBadge
import com.example.ui.theme.CrownGold
import com.example.ui.theme.EmeraldDarkContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ForestElevated
import com.example.ui.theme.ForestOutline
import com.example.ui.theme.ForestSurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSage
import com.example.ui.theme.TextWhite
import com.example.ui.viewmodel.StatsSummary
import java.util.Locale

import com.example.ui.theme.ForestDeep
import com.example.ui.theme.rarityColor

@Composable
fun StatsLevelScreen(
    stats: PersonalStats,
    summary: StatsSummary,
    levelProgress: LevelProgress,
    badges: List<BadgeProgress>,
    challenges: List<ChallengeProgress>,
    speciesCountPerRarityInCatalog: Map<Int, Int> = emptyMap(),
    onOpenRarityTier: ((Int) -> Unit)? = null,
    onOpenSpeciesDetail: (BirdWithProgress) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    var showAllLevels by remember { mutableStateOf(false) }
    val animLevelFraction by animateFloatAsState(
        targetValue = levelProgress.progressFraction,
        animationSpec = tween(550),
        label = "levelFraction"
    )
    val animCompletionFraction by animateFloatAsState(
        targetValue = (summary.completionPercent / 100f).coerceIn(0f, 1f),
        animationSpec = tween(600),
        label = "catalogPct"
    )

    ForestBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(modifier = Modifier.widthIn(max = 720.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Zurück",
                            tint = TextWhite
                        )
                    }
                    Column {
                        Text(
                            text = "Statistiken & Level",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextWhite
                        )
                        Text(
                            text = "Dein Entdecker-Fortschritt in Thüringen",
                            style = MaterialTheme.typography.bodySmall,
                            color = EmeraldPrimary
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Level-Karte
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = ForestSurface),
                        border = BorderStroke(1.5.dp, CrownGold.copy(alpha = 0.55f))
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { showAllLevels = !showAllLevels },
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = CrownGold.copy(alpha = 0.18f),
                                        modifier = Modifier.size(46.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "L${levelProgress.level}",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = CrownGold,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                        }
                                    }
                                    Column {
                                        Text(
                                            text = levelProgress.title,
                                            style = MaterialTheme.typography.titleLarge,
                                            color = TextWhite
                                        )
                                        Text(
                                            text = "${levelProgress.currentXp} XP gesamt",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = CrownGold
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.Rounded.ExpandMore,
                                    contentDescription = "Alle Level anzeigen",
                                    tint = TextSage
                                )
                            }

                            LinearProgressIndicator(
                                progress = { animLevelFraction },
                                color = CrownGold,
                                trackColor = ForestElevated,
                                strokeCap = StrokeCap.Round,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(50))
                            )

                            Text(
                                text = if (levelProgress.nextLevelXp != null) {
                                    "Noch ${levelProgress.xpToNextLevel} XP bis Level ${levelProgress.level + 1}"
                                } else {
                                    "Höchstes Thüringer Entdecker-Level erreicht!"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSage
                            )

                            AnimatedVisibility(visible = showAllLevels) {
                                Column(
                                    modifier = Modifier.padding(top = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    LevelSystem.tiers.forEach { tier ->
                                        val reached = levelProgress.level >= tier.level
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "Level ${tier.level} · ${tier.title}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (reached) EmeraldPrimary else TextMuted,
                                                fontWeight = if (tier.level == levelProgress.level) FontWeight.Bold else FontWeight.Normal
                                            )
                                            Text(
                                                text = "${tier.minXp} XP",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (reached) CrownGold else TextMuted
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Zeitfenster: Heute / Woche / Monat / Gesamt
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PeriodStatBox("Heute", summary.todayBirds, "${summary.todaySpecies} Arten", EmeraldPrimary, Modifier.weight(1f))
                        PeriodStatBox("Diese Woche", summary.weekBirds, "${summary.weekSpecies} Arten", Color(0xFF38BDF8), Modifier.weight(1f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PeriodStatBox("Dieser Monat", summary.monthBirds, "${summary.monthSpecies} Arten", CrownGold, Modifier.weight(1f))
                        PeriodStatBox("Gesamt", stats.totalBirds, "${stats.discoveredSpecies} Arten", EmeraldPrimary, Modifier.weight(1f))
                    }

                    // Fortschritts-Ring + 7-Tage-Diagramm
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = ForestSurface),
                        border = BorderStroke(1.dp, ForestOutline)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Box(
                                modifier = Modifier.size(92.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val stroke = Stroke(width = 18f, cap = StrokeCap.Round)
                                    drawArc(
                                        color = ForestElevated,
                                        startAngle = 0f,
                                        sweepAngle = 360f,
                                        useCenter = false,
                                        style = stroke
                                    )
                                    drawArc(
                                        color = EmeraldPrimary,
                                        startAngle = -90f,
                                        sweepAngle = 360f * animCompletionFraction,
                                        useCenter = false,
                                        style = stroke
                                    )
                                }
                                Text(
                                    text = String.format(Locale.GERMANY, "%.1f%%", summary.completionPercent),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextWhite,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Katalog-Fortschritt",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextWhite
                                )
                                Text(
                                    text = "${stats.discoveredSpecies} von ${summary.totalCatalogSpecies} Thüringer Arten entdeckt",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSage
                                )
                            }
                        }
                    }

                    // 7-Tage Balkendiagramm
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = ForestSurface),
                        border = BorderStroke(1.dp, ForestOutline)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Sichtungen der letzten 7 Tage",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextWhite
                            )
                            val maxVal = (summary.dailyLast7Days.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(110.dp)
                            ) {
                                val bars = summary.dailyLast7Days
                                if (bars.isNotEmpty()) {
                                    val slotW = size.width / bars.size.toFloat()
                                    val barW = slotW * 0.48f
                                    bars.forEachIndexed { idx, (_, value) ->
                                        val frac = value.toFloat() / maxVal.toFloat()
                                        val barH = (size.height * 0.85f * frac).coerceAtLeast(if (value > 0) 10f else 4f)
                                        val left = idx * slotW + (slotW - barW) / 2f
                                        drawRoundRect(
                                            color = if (value > 0) EmeraldPrimary else ForestElevated,
                                            topLeft = Offset(left, size.height - barH),
                                            size = Size(barW, barH),
                                            cornerRadius = CornerRadius(12f, 12f)
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceAround
                            ) {
                                summary.dailyLast7Days.forEach { (label, count) ->
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = count.toString(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (count > 0) CrownGold else TextMuted
                                        )
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSage
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Seltenheits-Tabelle (antippbar zum Filtern im Album)
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = ForestSurface),
                        border = BorderStroke(1.dp, ForestOutline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Seltenheits-Übersicht",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextWhite
                            )
                            (1..5).forEach { rarity ->
                                val discoveredInTier = stats.speciesByRarity[rarity] ?: 0
                                val birdsInTier = stats.birdsByRarity[rarity] ?: 0
                                val catalogTotal = (speciesCountPerRarityInCatalog[rarity] ?: 1).coerceAtLeast(1)
                                val frac = (discoveredInTier.toFloat() / catalogTotal.toFloat()).coerceIn(0f, 1f)
                                val color = rarityColor(rarity)

                                Surface(
                                    color = ForestElevated,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, if (discoveredInTier > 0) color.copy(alpha = 0.45f) else ForestOutline),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .let { m ->
                                            if (onOpenRarityTier != null) m.clickable { onOpenRarityTier(rarity) } else m
                                        }
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            RarityBadge(rarity = rarity, compact = true)
                                            Text(
                                                text = "$discoveredInTier / $catalogTotal Arten · $birdsInTier Vögel",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = TextWhite,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                        LinearProgressIndicator(
                                            progress = { frac },
                                            color = color,
                                            trackColor = ForestDeep,
                                            strokeCap = StrokeCap.Round,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(6.dp)
                                                .clip(RoundedCornerShape(50))
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Häufigste Vogelarten
                    SpeciesStatsSection(
                        title = "Häufigste entdeckte Arten",
                        items = summary.topSpecies,
                        emptyText = "Trage erste Beobachtungen ein, um deine Top-Arten zu sehen.",
                        onClick = onOpenSpeciesDetail
                    )

                    // Seltenste Vogelarten
                    SpeciesStatsSection(
                        title = "Seltenste entdeckte Arten",
                        items = summary.rarestDiscovered,
                        emptyText = "Noch keine seltenen Arten dokumentiert.",
                        onClick = onOpenSpeciesDetail
                    )

                    // Herausforderungen
                    Text(
                        text = "Herausforderungen",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextWhite
                    )
                    challenges.forEach { ch ->
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = ForestSurface),
                            border = BorderStroke(
                                1.dp,
                                if (ch.completed) EmeraldPrimary else ForestOutline
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = if (ch.completed) Icons.Rounded.Verified else Icons.Rounded.Flag,
                                            contentDescription = null,
                                            tint = if (ch.completed) EmeraldPrimary else CrownGold
                                        )
                                        Text(
                                            text = ch.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = TextWhite
                                        )
                                    }
                                    Text(
                                        text = "+${ch.rewardXp} XP",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = CrownGold
                                    )
                                }
                                Text(
                                    text = ch.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSage
                                )
                                LinearProgressIndicator(
                                    progress = { ch.fraction },
                                    color = if (ch.completed) EmeraldPrimary else CrownGold,
                                    trackColor = ForestElevated,
                                    strokeCap = StrokeCap.Round,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(50))
                                )
                                Text(
                                    text = "${ch.currentValue} / ${ch.targetValue}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldPrimary
                                )
                            }
                        }
                    }

                    // Abzeichen
                    Text(
                        text = "Abzeichen (${badges.count { it.unlocked }} / ${badges.size})",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextWhite
                    )
                    badges.forEach { badge ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (badge.unlocked) EmeraldDarkContainer.copy(alpha = 0.55f) else ForestSurface,
                            border = BorderStroke(
                                1.dp,
                                if (badge.unlocked) EmeraldPrimary.copy(alpha = 0.7f) else ForestOutline
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = if (badge.unlocked) Icons.Rounded.EmojiEvents else Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = if (badge.unlocked) CrownGold else TextMuted,
                                    modifier = Modifier.size(28.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = badge.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = TextWhite
                                    )
                                    Text(
                                        text = badge.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSage
                                    )
                                }
                                Text(
                                    text = "${badge.currentValue}/${badge.targetValue}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (badge.unlocked) EmeraldPrimary else TextMuted
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun PeriodStatBox(
    label: String,
    birdsCount: Int,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = ForestSurface),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(text = label, style = MaterialTheme.typography.labelMedium, color = accent)
            Text(
                text = birdsCount.toString(),
                style = MaterialTheme.typography.headlineMedium,
                color = TextWhite,
                fontWeight = FontWeight.ExtraBold
            )
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = TextSage)
        }
    }
}

@Composable
private fun SpeciesStatsSection(
    title: String,
    items: List<BirdWithProgress>,
    emptyText: String,
    onClick: (BirdWithProgress) -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = ForestSurface),
        border = BorderStroke(1.dp, ForestOutline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = CrownGold, modifier = Modifier.size(18.dp))
                Text(text = title, style = MaterialTheme.typography.titleMedium, color = TextWhite)
            }
            if (items.isEmpty()) {
                Text(text = emptyText, style = MaterialTheme.typography.bodySmall, color = TextSage)
            } else {
                items.forEach { item ->
                    Surface(
                        color = ForestElevated,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onClick(item) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.species.germanName, style = MaterialTheme.typography.titleSmall, color = TextWhite)
                                RarityBadge(rarity = item.species.rarity, compact = true)
                            }
                            Text(
                                text = "${item.count}×",
                                style = MaterialTheme.typography.titleMedium,
                                color = CrownGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
