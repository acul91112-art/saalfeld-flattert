package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.example.data.model.BirdWithProgress
import com.example.data.model.PublicBirdProfile
import com.example.data.model.SightingEntry
import com.example.data.model.ThuringiaGeo
import com.example.ui.components.MapPinData
import com.example.ui.components.RarityBadge
import com.example.ui.components.ThuringiaMapCanvas
import com.example.ui.theme.CrownGold
import com.example.ui.theme.EmeraldDarkContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ForestDeep
import com.example.ui.theme.ForestElevated
import com.example.ui.theme.ForestOutline
import com.example.ui.theme.ForestSurface
import com.example.ui.theme.MintOnContainer
import com.example.ui.theme.TextSage
import com.example.ui.theme.TextWhite
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BirdMapScreen(
    currentUserId: String,
    mapSightings: List<SightingEntry>,
    allBirds: List<BirdWithProgress>,
    profiles: List<PublicBirdProfile>,
    shareLocationEnabled: Boolean,
    onToggleShareLocation: (Boolean) -> Unit,
    onOpenSpeciesDetail: (BirdWithProgress) -> Unit,
    contentPadding: PaddingValues
) {
    var speciesFilter by remember { mutableStateOf(TextFieldValue("")) }
    var onlyMine by remember { mutableStateOf(false) }
    var selectedRarity by remember { mutableStateOf<Int?>(null) }
    var selectedPinId by remember { mutableStateOf<String?>(null) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    val birdsById = remember(allBirds) { allBirds.associateBy { it.species.id } }
    val profileById = remember(profiles) { profiles.associateBy { it.userId } }
    val dateFmt = remember { SimpleDateFormat("dd.MM.yyyy · HH:mm", Locale.GERMANY) }

    val pins = remember(mapSightings, birdsById, profileById, speciesFilter.text, onlyMine, selectedRarity, currentUserId) {
        val q = speciesFilter.text.trim().lowercase()
        mapSightings.mapNotNull { entry ->
            val lat = entry.latitude ?: return@mapNotNull null
            val lon = entry.longitude ?: return@mapNotNull null
            val isMine = entry.userId == currentUserId
            if (onlyMine && !isMine) return@mapNotNull null

            val bird = birdsById[entry.speciesId]?.species ?: return@mapNotNull null
            if (selectedRarity != null && bird.rarity != selectedRarity) return@mapNotNull null
            if (q.isNotEmpty() && !bird.germanName.lowercase().contains(q) && !bird.family.lowercase().contains(q)) {
                return@mapNotNull null
            }

            val ownerName = if (isMine) "Du" else (profileById[entry.userId]?.username ?: "Freund")
            MapPinData(
                id = entry.id,
                lat = lat,
                lon = lon,
                rarity = bird.rarity,
                family = bird.family,
                isMine = isMine,
                title = "${entry.count}× ${bird.germanName}",
                subtitle = "$ownerName · ${entry.locationLabel} · ${dateFmt.format(Date(entry.observedAtMillis))}"
            )
        }
    }

    val selectedSighting = remember(selectedPinId, mapSightings) {
        mapSightings.firstOrNull { it.id == selectedPinId }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier.widthIn(max = 720.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Saalfeld Naturkarte",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextWhite
                    )
                    Text(
                        text = "${pins.size} Fundort(e) im Saale- & Thüringer-Wald-Gebiet",
                        style = MaterialTheme.typography.bodySmall,
                        color = EmeraldPrimary
                    )
                }
            }

            // Datenschutz-Schalter
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ForestSurface,
                border = BorderStroke(
                    1.dp,
                    if (shareLocationEnabled) EmeraldPrimary.copy(alpha = 0.55f) else ForestOutline
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (shareLocationEnabled) Icons.Rounded.Public else Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = if (shareLocationEnabled) EmeraldPrimary else CrownGold
                        )
                        Column {
                            Text(
                                text = if (shareLocationEnabled) "Fundorte für Freunde sichtbar" else "Fundorte sind privat",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextWhite
                            )
                            Text(
                                text = "Andere sehen deine Koordinaten nur mit ausdrücklicher Freigabe.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSage
                            )
                        }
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
            }

            // Filter nach Vogelart & Seltenheit
            OutlinedTextField(
                value = speciesFilter,
                onValueChange = { speciesFilter = it },
                placeholder = { Text("Karte nach Vogelart filtern...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = EmeraldPrimary) },
                trailingIcon = {
                    if (speciesFilter.text.isNotEmpty()) {
                        IconButton(onClick = { speciesFilter = TextFieldValue("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Filter leeren", tint = TextSage)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = EmeraldPrimary,
                    unfocusedBorderColor = ForestOutline,
                    focusedContainerColor = ForestSurface,
                    unfocusedContainerColor = ForestSurface,
                    focusedTextColor = TextWhite,
                    unfocusedTextColor = TextWhite
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = !onlyMine,
                    onClick = { onlyMine = false },
                    label = { Text("Alle sichtbaren") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = EmeraldDarkContainer,
                        selectedLabelColor = MintOnContainer,
                        containerColor = ForestSurface,
                        labelColor = TextSage
                    )
                )
                FilterChip(
                    selected = onlyMine,
                    onClick = { onlyMine = true },
                    label = { Text("Nur meine") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = EmeraldDarkContainer,
                        selectedLabelColor = MintOnContainer,
                        containerColor = ForestSurface,
                        labelColor = TextSage
                    )
                )
                (1..5).forEach { r ->
                    FilterChip(
                        selected = selectedRarity == r,
                        onClick = { selectedRarity = if (selectedRarity == r) null else r },
                        label = { Text("Stufe $r") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = EmeraldDarkContainer,
                            selectedLabelColor = MintOnContainer,
                            containerColor = ForestSurface,
                            labelColor = TextSage
                        )
                    )
                }
            }

            // Interaktive Karte
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = ForestSurface),
                border = BorderStroke(1.5.dp, EmeraldPrimary.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                panOffset = Offset(
                                    x = (panOffset.x + dragAmount.x).coerceIn(-260f, 260f),
                                    y = (panOffset.y + dragAmount.y).coerceIn(-220f, 220f)
                                )
                            }
                        }
                ) {
                    ThuringiaMapCanvas(
                        pins = pins,
                        selectedPinId = selectedPinId,
                        pickedLatLon = null,
                        zoom = zoom,
                        panOffset = panOffset,
                        onPinTap = { pin -> selectedPinId = pin.id },
                        modifier = Modifier.fillMaxSize()
                    )

                    // Ortslegende oben links
                    Surface(
                        color = ForestDeep.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ForestOutline),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                            Text(
                                text = "Saale · Hohenwarte · Thüringer Wald",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldPrimary
                            )
                            Text(
                                text = "◆ Greifvögel/Eulen · ◎ Wasservögel · ● Singvögel",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSage
                            )
                        }
                    }

                    // Zoom & Zentrieren Steuerelemente
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                    ) {
                        FilledTonalIconButton(
                            onClick = { zoom = (zoom + 0.35f).coerceAtMost(2.8f) },
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = ForestSurface.copy(alpha = 0.92f),
                                contentColor = TextWhite
                            )
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Hineinzoomen")
                        }
                        FilledTonalIconButton(
                            onClick = { zoom = (zoom - 0.35f).coerceAtLeast(0.8f) },
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = ForestSurface.copy(alpha = 0.92f),
                                contentColor = TextWhite
                            )
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Herauszoomen")
                        }
                        FilledTonalIconButton(
                            onClick = {
                                zoom = 1f
                                panOffset = Offset.Zero
                            },
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = ForestSurface.copy(alpha = 0.92f),
                                contentColor = EmeraldPrimary
                            )
                        ) {
                            Icon(Icons.Rounded.MyLocation, contentDescription = "Auf Saalfeld zentrieren")
                        }
                    }
                }
            }

            // Ausgewählter Fundort-Steckbrief
            selectedSighting?.let { sighting ->
                val birdItem = birdsById[sighting.speciesId]
                val owner = if (sighting.userId == currentUserId) "Deine Sichtung"
                else "Freigabe von ${profileById[sighting.userId]?.username ?: "Freund"}"

                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = ForestElevated),
                    border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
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
                            Text(
                                text = "${sighting.count}× ${birdItem?.species?.germanName ?: sighting.speciesId}",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextWhite
                            )
                            birdItem?.species?.let { RarityBadge(rarity = it.rarity, compact = true) }
                        }
                        Text(
                            text = "$owner · ${sighting.locationLabel} · ${dateFmt.format(Date(sighting.observedAtMillis))}",
                            style = MaterialTheme.typography.bodySmall,
                            color = EmeraldPrimary
                        )
                        if (sighting.note.isNotBlank()) {
                            Text(
                                text = sighting.note,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSage
                            )
                        }
                        if (birdItem != null) {
                            Button(
                                onClick = { onOpenSpeciesDetail(birdItem) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmeraldPrimary,
                                    contentColor = ForestDeep
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text("Steckbrief öffnen", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Orientierungspunkte in Thüringen
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = ForestSurface),
                border = BorderStroke(1.dp, ForestOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Bekannte Beobachtungsorte",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextWhite
                    )
                    ThuringiaGeo.landmarks.take(5).forEach { lm ->
                        val countAtSpot = pins.count {
                            val dLat = it.lat - lm.lat
                            val dLon = it.lon - lm.lon
                            dLat * dLat + dLon * dLon < 0.004
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(ForestElevated)
                                .clickable {
                                    zoom = 1.55f
                                    val (nx, ny) = com.example.ui.components.MapProjection.latLonToNormalized(lm.lat, lm.lon)
                                    panOffset = Offset((0.5f - nx) * 320f, (0.5f - ny) * 240f)
                                }
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(lm.name, style = MaterialTheme.typography.bodyMedium, color = TextWhite)
                            Text(
                                text = "$countAtSpot Funde",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (countAtSpot > 0) CrownGold else TextSage
                            )
                        }
                    }
                }
            }
        }
    }
}
