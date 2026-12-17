package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.BirdSpecies
import com.example.data.model.BirdWithProgress
import com.example.data.model.SightingEntry
import com.example.data.model.TimeWindows
import com.example.ui.components.ForestBackdrop
import com.example.ui.components.RarityBadge
import com.example.ui.components.SightingDraftResult
import com.example.ui.components.SightingEditorDialog
import com.example.ui.theme.CrownGold
import com.example.ui.theme.EmeraldDarkContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ForestElevated
import com.example.ui.theme.ForestOutline
import com.example.ui.theme.ForestSurface
import com.example.ui.theme.MintOnContainer
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSage
import com.example.ui.theme.TextWhite
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class HistoryFilter(val label: String) {
    ALL("Alle"),
    TODAY("Heute"),
    WEEK("Diese Woche"),
    MAPPED("Mit Fundort")
}

@Composable
fun SightingsHistoryScreen(
    sightings: List<SightingEntry>,
    allBirds: List<BirdWithProgress>,
    onCreateSighting: ((BirdSpecies, SightingDraftResult) -> Unit)? = null,
    onUpdateSighting: (String, SightingDraftResult) -> Unit,
    onDeleteSighting: (String) -> Unit,
    onOpenSpeciesDetail: (BirdWithProgress) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    var filter by remember { mutableStateOf(HistoryFilter.ALL) }
    var editingPair by remember { mutableStateOf<Pair<SightingEntry, BirdSpecies>?>(null) }
    var showCreateSpeciesPicker by remember { mutableStateOf(false) }
    var creatingForSpecies by remember { mutableStateOf<BirdSpecies?>(null) }

    val birdsById = remember(allBirds) { allBirds.associateBy { it.species.id } }
    val dateFmt = remember { SimpleDateFormat("dd.MM.yyyy · HH:mm", Locale.GERMANY) }

    val filteredSightings = remember(sightings, filter) {
        val now = System.currentTimeMillis()
        when (filter) {
            HistoryFilter.ALL -> sightings
            HistoryFilter.TODAY -> sightings.filter { TimeWindows.isToday(it.observedAtMillis, now) }
            HistoryFilter.WEEK -> sightings.filter { TimeWindows.isThisWeek(it.observedAtMillis, now) }
            HistoryFilter.MAPPED -> sightings.filter { it.latitude != null && it.longitude != null }
        }
    }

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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Beobachtungshistorie",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextWhite
                        )
                        Text(
                            text = "${filteredSightings.size} Einträge · Zum Bearbeiten antippen",
                            style = MaterialTheme.typography.bodySmall,
                            color = EmeraldPrimary
                        )
                    }
                    if (onCreateSighting != null && allBirds.isNotEmpty()) {
                        Button(
                            onClick = { showCreateSpeciesPicker = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldPrimary,
                                contentColor = com.example.ui.theme.ForestDeep
                            ),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Neu", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HistoryFilter.entries.forEach { item ->
                        FilterChip(
                            selected = filter == item,
                            onClick = { filter = item },
                            label = { Text(item.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EmeraldDarkContainer,
                                selectedLabelColor = MintOnContainer,
                                containerColor = ForestSurface,
                                labelColor = TextSage
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                if (filteredSightings.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                tint = TextMuted,
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = "Noch keine Beobachtungen für diesen Filter vorhanden.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = TextSage
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredSightings, key = { it.id }) { entry ->
                            val birdWithProgress = birdsById[entry.speciesId]
                            val species = birdWithProgress?.species
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = ForestSurface),
                                border = BorderStroke(1.dp, ForestOutline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable {
                                        if (species != null) {
                                            editingPair = entry to species
                                        }
                                    }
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
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = "${entry.count}×",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = CrownGold,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                            Text(
                                                text = species?.germanName ?: entry.speciesId,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = TextWhite,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .clickable(enabled = birdWithProgress != null) {
                                                        if (birdWithProgress != null) {
                                                            onOpenSpeciesDetail(birdWithProgress)
                                                        }
                                                    }
                                            )
                                        }

                                        if (species != null) {
                                            RarityBadge(rarity = species.rarity, compact = true)
                                        }

                                        Text(
                                            text = dateFmt.format(Date(entry.observedAtMillis)),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSage
                                        )

                                        Surface(
                                            color = ForestElevated,
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.LocationOn,
                                                    contentDescription = null,
                                                    tint = if (entry.latitude != null) EmeraldPrimary else TextMuted,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = entry.locationLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (entry.latitude != null) EmeraldPrimary else TextSage
                                                )
                                            }
                                        }

                                        if (entry.note.isNotBlank()) {
                                            Text(
                                                text = entry.note,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextSage
                                            )
                                        }
                                    }

                                    IconButton(
                                        onClick = {
                                            if (species != null) {
                                                editingPair = entry to species
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = "Beobachtung bearbeiten",
                                            tint = EmeraldPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingPair?.let { (entry, species) ->
        SightingEditorDialog(
            species = species,
            isEditing = true,
            initialCount = entry.count,
            initialObservedAtMillis = entry.observedAtMillis,
            initialLat = entry.latitude,
            initialLon = entry.longitude,
            initialLocationLabel = entry.locationLabel,
            initialNote = entry.note,
            onDismiss = { editingPair = null },
            onSave = { draft ->
                editingPair = null
                onUpdateSighting(entry.id, draft)
            },
            onDelete = {
                editingPair = null
                onDeleteSighting(entry.id)
            }
        )
    }

    if (showCreateSpeciesPicker) {
        var speciesQuery by remember { mutableStateOf("") }
        val filteredSpecies = remember(allBirds, speciesQuery) {
            val q = speciesQuery.trim().lowercase()
            val list = if (q.isEmpty()) {
                allBirds.map { it.species }
            } else {
                allBirds.map { it.species }.filter {
                    it.germanName.lowercase().contains(q) ||
                        it.scientificName.lowercase().contains(q) ||
                        it.family.lowercase().contains(q)
                }
            }
            list.take(60)
        }
        AlertDialog(
            onDismissRequest = { showCreateSpeciesPicker = false },
            containerColor = ForestSurface,
            title = { Text("Vogelart wählen", color = TextWhite) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = speciesQuery,
                        onValueChange = { speciesQuery = it },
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
                                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                    Text(sp.germanName, style = MaterialTheme.typography.titleSmall, color = TextWhite)
                                    Text(
                                        text = "${sp.scientificName} · ${sp.family}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSage
                                    )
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
        SightingEditorDialog(
            species = sp,
            isEditing = false,
            onDismiss = { creatingForSpecies = null },
            onSave = { draft ->
                creatingForSpecies = null
                onCreateSighting?.invoke(sp, draft)
            }
        )
    }
}
