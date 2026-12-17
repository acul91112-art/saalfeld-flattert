package com.example.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Visibility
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.PersonalStats
import com.example.data.model.UserAccount
import com.example.data.model.rarityDisplayName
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

@Composable
fun HomeScreen(
    account: UserAccount,
    stats: PersonalStats,
    totalCatalogSpecies: Int,
    speciesCountPerRarityInCatalog: Map<Int, Int>,
    onOpenRegister: () -> Unit,
    onSyncNow: () -> Unit,
    onEditProfile: () -> Unit,
    onSignOut: () -> Unit,
    contentPadding: PaddingValues
) {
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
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
                                text = "Saalfeld flattert",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldPrimary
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

            // Hero-Karte mit großer Schaltfläche "Register" in der Mitte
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
                        .height(226.dp)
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
                                        ForestDeep.copy(alpha = 0.35f),
                                        ForestDeep.copy(alpha = 0.88f)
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
                                text = "Thüringer Vogelwelt",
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
                                .fillMaxWidth(0.86f)
                                .height(58.dp)
                                .testTag("open_register_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                                contentDescription = null,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Register",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }

                        Text(
                            text = "${stats.totalPoints} Ranglisten-Punkte gesamt",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSage
                        )
                    }
                }
            }

            // Offline-Sync-Hinweis
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (stats.pendingSyncCount > 0) CrownGoldContainer else ForestSurface,
                border = BorderStroke(
                    1.dp,
                    if (stats.pendingSyncCount > 0) CrownGold.copy(alpha = 0.6f) else ForestOutline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSyncNow() }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (stats.pendingSyncCount > 0) Icons.Rounded.CloudSync else Icons.Rounded.CloudDone,
                            contentDescription = null,
                            tint = if (stats.pendingSyncCount > 0) CrownGold else EmeraldPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = if (stats.pendingSyncCount > 0) {
                                "${stats.pendingSyncCount} Beobachtung(en) bereit"
                            } else {
                                "Alle Entdeckungen auf diesem Gerät gesichert"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextWhite
                        )
                    }
                    Text(
                        text = "Aktualisieren",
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
                    subtitle = "von $totalCatalogSpecies Arten",
                    icon = Icons.Rounded.Visibility,
                    accent = EmeraldPrimary,
                    modifier = Modifier.weight(1f)
                )
                StatHighlightCard(
                    title = "Gezählte Vögel",
                    value = "$animatedTotalBirds",
                    subtitle = "Einzeltiere gesamt",
                    icon = Icons.Rounded.Pets,
                    accent = CrownGold,
                    modifier = Modifier.weight(1f)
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

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RarityBadge(rarity = rarity, compact = false)
                                Text(
                                    text = "$discoveredInTier Arten · $birdsInTier Vögel",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextWhite,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            LinearProgressIndicator(
                                progress = { progress },
                                color = color,
                                trackColor = ForestElevated,
                                strokeCap = StrokeCap.Round,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(50))
                            )
                        }
                    }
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
                            text = "Aktives Vogelprofil",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSage
                        )
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Deine Entdeckungen werden automatisch für deinen Namen gespeichert und bleiben erhalten, wenn du dich abmeldest.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSage
                    )
                    Button(
                        onClick = {
                            showAccountDialog = false
                            onEditProfile()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldDarkContainer,
                            contentColor = TextWhite
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Benutzername / Profilbild ändern")
                    }
                    OutlinedButton(
                        onClick = {
                            showAccountDialog = false
                            onSignOut()
                        },
                        border = BorderStroke(1.dp, ErrorCoral.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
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
private fun StatHighlightCard(
    title: String,
    value: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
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
