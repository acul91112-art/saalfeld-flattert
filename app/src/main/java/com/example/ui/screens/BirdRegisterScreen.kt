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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.BirdSpecies
import com.example.data.model.BirdWithProgress
import com.example.data.model.SavedBirdPhoto
import com.example.ui.components.BirdPhotoCardImage
import com.example.ui.components.RarityBadge
import com.example.ui.theme.CrownGold
import com.example.ui.theme.EmeraldDarkContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ForestOutline
import com.example.ui.theme.ForestElevated
import com.example.ui.theme.ForestSurface
import com.example.ui.theme.MintOnContainer
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSage
import com.example.ui.theme.TextWhite
import com.example.ui.theme.rarityColor
import com.example.ui.viewmodel.DiscoveryFilter

@Composable
fun BirdRegisterScreen(
    birds: List<BirdWithProgress>,
    totalCatalogCount: Int,
    userPhotos: List<SavedBirdPhoto>,
    searchQuery: String,
    selectedRarity: Int?,
    selectedFamily: String? = null,
    availableFamilies: List<String> = emptyList(),
    discoveryFilter: DiscoveryFilter,
    onSearchQueryChange: (String) -> Unit,
    onToggleRarity: (Int?) -> Unit,
    onSelectFamily: (String?) -> Unit = {},
    onDiscoveryFilterChange: (DiscoveryFilter) -> Unit,
    onResetFilters: () -> Unit = {},
    onRequestImage: (BirdSpecies) -> Unit,
    onOpenSpeciesDetail: (BirdWithProgress) -> Unit,
    onRecordSighting: (BirdSpecies, Int) -> Unit,
    onBack: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp)
) {
    if (onBack != null) {
        BackHandler { onBack() }
    }

    var showSourcesDialog by remember { mutableStateOf(false) }
    var showFamilyDialog by remember { mutableStateOf(false) }
    var queryField by remember { mutableStateOf(TextFieldValue(searchQuery)) }
    val photoCountsBySpecies = remember(userPhotos) {
        userPhotos.mapNotNull { it.speciesId }.groupingBy { it }.eachCount()
    }

    LaunchedEffect(searchQuery) {
        if (queryField.text != searchQuery) {
            queryField = TextFieldValue(
                text = searchQuery,
                selection = TextRange(searchQuery.length)
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(modifier = Modifier.widthIn(max = 720.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (onBack != null) 8.dp else 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onBack != null) {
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
                    }
                    Column {
                        Text(
                            text = "Vogelalbum Thüringen",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextWhite
                        )
                        Text(
                            text = "${birds.size} von $totalCatalogCount Arten · Für Details antippen",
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

            OutlinedTextField(
                value = queryField,
                onValueChange = { next ->
                    queryField = next
                    if (next.text != searchQuery) {
                        onSearchQueryChange(next.text)
                    }
                },
                placeholder = { Text("Art, Familie oder Lebensraum suchen...") },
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

                if (availableFamilies.isNotEmpty()) {
                    FilterChip(
                        selected = selectedFamily != null,
                        onClick = { showFamilyDialog = true },
                        label = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(selectedFamily ?: "Familie")
                                Icon(
                                    imageVector = Icons.Rounded.ArrowDropDown,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.FilterList,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = EmeraldDarkContainer,
                            selectedLabelColor = MintOnContainer,
                            containerColor = ForestSurface,
                            labelColor = TextSage
                        ),
                        modifier = Modifier.testTag("register_family_filter")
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
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Keine Thüringer Vogelart für diesen Filter gefunden.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextSage
                        )
                        if (searchQuery.isNotBlank() || selectedRarity != null || selectedFamily != null || discoveryFilter != DiscoveryFilter.ALL) {
                            OutlinedButton(
                                onClick = {
                                    queryField = TextFieldValue("")
                                    onResetFilters()
                                },
                                border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.65f)),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Filter zurücksetzen", color = EmeraldPrimary)
                            }
                        }
                    }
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
                            photoCount = photoCountsBySpecies[item.species.id] ?: 0,
                            onRequestImage = onRequestImage,
                            onQuickAddOne = { onRecordSighting(item.species, 1) },
                            onClick = { onOpenSpeciesDetail(item) }
                        )
                    }
                }
            }
        }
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
                        text = "Vogelfotos: Echte Naturaufnahmen aller 340 Arten stammen aus Wikipedia / Wikimedia Commons und sind für schnellen Offline-Zugriff direkt in der App hinterlegt.",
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

    if (showFamilyDialog) {
        var familySearch by remember { mutableStateOf("") }
        val filteredFamilies = remember(availableFamilies, familySearch) {
            val q = familySearch.trim().lowercase()
            if (q.isEmpty()) availableFamilies
            else availableFamilies.filter { it.lowercase().contains(q) }
        }
        AlertDialog(
            onDismissRequest = { showFamilyDialog = false },
            containerColor = ForestSurface,
            title = { Text("Vogelfamilie filtern", color = TextWhite) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = familySearch,
                        onValueChange = { familySearch = it },
                        placeholder = { Text("Familie suchen...") },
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
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        item {
                            val allSelected = selectedFamily == null
                            Surface(
                                color = if (allSelected) EmeraldDarkContainer else ForestElevated,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, if (allSelected) EmeraldPrimary else ForestOutline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onSelectFamily(null)
                                        showFamilyDialog = false
                                    }
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    Text(
                                        text = "Alle Familien (${availableFamilies.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (allSelected) MintOnContainer else TextWhite
                                    )
                                }
                            }
                        }
                        items(filteredFamilies, key = { it }) { fam ->
                            val isSelected = selectedFamily == fam
                            Surface(
                                color = if (isSelected) EmeraldDarkContainer else ForestElevated,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, if (isSelected) EmeraldPrimary else ForestOutline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onSelectFamily(fam)
                                        showFamilyDialog = false
                                    }
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    Text(
                                        text = fam,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (isSelected) MintOnContainer else TextWhite
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFamilyDialog = false }) {
                    Text("Schließen", color = EmeraldPrimary)
                }
            }
        )
    }
}

@Composable
private fun BirdRegisterRowCard(
    item: BirdWithProgress,
    photoCount: Int,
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
                    if (photoCount > 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhotoCamera,
                                contentDescription = "$photoCount eigene Fotos",
                                tint = EmeraldPrimary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = photoCount.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldPrimary
                            )
                        }
                    }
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
