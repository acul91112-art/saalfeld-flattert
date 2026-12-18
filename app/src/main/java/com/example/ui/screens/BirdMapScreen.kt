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

import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import com.example.data.model.BirdSpecies
import com.example.ui.components.MapLocationPickerDialog
import com.example.ui.components.SightingDraftResult
import com.example.ui.components.SightingEditorDialog
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.SatelliteAlt
import androidx.compose.runtime.mutableIntStateOf
import com.example.ui.components.SatelliteMapView
import com.example.ui.components.WebMercatorProjection
import com.example.ui.viewmodel.matchesBirdQuery
import com.example.ui.viewmodel.rankBirdsByQuery

@Composable
fun BirdMapScreen(
    currentUserId: String,
    mapSightings: List<SightingEntry>,
    unmappedSightings: List<SightingEntry> = emptyList(),
    allBirds: List<BirdWithProgress>,
    profiles: List<PublicBirdProfile>,
    shareLocationEnabled: Boolean,
    onToggleShareLocation: (Boolean) -> Unit,
    onOpenSpeciesDetail: (BirdWithProgress) -> Unit,
    onCreateSighting: ((BirdSpecies, SightingDraftResult) -> Unit)? = null,
    onUpdateSighting: ((String, SightingDraftResult) -> Unit)? = null,
    onDeleteSighting: ((String) -> Unit)? = null,
    contentPadding: PaddingValues
) {
    var speciesFilter by remember { mutableStateOf(TextFieldValue("")) }
    var onlyMine by remember { mutableStateOf(false) }
    var selectedRarity by remember { mutableStateOf<Int?>(null) }
    var selectedPinId by remember { mutableStateOf<String?>(null) }
    var tappedLatLon by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var useSatellite by remember { mutableStateOf(true) }
    var mapCenterLat by remember { mutableStateOf(ThuringiaGeo.DEFAULT_LAT) }
    var mapCenterLon by remember { mutableStateOf(ThuringiaGeo.DEFAULT_LON) }
    var satelliteZoom by remember { mutableIntStateOf(12) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var canvasSize by remember { mutableStateOf(IntSize(600, 340)) }

    var showCreateSpeciesPicker by remember { mutableStateOf(false) }
    var creatingForSpecies by remember { mutableStateOf<BirdSpecies?>(null) }
    var editingSighting by remember { mutableStateOf<Pair<SightingEntry, BirdSpecies>?>(null) }
    var placingUnmappedSighting by remember { mutableStateOf<SightingEntry?>(null) }

    val birdsById = remember(allBirds) { allBirds.associateBy { it.species.id } }
    val profileById = remember(profiles) { profiles.associateBy { it.userId } }
    val dateFmt = remember { SimpleDateFormat("dd.MM.yyyy · HH:mm", Locale.GERMANY) }

    val pins = remember(mapSightings, birdsById, profileById, speciesFilter.text, onlyMine, selectedRarity, currentUserId) {
        mapSightings.mapNotNull { entry ->
            val lat = entry.latitude ?: return@mapNotNull null
            val lon = entry.longitude ?: return@mapNotNull null
            val isMine = entry.userId == currentUserId
            if (onlyMine && !isMine) return@mapNotNull null

            val bird = birdsById[entry.speciesId]?.species ?: return@mapNotNull null
            if (selectedRarity != null && bird.rarity != selectedRarity) return@mapNotNull null
            if (!matchesBirdQuery(bird, speciesFilter.text)) {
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (useSatellite) "Satellitenkarte Saalfeld" else "Saalfeld Naturkarte",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextWhite
                    )
                    Text(
                        text = "${pins.size} Fundort(e) · Karte antippen zum Setzen",
                        style = MaterialTheme.typography.bodySmall,
                        color = EmeraldPrimary
                    )
                }
                if (onCreateSighting != null && allBirds.isNotEmpty()) {
                    Button(
                        onClick = { showCreateSpeciesPicker = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldPrimary,
                            contentColor = ForestDeep
                        ),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("map_add_sighting_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Fundort", fontWeight = FontWeight.Bold)
                    }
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
                    selected = useSatellite,
                    onClick = { useSatellite = true },
                    leadingIcon = { Icon(Icons.Rounded.SatelliteAlt, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Satellit") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = EmeraldDarkContainer,
                        selectedLabelColor = MintOnContainer,
                        containerColor = ForestSurface,
                        labelColor = TextSage
                    ),
                    modifier = Modifier.testTag("map_mode_satellite")
                )
                FilterChip(
                    selected = !useSatellite,
                    onClick = { useSatellite = false },
                    leadingIcon = { Icon(Icons.Rounded.Layers, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Naturkarte") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = EmeraldDarkContainer,
                        selectedLabelColor = MintOnContainer,
                        containerColor = ForestSurface,
                        labelColor = TextSage
                    ),
                    modifier = Modifier.testTag("map_mode_vector")
                )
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
                        .onSizeChanged { canvasSize = it }
                        .then(
                            if (!useSatellite) {
                                Modifier.pointerInput(zoom) {
                                    detectDragGestures { change, dragAmount ->
                                        change.consume()
                                        val maxPanX = (size.width * 0.48f * zoom).coerceAtLeast(180f)
                                        val maxPanY = (size.height * 0.48f * zoom).coerceAtLeast(140f)
                                        panOffset = Offset(
                                            x = (panOffset.x + dragAmount.x).coerceIn(-maxPanX, maxPanX),
                                            y = (panOffset.y + dragAmount.y).coerceIn(-maxPanY, maxPanY)
                                        )
                                    }
                                }
                            } else Modifier
                        )
                ) {
                    if (useSatellite) {
                        SatelliteMapView(
                            centerLat = mapCenterLat,
                            centerLon = mapCenterLon,
                            zoom = satelliteZoom,
                            pins = pins,
                            selectedPinId = selectedPinId,
                            pickedLatLon = tappedLatLon,
                            onCenterChange = { lat, lon ->
                                mapCenterLat = lat
                                mapCenterLon = lon
                            },
                            onMapTapLatLon = if (onCreateSighting != null) { lat, lon ->
                                selectedPinId = null
                                tappedLatLon = lat to lon
                            } else null,
                            onPinTap = { pin ->
                                tappedLatLon = null
                                selectedPinId = pin.id
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        ThuringiaMapCanvas(
                            pins = pins,
                            selectedPinId = selectedPinId,
                            pickedLatLon = tappedLatLon,
                            zoom = zoom,
                            panOffset = panOffset,
                            onMapTapLatLon = if (onCreateSighting != null) { lat, lon ->
                                selectedPinId = null
                                tappedLatLon = lat to lon
                            } else null,
                            onPinTap = { pin ->
                                tappedLatLon = null
                                selectedPinId = pin.id
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }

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
                                text = if (useSatellite) "Satellit · Zoom $satelliteZoom" else "Saale · Hohenwarte · Thüringer Wald",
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
                            onClick = {
                                if (useSatellite) {
                                    satelliteZoom = (satelliteZoom + 1).coerceAtMost(WebMercatorProjection.MAX_ZOOM)
                                } else {
                                    zoom = (zoom + 0.35f).coerceAtMost(2.8f)
                                }
                            },
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = ForestSurface.copy(alpha = 0.92f),
                                contentColor = TextWhite
                            )
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Hineinzoomen")
                        }
                        FilledTonalIconButton(
                            onClick = {
                                if (useSatellite) {
                                    satelliteZoom = (satelliteZoom - 1).coerceAtLeast(WebMercatorProjection.MIN_ZOOM)
                                } else {
                                    zoom = (zoom - 0.35f).coerceAtLeast(0.8f)
                                }
                            },
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = ForestSurface.copy(alpha = 0.92f),
                                contentColor = TextWhite
                            )
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Herauszoomen")
                        }
                        FilledTonalIconButton(
                            onClick = {
                                if (useSatellite) {
                                    mapCenterLat = ThuringiaGeo.DEFAULT_LAT
                                    mapCenterLon = ThuringiaGeo.DEFAULT_LON
                                    satelliteZoom = 12
                                } else {
                                    zoom = 1f
                                    panOffset = Offset.Zero
                                }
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

            // Leiste nach Tippen auf einen freien Kartenpunkt
            tappedLatLon?.let { (lat, lon) ->
                val spotLabel = remember(lat, lon) { ThuringiaGeo.nearestLandmarkLabel(lat, lon) }
                Surface(
                    color = ForestElevated,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, CrownGold.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = spotLabel,
                                style = MaterialTheme.typography.titleSmall,
                                color = CrownGold
                            )
                            Text(
                                text = String.format(Locale.US, "%.4f, %.4f", lat, lon),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSage
                            )
                        }
                        if (onCreateSighting != null) {
                            Button(
                                onClick = { showCreateSpeciesPicker = true },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmeraldPrimary,
                                    contentColor = ForestDeep
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Hier eintragen", fontWeight = FontWeight.Bold)
                            }
                        }
                        IconButton(onClick = { tappedLatLon = null }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Auswahl löschen", tint = TextSage)
                        }
                    }
                }
            }

            // Ausgewählter Fundort-Steckbrief
            selectedSighting?.let { sighting ->
                val birdItem = birdsById[sighting.speciesId]
                val isMine = sighting.userId == currentUserId
                val owner = if (isMine) "Deine Sichtung"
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (birdItem != null) {
                                Button(
                                    onClick = { onOpenSpeciesDetail(birdItem) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = EmeraldPrimary,
                                        contentColor = ForestDeep
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Text("Steckbrief", fontWeight = FontWeight.Bold)
                                }
                            }
                            if (isMine && birdItem != null && onUpdateSighting != null) {
                                OutlinedButton(
                                    onClick = { editingSighting = sighting to birdItem.species },
                                    border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.7f)),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Bearbeiten", color = EmeraldPrimary)
                                }
                            }
                        }
                    }
                }
            }

            // Sichtungen ohne Kartenpunkt direkt zuordnen
            if (unmappedSightings.isNotEmpty() && onUpdateSighting != null) {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = ForestSurface),
                    border = BorderStroke(1.dp, CrownGold.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Noch ohne Kartenpunkt (${unmappedSightings.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = CrownGold
                        )
                        Text(
                            text = "Diese Beobachtungen wurden über „+“ oder Fotos gespeichert. Tippe eine Zeile an, um sie auf der Karte zu platzieren.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSage
                        )
                        unmappedSightings.take(8).forEach { entry ->
                            val species = birdsById[entry.speciesId]?.species
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(ForestElevated)
                                    .clickable { placingUnmappedSighting = entry }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = CrownGold, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = "${entry.count}× ${species?.germanName ?: entry.speciesId}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextWhite
                                    )
                                }
                                Text(
                                    text = "Verorten",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EmeraldPrimary,
                                    fontWeight = FontWeight.Bold
                                )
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
                    ThuringiaGeo.landmarks.forEach { lm ->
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
                                    if (useSatellite) {
                                        mapCenterLat = lm.lat
                                        mapCenterLon = lm.lon
                                        satelliteZoom = 14
                                    } else {
                                        val targetZoom = 1.65f
                                        zoom = targetZoom
                                        val (nx, ny) = com.example.ui.components.MapProjection.latLonToNormalized(lm.lat, lm.lon)
                                        val w = canvasSize.width.toFloat().coerceAtLeast(1f)
                                        val h = canvasSize.height.toFloat().coerceAtLeast(1f)
                                        panOffset = Offset(
                                            x = (0.5f - nx) * w * targetZoom,
                                            y = (0.5f - ny) * h * targetZoom
                                        )
                                    }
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

    if (showCreateSpeciesPicker) {
        var pickerQuery by remember { mutableStateOf("") }
        val filteredSpecies = remember(allBirds, pickerQuery) {
            rankBirdsByQuery(allBirds.map { it.species }, pickerQuery).take(80)
        }
        AlertDialog(
            onDismissRequest = { showCreateSpeciesPicker = false },
            containerColor = ForestSurface,
            title = { Text("Vogelart für Fundort wählen", color = TextWhite) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = pickerQuery,
                        onValueChange = { pickerQuery = it },
                        placeholder = { Text("Art suchen...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = EmeraldPrimary) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = EmeraldPrimary,
                            unfocusedBorderColor = ForestOutline,
                            focusedTextColor = TextWhite,
                            unfocusedTextColor = TextWhite
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 300.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filteredSpecies, key = { it.id }) { sp ->
                            Surface(
                                color = ForestElevated,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, ForestOutline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        showCreateSpeciesPicker = false
                                        creatingForSpecies = sp
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(sp.germanName, style = MaterialTheme.typography.titleSmall, color = TextWhite)
                                        Text(sp.family, style = MaterialTheme.typography.bodySmall, color = TextSage)
                                    }
                                    RarityBadge(rarity = sp.rarity, compact = true)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCreateSpeciesPicker = false }) {
                    Text("Abbrechen", color = TextSage)
                }
            }
        )
    }

    creatingForSpecies?.let { sp ->
        val latLon = tappedLatLon ?: (ThuringiaGeo.DEFAULT_LAT to ThuringiaGeo.DEFAULT_LON)
        SightingEditorDialog(
            species = sp,
            isEditing = false,
            initialLat = latLon.first,
            initialLon = latLon.second,
            initialLocationLabel = ThuringiaGeo.nearestLandmarkLabel(latLon.first, latLon.second),
            onDismiss = { creatingForSpecies = null },
            onSave = { draft ->
                creatingForSpecies = null
                tappedLatLon = null
                onCreateSighting?.invoke(sp, draft)
            }
        )
    }

    editingSighting?.let { (entry, species) ->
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
                onUpdateSighting?.invoke(entry.id, draft)
            },
            onDelete = {
                editingSighting = null
                selectedPinId = null
                onDeleteSighting?.invoke(entry.id)
            }
        )
    }

    placingUnmappedSighting?.let { entry ->
        val initLatLon = tappedLatLon ?: (ThuringiaGeo.DEFAULT_LAT to ThuringiaGeo.DEFAULT_LON)
        MapLocationPickerDialog(
            initialLat = initLatLon.first,
            initialLon = initLatLon.second,
            onDismiss = { placingUnmappedSighting = null },
            onClearLocation = { placingUnmappedSighting = null },
            onConfirmLocation = { lat, lon, label ->
                placingUnmappedSighting = null
                tappedLatLon = null
                onUpdateSighting?.invoke(
                    entry.id,
                    SightingDraftResult(
                        count = entry.count,
                        observedAtMillis = entry.observedAtMillis,
                        latitude = lat,
                        longitude = lon,
                        locationLabel = label,
                        note = entry.note
                    )
                )
            }
        )
    }
}
