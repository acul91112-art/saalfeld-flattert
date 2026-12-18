package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Forest
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.PhotoStorageManager
import com.example.data.model.BirdKnowledgeBase
import com.example.data.model.BirdSpecies
import com.example.data.model.BirdWithProgress
import com.example.data.model.LevelSystem
import com.example.data.model.SavedBirdPhoto
import com.example.data.model.SightingEntry
import com.example.data.model.rarityDescription
import com.example.ui.components.BirdPhotoCardImage
import com.example.ui.components.ForestBackdrop
import com.example.ui.components.RarityBadge
import com.example.ui.components.SightingDraftResult
import com.example.ui.components.SightingEditorDialog
import com.example.ui.theme.CrownGold
import com.example.ui.theme.EmeraldDarkContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ForestDeep
import com.example.ui.theme.ForestElevated
import com.example.ui.theme.ForestOutline
import com.example.ui.theme.ForestSurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSage
import com.example.ui.theme.TextWhite
import android.graphics.Bitmap
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BirdDetailScreen(
    item: BirdWithProgress,
    speciesSightings: List<SightingEntry>,
    speciesPhotos: List<SavedBirdPhoto>,
    speciesPositionText: String? = null,
    hasPreviousSpecies: Boolean = false,
    hasNextSpecies: Boolean = false,
    onPreviousSpecies: (() -> Unit)? = null,
    onNextSpecies: (() -> Unit)? = null,
    onRequestImage: (BirdSpecies) -> Unit,
    onCreateSighting: (SightingDraftResult) -> Unit,
    onUpdateSighting: (String, SightingDraftResult) -> Unit,
    onDeleteSighting: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val species = item.species
    val details = remember(species.id) { BirdKnowledgeBase.detailsFor(species) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingSighting by remember { mutableStateOf<SightingEntry?>(null) }
    val dateFmt = remember { SimpleDateFormat("dd.MM.yyyy · HH:mm", Locale.GERMANY) }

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
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Zurück",
                            tint = TextWhite
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = species.germanName,
                            style = MaterialTheme.typography.titleLarge,
                            color = TextWhite
                        )
                        Text(
                            text = species.scientificName,
                            style = MaterialTheme.typography.bodySmall,
                            fontStyle = FontStyle.Italic,
                            color = EmeraldPrimary
                        )
                    }
                    RarityBadge(rarity = species.rarity, compact = true)
                    Spacer(modifier = Modifier.width(8.dp))
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Hero Bird Image
                    BirdPhotoCardImage(
                        species = species,
                        onRequestImage = onRequestImage,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(230.dp)
                    )

                    // Status & Action CTA
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = ForestSurface),
                        border = BorderStroke(
                            1.dp,
                            if (item.discovered) EmeraldPrimary.copy(alpha = 0.6f) else ForestOutline
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = if (item.discovered) EmeraldPrimary else TextMuted
                                    )
                                    Column {
                                        Text(
                                            text = if (item.discovered) "${item.count}× von dir beobachtet" else "Noch unentdeckt",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (item.discovered) EmeraldPrimary else TextWhite
                                        )
                                        Text(
                                            text = rarityDescription(species.rarity),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSage
                                        )
                                    }
                                }
                                Text(
                                    text = "+${LevelSystem.xpForSighting(species.rarity, 1, !item.discovered, false)} XP",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = CrownGold,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Button(
                                onClick = { showCreateDialog = true },
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmeraldPrimary,
                                    contentColor = ForestDeep
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Beobachtung eintragen", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // Description
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = ForestSurface),
                        border = BorderStroke(1.dp, ForestOutline)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Beschreibung",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextWhite
                            )
                            Text(
                                text = details.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSage
                            )
                            Text(
                                text = "Familie: ${species.family}",
                                style = MaterialTheme.typography.labelMedium,
                                color = EmeraldPrimary
                            )
                        }
                    }

                    // Habitat, Diet, Size
                    TraitDetailCard(
                        icon = Icons.Rounded.Forest,
                        title = "Lebensraum",
                        value = species.habitat,
                        accent = EmeraldPrimary
                    )
                    TraitDetailCard(
                        icon = Icons.Rounded.Restaurant,
                        title = "Nahrung",
                        value = details.diet,
                        accent = CrownGold
                    )
                    TraitDetailCard(
                        icon = Icons.Rounded.Straighten,
                        title = "Größe & Spannweite",
                        value = "Körperlänge: ${details.sizeCm} · Flügelspannweite: ${details.wingspanCm}",
                        accent = Color(0xFF38BDF8)
                    )

                    // Interesting Facts
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = ForestSurface),
                        border = BorderStroke(1.dp, ForestOutline)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = CrownGold)
                                Text(
                                    text = "Interessante Fakten",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextWhite
                                )
                            }
                            details.facts.forEach { fact ->
                                Surface(
                                    color = ForestElevated,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "• $fact",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSage,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Personal Photos of this species
                    if (speciesPhotos.isNotEmpty()) {
                        Text(
                            text = "Deine Fotos dieser Art (${speciesPhotos.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextWhite
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(vertical = 2.dp)
                        ) {
                            items(speciesPhotos, key = { it.id }) { photo ->
                                val bmp by produceState<Bitmap?>(initialValue = null, photo.filePath) {
                                    value = withContext(Dispatchers.IO) {
                                        PhotoStorageManager.loadPhotoBitmap(photo.filePath)
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = ForestSurface,
                                    border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.5f)),
                                    modifier = Modifier.size(120.dp)
                                ) {
                                    val loadedBmp = bmp
                                    if (loadedBmp != null) {
                                        Image(
                                            bitmap = loadedBmp.asImageBitmap(),
                                            contentDescription = "Eigenes Foto von ${species.germanName}",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Rounded.PhotoCamera, contentDescription = null, tint = TextSage)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Personal Sightings History for this species
                    Text(
                        text = "Deine Entdeckungen (${speciesSightings.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextWhite
                    )
                    if (speciesSightings.isEmpty()) {
                        Surface(
                            color = ForestSurface,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, ForestOutline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Du hast noch keine Beobachtungen für ${species.germanName} eingetragen.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSage,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    } else {
                        speciesSightings.forEach { entry ->
                            Surface(
                                color = ForestSurface,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, ForestOutline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { editingSighting = entry }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "${entry.count}× beobachtet · ${dateFmt.format(Date(entry.observedAtMillis))}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = TextWhite
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.LocationOn,
                                                contentDescription = null,
                                                tint = EmeraldPrimary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = entry.locationLabel,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = EmeraldPrimary
                                            )
                                        }
                                        if (entry.note.isNotBlank()) {
                                            Text(
                                                text = entry.note,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextSage
                                            )
                                        }
                                    }
                                    IconButton(onClick = { editingSighting = entry }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = "Beobachtung bearbeiten",
                                            tint = TextSage
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Text(
                        text = "Bildquelle: ${species.imageAttribution}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )

                    if (onPreviousSpecies != null && onNextSpecies != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = onPreviousSpecies,
                                enabled = hasPreviousSpecies,
                                border = BorderStroke(1.dp, if (hasPreviousSpecies) EmeraldPrimary.copy(alpha = 0.6f) else ForestOutline),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = null,
                                    tint = if (hasPreviousSpecies) EmeraldPrimary else TextMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Vorherige", color = if (hasPreviousSpecies) TextWhite else TextMuted)
                            }
                            if (speciesPositionText != null) {
                                Text(
                                    text = speciesPositionText,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextSage
                                )
                            }
                            OutlinedButton(
                                onClick = onNextSpecies,
                                enabled = hasNextSpecies,
                                border = BorderStroke(1.dp, if (hasNextSpecies) EmeraldPrimary.copy(alpha = 0.6f) else ForestOutline),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Text("Nächste", color = if (hasNextSpecies) TextWhite else TextMuted)
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = if (hasNextSpecies) EmeraldPrimary else TextMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }

    if (showCreateDialog) {
        SightingEditorDialog(
            species = species,
            isEditing = false,
            onDismiss = { showCreateDialog = false },
            onSave = { draft ->
                showCreateDialog = false
                onCreateSighting(draft)
            }
        )
    }

    editingSighting?.let { entry ->
        SightingEditorDialog(
            species = species,
            isEditing = true,
            initialCount = entry.count,
            initialObservedAtMillis = entry.observedAtMillis,
            initialLat = entry.latitude,
            initialLon = entry.longitude,
            initialLocationLabel = entry.locationLabel,
            initialNote = entry.note,
            onDismiss = { editingSighting = null },
            onSave = { draft ->
                editingSighting = null
                onUpdateSighting(entry.id, draft)
            },
            onDelete = {
                editingSighting = null
                onDeleteSighting(entry.id)
            }
        )
    }
}

@Composable
private fun TraitDetailCard(
    icon: ImageVector,
    title: String,
    value: String,
    accent: Color
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = ForestSurface),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accent.copy(alpha = 0.16f),
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(text = title, style = MaterialTheme.typography.labelLarge, color = accent)
                Text(text = value, style = MaterialTheme.typography.bodyMedium, color = TextWhite)
            }
        }
    }
}
