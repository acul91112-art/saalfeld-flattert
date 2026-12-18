package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Visibility
import android.content.Intent
import androidx.compose.material.icons.rounded.Share
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.LevelProgress
import com.example.data.model.PersonalStats
import com.example.data.model.UserAccount
import com.example.ui.components.BirdAvatarView
import com.example.ui.components.CrownCounterPill
import com.example.ui.components.RarityBadge
import com.example.ui.theme.CrownGold
import com.example.ui.theme.CrownGoldContainer
import com.example.ui.theme.EmeraldDarkContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.ForestDeep
import com.example.ui.theme.ForestElevated
import com.example.ui.theme.ForestOutline
import com.example.ui.theme.ForestSurface
import com.example.ui.theme.TextSage
import com.example.ui.theme.TextWhite
import com.example.ui.theme.rarityColor
import com.example.ui.viewmodel.StatsSummary
import java.util.Locale

@Composable
fun HomeScreen(
    account: UserAccount,
    stats: PersonalStats,
    levelProgress: LevelProgress,
    statsSummary: StatsSummary,
    totalCatalogSpecies: Int,
    speciesCountPerRarityInCatalog: Map<Int, Int>,
    shareLocationEnabled: Boolean,
    onToggleShareLocation: (Boolean) -> Unit,
    onOpenRegister: () -> Unit,
    onOpenDiscoveredBirds: () -> Unit = onOpenRegister,
    onOpenRarityTier: (Int) -> Unit = { onOpenRegister() },
    onOpenStatsLevel: () -> Unit,
    onOpenHistory: () -> Unit,
    onSyncNow: () -> Unit,
    onEditProfile: () -> Unit,
    onSignOut: () -> Unit,
    contentPadding: PaddingValues
) {
    val context = LocalContext.current
    var showAccountDialog by remember { mutableStateOf(false) }

    val animatedTotalBirds by animateIntAsState(
        targetValue = stats.totalBirds,
        animationSpec = tween(450),
        label = "totalBirdsAnim"
    )
    val animatedSpecies by animateIntAsState(
        targetValue = stats.discoveredSpecies,
        animationSpec = tween(450),
        label = "discoveredSpeciesAnim"
    )
    val animLevelFraction by animateFloatAsState(
        targetValue = levelProgress.progressFraction,
        animationSpec = tween(550),
        label = "homeLevelProgress"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier.widthIn(max = 640.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Kopfzeile: Konto-Chip links, Gesamtzahl + Krone oben rechts
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = ForestSurface,
                    border = BorderStroke(1.dp, ForestOutline),
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable { showAccountDialog = true }
                ) {
                    Row(
                        modifier = Modifier.padding(start = 6.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        BirdAvatarView(
                            avatarId = account.avatarId,
                            avatarBase64 = account.avatarBase64,
                            size = 38.dp
                        )
                        Column {
                            Text(
                                text = account.username,
                                style = MaterialTheme.typography.titleSmall,
                                color = TextWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Lv. ${levelProgress.level} · ${levelProgress.title}",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                CrownCounterPill(
                    totalBirds = animatedTotalBirds,
                    modifier = Modifier.testTag("home_crown_counter")
                )
            }

            // Hero-Karte mit großer Schaltfläche "Vogelalbum" in der Mitte
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = ForestSurface),
                border = BorderStroke(1.5.dp, EmeraldPrimary.copy(alpha = 0.45f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(216.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_forest_hero_1797440363954),
                        contentDescription = "Thüringer Wald bei Saalfeld",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        ForestDeep.copy(alpha = 0.32f),
                                        ForestDeep.copy(alpha = 0.90f)
                                    )
                                )
                            )
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "VogelKing",
                                style = MaterialTheme.typography.labelLarge,
                                color = CrownGold
                            )
                            Text(
                                text = "Entdecke über $totalCatalogSpecies heimische Arten",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextWhite
                            )
                        }

                        Button(
                            onClick = onOpenRegister,
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldPrimary,
                                contentColor = ForestDeep
                            ),
                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 6.dp),
                            modifier = Modifier
                                .fillMaxWidth(0.88f)
                                .height(56.dp)
                                .testTag("open_register_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                                contentDescription = null,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Vogelalbum öffnen",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }

                        Text(
                            text = String.format(
                                Locale.GERMANY,
                                "%.1f%% des Thüringen-Katalogs · %d XP",
                                statsSummary.completionPercent,
                                levelProgress.currentXp
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSage
                        )
                    }
                }
            }

            // Level & Fortschritts-Karte (antippbar für Statistiken & Level)
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = ForestSurface),
                border = BorderStroke(1.dp, CrownGold.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onOpenStatsLevel() }
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WorkspacePremium,
                                contentDescription = null,
                                tint = CrownGold,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = "Level ${levelProgress.level} · ${levelProgress.title}",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextWhite
                            )
                        }
                        Text(
                            text = "${levelProgress.currentXp} XP",
                            style = MaterialTheme.typography.labelLarge,
                            color = CrownGold,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    LinearProgressIndicator(
                        progress = { animLevelFraction },
                        color = CrownGold,
                        trackColor = ForestElevated,
                        strokeCap = StrokeCap.Round,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(50))
                    )
                    Text(
                        text = if (levelProgress.nextLevelXp != null) {
                            "Noch ${levelProgress.xpToNextLevel} XP bis zum nächsten Level · Tippen für Abzeichen & Diagramme"
                        } else {
                            "Maximales Entdecker-Level erreicht! · Tippen für Statistiken"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSage
                    )
                }
            }

            // Schnellzugriff: Statistiken & Beobachtungshistorie
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickNavActionCard(
                    title = "Statistiken",
                    subtitle = "Heute: ${statsSummary.todayBirds} · Woche: ${statsSummary.weekBirds}",
                    icon = Icons.Rounded.BarChart,
                    accent = EmeraldPrimary,
                    onClick = onOpenStatsLevel,
                    modifier = Modifier.weight(1f)
                )
                QuickNavActionCard(
                    title = "Historie",
                    subtitle = "Bearbeiten & Verlauf",
                    icon = Icons.Rounded.History,
                    accent = Color(0xFF38BDF8),
                    onClick = onOpenHistory,
                    modifier = Modifier.weight(1f)
                )
            }

            // Lokale Datensicherung
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (stats.pendingSyncCount > 0) CrownGoldContainer else ForestSurface,
                border = BorderStroke(
                    1.dp,
                    if (stats.pendingSyncCount > 0) CrownGold.copy(alpha = 0.6f) else ForestOutline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSyncNow() }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (stats.pendingSyncCount > 0) Icons.Rounded.Sync else Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = if (stats.pendingSyncCount > 0) CrownGold else EmeraldPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = if (stats.pendingSyncCount > 0) {
                                "${stats.pendingSyncCount} Beobachtung(en) werden geprüft"
                            } else {
                                "Lokal gesichert · Offline bereit"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextWhite
                        )
                    }
                    Text(
                        text = "Prüfen",
                        style = MaterialTheme.typography.labelMedium,
                        color = EmeraldPrimary
                    )
                }
            }

            // Zwei getrennte Kern-Karten: Entdeckte Arten vs. Gezählte einzelne Vögel
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatHighlightCard(
                    title = "Entdeckte Arten",
                    value = "$animatedSpecies",
                    subtitle = "von $totalCatalogSpecies Arten · Tippen",
                    icon = Icons.Rounded.Visibility,
                    accent = EmeraldPrimary,
                    onClick = onOpenDiscoveredBirds,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_discovered_card")
                )
                StatHighlightCard(
                    title = "Gezählte Vögel",
                    value = "$animatedTotalBirds",
                    subtitle = "Monat: ${statsSummary.monthBirds} · Verlauf",
                    icon = Icons.Rounded.Pets,
                    accent = CrownGold,
                    onClick = onOpenHistory,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_counted_card")
                )
            }

            // Persönliche Seltenheitsverteilung (Stufe 1 bis 5)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = ForestSurface),
                border = BorderStroke(1.dp, ForestOutline)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                tint = CrownGold,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = "Persönliche Seltenheiten",
                                style = MaterialTheme.typography.titleLarge,
                                color = TextWhite
                            )
                        }
                        Text(
                            text = "Thüringen",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSage
                        )
                    }

                    (1..5).forEach { rarity ->
                        val discoveredInTier = stats.speciesByRarity[rarity] ?: 0
                        val birdsInTier = stats.birdsByRarity[rarity] ?: 0
                        val catalogTotalInTier = (speciesCountPerRarityInCatalog[rarity] ?: 1).coerceAtLeast(1)
                        val progress = (discoveredInTier.toFloat() / catalogTotalInTier.toFloat()).coerceIn(0f, 1f)
                        val color = rarityColor(rarity)

                        Surface(
                            color = ForestElevated.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.dp,
                                if (discoveredInTier > 0) color.copy(alpha = 0.45f) else ForestOutline
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onOpenRarityTier(rarity) }
                                .testTag("home_rarity_row_$rarity")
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
                                    RarityBadge(rarity = rarity, compact = false)
                                    Text(
                                        text = "$discoveredInTier / $catalogTotalInTier Arten · $birdsInTier Vögel",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = TextWhite,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { progress },
                                    color = color,
                                    trackColor = ForestDeep,
                                    strokeCap = StrokeCap.Round,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(50))
                                )
                            }
                        }
                    }
                    Text(
                        text = "Tippe auf eine Seltenheitsstufe, um die passenden Arten im Album zu öffnen.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSage
                    )
                }
            }
        }
    }

    if (showAccountDialog) {
        AlertDialog(
            onDismissRequest = { showAccountDialog = false },
            containerColor = ForestSurface,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BirdAvatarView(
                        avatarId = account.avatarId,
                        avatarBase64 = account.avatarBase64,
                        size = 46.dp
                    )
                    Column {
                        Text(account.username, color = TextWhite)
                        Text(
                            text = "Level ${levelProgress.level} · ${levelProgress.title}",
                            style = MaterialTheme.typography.bodySmall,
                            color = EmeraldPrimary
                        )
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Deine Entdeckungen, Fotos und Beobachtungen bleiben für dieses Profil dauerhaft gespeichert.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSage
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Fundorte für Freunde freigeben",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextWhite
                            )
                            Text(
                                text = if (shareLocationEnabled) "Aktiv (Freunde sehen Fundorte)" else "Aus (Fundorte bleiben privat)",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSage
                            )
                        }
                        Switch(
                            checked = shareLocationEnabled,
                            onCheckedChange = onToggleShareLocation,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ForestDeep,
                                checkedTrackColor = EmeraldPrimary
                            )
                        )
                    }
                    Button(
                        onClick = {
                            showAccountDialog = false
                            onEditProfile()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldDarkContainer,
                            contentColor = TextWhite
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Benutzername / Profilbild ändern")
                    }
                    OutlinedButton(
                        onClick = {
                            val shareText = "Komm zu VogelKing – entdecke und zähle Vögel rund um Saalfeld & Thüringen!\n\n$APP_INVITE_URL"
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Einladung zu VogelKing")
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            context.startActivity(Intent.createChooser(intent, "Freunde einladen"))
                        },
                        border = BorderStroke(1.dp, CrownGold.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("home_invite_friends_button")
                    ) {
                        Icon(
                            Icons.Rounded.Share,
                            contentDescription = null,
                            tint = CrownGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Freunde einladen", color = CrownGold)
                    }
                    OutlinedButton(
                        onClick = {
                            showAccountDialog = false
                            onSignOut()
                        },
                        border = BorderStroke(1.dp, ErrorCoral.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = null,
                            tint = ErrorCoral,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Abmelden", color = ErrorCoral)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAccountDialog = false }) {
                    Text("Schließen", color = EmeraldPrimary)
                }
            }
        )
    }
}

@Composable
private fun QuickNavActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = ForestSurface),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = TextWhite)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextSage,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StatHighlightCard(
    title: String,
    value: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .let { base -> if (onClick != null) base.clickable { onClick() } else base },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = ForestSurface),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSage
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.displaySmall,
                color = TextWhite,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = accent
            )
        }
    }
}
