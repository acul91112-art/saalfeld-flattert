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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.BirdSpecies
import com.example.data.model.BirdWithProgress
import com.example.data.model.rarityDescription
import com.example.ui.components.BirdPhotoCardImage
import com.example.ui.components.ForestBackdrop
import com.example.ui.components.RarityBadge
import com.example.ui.components.SightingCountStepper
import com.example.ui.theme.CrownGold
import com.example.ui.theme.EmeraldDarkContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ForestDeep
import com.example.ui.theme.ForestElevated
import com.example.ui.theme.ForestOutline
import com.example.ui.theme.ForestSurface
import com.example.ui.theme.MintOnContainer
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSage
import com.example.ui.theme.TextWhite
import com.example.ui.theme.rarityColor
import com.example.ui.viewmodel.DiscoveryFilter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BirdRegisterScreen(
    birds: List<BirdWithProgress>,
    totalCatalogCount: Int,
    searchQuery: String,
    selectedRarity: Int?,
    discoveryFilter: DiscoveryFilter,
    onSearchQueryChange: (String) -> Unit,
    onToggleRarity: (Int?) -> Unit,
    onDiscoveryFilterChange: (DiscoveryFilter) -> Unit,
    onRequestImage: (BirdSpecies) -> Unit,
    onRecordSighting: (BirdSpecies, Int) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    var selectedBird by remember { mutableStateOf<BirdWithProgress?>(null) }
    var showSourcesDialog by remember { mutableStateOf(false) }
    var queryField by remember { mutableStateOf(TextFieldValue(searchQuery)) }

    LaunchedEffect(searchQuery) {
        if (queryField.text != searchQuery) {
            queryField = TextFieldValue(
                text = searchQuery,
                selection = TextRange(searchQuery.length)
            )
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
                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("register_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Zurück zur Startseite",
                                tint = TextWhite
                            )
                        }
                        Column {
                            Text(
                                text = "Thüringer Vogelregister",
                                style = MaterialTheme.typography.titleLarge,
                                color = TextWhite
                            )
                            Text(
                                text = "${birds.size} von $totalCatalogCount Arten angezeigt",
                                style = MaterialTheme.typography.bodySmall,
                                color = EmeraldPrimary
                            )
                        }
                    }

                    IconButton(onClick = { showSourcesDialog = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = "Bildquellen und Lizenzen anzeigen",
                            tint = TextSage
                        )
                    }
                }

                // Suchleiste
                OutlinedTextField(
                    value = queryField,
                    onValueChange = { next ->
                        queryField = next
                        if (next.text != searchQuery) {
                            onSearchQueryChange(next.text)
                        }
                    },
                    placeholder = { Text("Vogelart, lateinischen Namen oder Familie suchen...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = EmeraldPrimary
                        )
                    },
                    trailingIcon = {
                        if (queryField.text.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    queryField = TextFieldValue("")
                                    onSearchQueryChange("")
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Suche leeren",
                                    tint = TextSage
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = EmeraldPrimary,
                        unfocusedBorderColor = ForestOutline,
                        focusedContainerColor = ForestSurface,
                        unfocusedContainerColor = ForestSurface,
                        focusedTextColor = TextWhite,
                        unfocusedTextColor = TextWhite
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("register_search_input")
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Entdeckungsstatus-Filter
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DiscoveryFilter.entries.forEach { filter ->
                        val selected = discoveryFilter == filter
                        FilterChip(
                            selected = selected,
                            onClick = { onDiscoveryFilterChange(filter) },
                            label = { Text(filter.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EmeraldDarkContainer,
                                selectedLabelColor = MintOnContainer,
                                containerColor = ForestSurface,
                                labelColor = TextSage
                            )
                        )
                    }

                    (1..5).forEach { rarity ->
                        val selected = selectedRarity == rarity
                        val color = rarityColor(rarity)
                        FilterChip(
                            selected = selected,
                            onClick = { onToggleRarity(rarity) },
                            label = { Text("Stufe $rarity") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = color.copy(alpha = 0.25f),
                                selectedLabelColor = color,
                                containerColor = ForestSurface,
                                labelColor = TextSage
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                if (birds.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Keine Thüringer Vogelart für diesen Filter gefunden.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextSage
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(birds, key = { it.species.id }) { item ->
                            BirdRegisterRowCard(
                                item = item,
                                onRequestImage = onRequestImage,
                                onQuickAddOne = { onRecordSighting(item.species, 1) },
                                onClick = { selectedBird = item }
                            )
                        }
                    }
                }
            }
        }
    }

    selectedBird?.let { currentSelection ->
        val latest = birds.firstOrNull { it.species.id == currentSelection.species.id } ?: currentSelection
        SpeciesDetailSheet(
            item = latest,
            onRequestImage = onRequestImage,
            onDismiss = { selectedBird = null },
            onConfirmCount = { count ->
                onRecordSighting(latest.species, count)
                selectedBird = null
            }
        )
    }

    if (showSourcesDialog) {
        AlertDialog(
            onDismissRequest = { showSourcesDialog = false },
            containerColor = ForestSurface,
            title = { Text("Bildquellen & Datengrundlage", color = TextWhite) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Artenliste: Basierend auf der dokumentierten Thüringer Avifauna (Brutvögel, Durchzügler und seltene Gäste in Thüringen).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextWhite
                    )
                    Text(
                        text = "Vogelfotos: Echte Naturaufnahmen werden über die offene Wikipedia / Wikimedia Commons REST-API anhand der wissenschaftlichen Artnamen geladen und stehen unter freien Lizenzen (CC BY / CC BY-SA / Public Domain). Geladene Fotos werden lokal zwischengespeichert.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSage
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showSourcesDialog = false }) {
                    Text("Verstanden", color = EmeraldPrimary)
                }
            }
        )
    }
}

@Composable
private fun BirdRegisterRowCard(
    item: BirdWithProgress,
    onRequestImage: (BirdSpecies) -> Unit,
    onQuickAddOne: () -> Unit,
    onClick: () -> Unit
) {
    val species = item.species
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (item.discovered) ForestElevated else ForestSurface
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (item.discovered) EmeraldPrimary.copy(alpha = 0.55f) else ForestOutline
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BirdPhotoCardImage(
                species = species,
                onRequestImage = onRequestImage,
                modifier = Modifier.size(76.dp)
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (item.discovered) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = if (item.discovered) "Bereits entdeckt" else "Noch nicht entdeckt",
                        tint = if (item.discovered) EmeraldPrimary else TextMuted,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = species.germanName,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Text(
                    text = species.scientificName,
                    style = MaterialTheme.typography.bodySmall,
                    fontStyle = FontStyle.Italic,
                    color = TextSage,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RarityBadge(rarity = species.rarity, compact = true)
                    Text(
                        text = if (item.count > 0) "${item.count}× gezählt" else "Unentdeckt",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (item.count > 0) CrownGold else TextMuted,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            FilledTonalIconButton(
                onClick = onQuickAddOne,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = EmeraldPrimary.copy(alpha = 0.22f),
                    contentColor = EmeraldPrimary
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "1 ${species.germanName} hinzufügen"
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SpeciesDetailSheet(
    item: BirdWithProgress,
    onRequestImage: (BirdSpecies) -> Unit,
    onDismiss: () -> Unit,
    onConfirmCount: (Int) -> Unit
) {
    val species = item.species
    var countText by remember(species.id) { mutableStateOf("1") }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ForestSurface,
        contentColor = TextWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BirdPhotoCardImage(
                    species = species,
                    onRequestImage = onRequestImage,
                    modifier = Modifier.size(104.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = species.germanName,
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextWhite
                    )
                    Text(
                        text = "${species.scientificName} · ${species.family}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontStyle = FontStyle.Italic,
                        color = TextSage
                    )
                    RarityBadge(rarity = species.rarity, compact = false)
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ForestElevated,
                border = BorderStroke(1.dp, ForestOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = rarityDescription(species.rarity),
                        style = MaterialTheme.typography.labelLarge,
                        color = rarityColor(species.rarity)
                    )
                    Text(
                        text = "Vorkommen: ${species.habitat}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextWhite
                    )
                    Text(
                        text = "Status: ${if (item.discovered) "Entdeckt (${item.count}× beobachtet)" else "Noch nicht entdeckt"}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (item.discovered) EmeraldPrimary else TextSage
                    )
                    Text(
                        text = "Punkte: ${species.pointsPerBird} Pkt pro Vogel (+${species.firstDiscoveryBonus} Erstentdecker-Bonus)",
                        style = MaterialTheme.typography.bodySmall,
                        color = CrownGold
                    )
                    Text(
                        text = "Bildquelle: ${species.imageAttribution} · ${species.wikiArticleUrl}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }
            }

            Text(
                text = "Wie viele ${species.germanName} hast du beobachtet?",
                style = MaterialTheme.typography.titleMedium,
                color = TextWhite
            )

            SightingCountStepper(
                countText = countText,
                onCountTextChange = { countText = it }
            )

            val parsedCount = (countText.toIntOrNull() ?: 0).coerceIn(1, 10_000)
            Button(
                onClick = { onConfirmCount(parsedCount) },
                enabled = (countText.toIntOrNull() ?: 0) > 0,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldPrimary,
                    contentColor = ForestDeep
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_species_sighting_button")
            ) {
                Text(
                    text = "$parsedCount× ${species.germanName} eintragen",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}
