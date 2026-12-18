package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.BirdSpecies
import com.example.data.model.ThuringiaGeo
import com.example.ui.theme.CrownGold
import com.example.ui.theme.EmeraldDarkContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.ForestDeep
import com.example.ui.theme.ForestElevated
import com.example.ui.theme.ForestOutline
import com.example.ui.theme.ForestSurface
import com.example.ui.theme.MintOnContainer
import com.example.ui.theme.TextSage
import com.example.ui.theme.TextWhite
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class SightingDraftResult(
    val count: Int,
    val observedAtMillis: Long,
    val latitude: Double?,
    val longitude: Double?,
    val locationLabel: String,
    val note: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SightingEditorDialog(
    species: BirdSpecies,
    isEditing: Boolean,
    initialCount: Int = 1,
    initialObservedAtMillis: Long = System.currentTimeMillis(),
    initialLat: Double? = ThuringiaGeo.DEFAULT_LAT,
    initialLon: Double? = ThuringiaGeo.DEFAULT_LON,
    initialLocationLabel: String = "Saalfeld (Saale)",
    initialNote: String = "",
    onDismiss: () -> Unit,
    onSave: (SightingDraftResult) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    var countText by remember { mutableStateOf(initialCount.coerceAtLeast(1).toString()) }
    var observedAtMillis by remember { mutableLongStateOf(initialObservedAtMillis) }
    var pickedLat by remember { mutableStateOf(initialLat) }
    var pickedLon by remember { mutableStateOf(initialLon) }
    var locationLabel by remember { mutableStateOf(initialLocationLabel.ifBlank { "Saalfeld/Thüringen" }) }
    var note by remember { mutableStateOf(initialNote) }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showMapPicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val dateFormatter = remember { SimpleDateFormat("dd.MM.yyyy", Locale.GERMANY) }
    val timeFormatter = remember { SimpleDateFormat("HH:mm", Locale.GERMANY) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = ForestSurface,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, ForestOutline),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .padding(vertical = 16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isEditing) "Beobachtung bearbeiten" else "Beobachtung eintragen",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextWhite
                        )
                        Text(
                            text = species.germanName,
                            style = MaterialTheme.typography.bodyMedium,
                            color = EmeraldPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Schließen", tint = TextSage)
                    }
                }

                Text(
                    text = "Anzahl beobachteter Vögel",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextWhite
                )
                SightingCountStepper(
                    countText = countText,
                    onCountTextChange = { countText = it }
                )

                Text(
                    text = "Datum & Uhrzeit",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextWhite
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        border = BorderStroke(1.dp, ForestOutline),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Rounded.CalendarToday, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(dateFormatter.format(Date(observedAtMillis)), color = TextWhite)
                    }
                    OutlinedButton(
                        onClick = { showTimePicker = true },
                        border = BorderStroke(1.dp, ForestOutline),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Schedule, contentDescription = null, tint = CrownGold, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("${timeFormatter.format(Date(observedAtMillis))} Uhr", color = TextWhite)
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = false,
                        onClick = { observedAtMillis = System.currentTimeMillis() },
                        label = { Text("Jetzt") },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = ForestElevated,
                            labelColor = EmeraldPrimary
                        )
                    )
                    FilterChip(
                        selected = false,
                        onClick = {
                            val cal = Calendar.getInstance(Locale.GERMANY).apply {
                                add(Calendar.DAY_OF_YEAR, -1)
                            }
                            observedAtMillis = cal.timeInMillis
                        },
                        label = { Text("Gestern") },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = ForestElevated,
                            labelColor = TextSage
                        )
                    )
                }

                Text(
                    text = "Fundort",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextWhite
                )
                Surface(
                    color = ForestElevated,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, ForestOutline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = if (pickedLat != null) EmeraldPrimary else TextSage,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = locationLabel,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextWhite
                                )
                                Text(
                                    text = if (pickedLat != null && pickedLon != null) {
                                        String.format(Locale.US, "%.4f, %.4f", pickedLat, pickedLon)
                                    } else {
                                        "Kein Kartenpunkt gesetzt"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSage
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = { showMapPicker = true },
                            border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.7f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Map, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Karte", color = EmeraldPrimary)
                        }
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 240) note = it },
                    label = { Text("Notiz (optional)") },
                    placeholder = { Text("z. B. Am Saaleufer gesungen...") },
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = EmeraldPrimary,
                        unfocusedBorderColor = ForestOutline,
                        focusedContainerColor = ForestDeep,
                        unfocusedContainerColor = ForestDeep,
                        focusedTextColor = TextWhite,
                        unfocusedTextColor = TextWhite
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                val parsedCount = countText.toIntOrNull() ?: 0
                Button(
                    onClick = {
                        onSave(
                            SightingDraftResult(
                                count = parsedCount.coerceIn(1, 10_000),
                                observedAtMillis = observedAtMillis,
                                latitude = pickedLat,
                                longitude = pickedLon,
                                locationLabel = locationLabel,
                                note = note
                            )
                        )
                    },
                    enabled = parsedCount in 1..10_000,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldPrimary,
                        contentColor = ForestDeep
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isEditing) "Änderungen speichern" else "Beobachtung speichern",
                        fontWeight = FontWeight.Bold
                    )
                }

                if (isEditing && onDelete != null) {
                    OutlinedButton(
                        onClick = { showDeleteConfirm = true },
                        border = BorderStroke(1.dp, ErrorCoral.copy(alpha = 0.65f)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = null, tint = ErrorCoral)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Beobachtung löschen", color = ErrorCoral)
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = observedAtMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val selectedUtc = state.selectedDateMillis
                        if (selectedUtc != null) {
                            val prevCal = Calendar.getInstance(Locale.GERMANY).apply { timeInMillis = observedAtMillis }
                            val pickedCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = selectedUtc }
                            prevCal.set(
                                pickedCal.get(Calendar.YEAR),
                                pickedCal.get(Calendar.MONTH),
                                pickedCal.get(Calendar.DAY_OF_MONTH)
                            )
                            observedAtMillis = prevCal.timeInMillis
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Übernehmen", color = EmeraldPrimary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Abbrechen", color = TextSage)
                }
            }
        ) {
            DatePicker(state = state)
        }
    }

    if (showTimePicker) {
        val initCal = Calendar.getInstance(Locale.GERMANY).apply { timeInMillis = observedAtMillis }
        val timeState = rememberTimePickerState(
            initialHour = initCal.get(Calendar.HOUR_OF_DAY),
            initialMinute = initCal.get(Calendar.MINUTE),
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            containerColor = ForestSurface,
            title = { Text("Uhrzeit wählen", color = TextWhite) },
            text = {
                TimePicker(state = timeState)
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val cal = Calendar.getInstance(Locale.GERMANY).apply {
                            timeInMillis = observedAtMillis
                            set(Calendar.HOUR_OF_DAY, timeState.hour)
                            set(Calendar.MINUTE, timeState.minute)
                        }
                        observedAtMillis = cal.timeInMillis
                        showTimePicker = false
                    }
                ) {
                    Text("Übernehmen", color = EmeraldPrimary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text("Abbrechen", color = TextSage)
                }
            }
        )
    }

    if (showMapPicker) {
        MapLocationPickerDialog(
            initialLat = pickedLat ?: ThuringiaGeo.DEFAULT_LAT,
            initialLon = pickedLon ?: ThuringiaGeo.DEFAULT_LON,
            onDismiss = { showMapPicker = false },
            onClearLocation = {
                pickedLat = null
                pickedLon = null
                locationLabel = "Ohne genauen Fundort"
                showMapPicker = false
            },
            onConfirmLocation = { lat, lon, label ->
                pickedLat = lat
                pickedLon = lon
                locationLabel = label
                showMapPicker = false
            }
        )
    }

    if (showDeleteConfirm && onDelete != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = ForestSurface,
            title = { Text("Beobachtung löschen?", color = TextWhite) },
            text = {
                Text(
                    "Diese Beobachtung wird aus deinem Verlauf und deinen Statistiken entfernt.",
                    color = TextSage
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                    }
                ) {
                    Text("Löschen", color = ErrorCoral)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Abbrechen", color = TextSage)
                }
            }
        )
    }
}

@Composable
fun MapLocationPickerDialog(
    initialLat: Double,
    initialLon: Double,
    onDismiss: () -> Unit,
    onClearLocation: () -> Unit,
    onConfirmLocation: (Double, Double, String) -> Unit
) {
    var useSatellite by remember { mutableStateOf(true) }
    var centerLat by remember(initialLat, initialLon) { mutableStateOf(initialLat) }
    var centerLon by remember(initialLat, initialLon) { mutableStateOf(initialLon) }
    var satZoom by remember { mutableIntStateOf(13) }
    var selectedLat by remember(initialLat, initialLon) { mutableStateOf(initialLat) }
    var selectedLon by remember(initialLat, initialLon) { mutableStateOf(initialLon) }
    var resolvedLabel by remember(initialLat, initialLon) {
        mutableStateOf(ThuringiaGeo.nearestLandmarkLabel(initialLat, initialLon))
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = ForestSurface,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, ForestOutline),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .padding(vertical = 18.dp)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Fundort auf Karte wählen",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextWhite
                        )
                        Text(
                            text = "Tippe auf die Karte oder wähle einen Ort",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSage
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Schließen", tint = TextSage)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = useSatellite,
                        onClick = { useSatellite = true },
                        label = { Text("Satellit") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = EmeraldDarkContainer,
                            selectedLabelColor = MintOnContainer,
                            containerColor = ForestElevated,
                            labelColor = TextSage
                        )
                    )
                    FilterChip(
                        selected = !useSatellite,
                        onClick = { useSatellite = false },
                        label = { Text("Naturkarte") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = EmeraldDarkContainer,
                            selectedLabelColor = MintOnContainer,
                            containerColor = ForestElevated,
                            labelColor = TextSage
                        )
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(270.dp)
                        .clip(RoundedCornerShape(18.dp))
                ) {
                    if (useSatellite) {
                        SatelliteMapView(
                            centerLat = centerLat,
                            centerLon = centerLon,
                            zoom = satZoom,
                            pins = emptyList(),
                            selectedPinId = null,
                            pickedLatLon = selectedLat to selectedLon,
                            onCenterChange = { lat, lon ->
                                centerLat = lat
                                centerLon = lon
                            },
                            onMapTapLatLon = { lat, lon ->
                                selectedLat = lat
                                selectedLon = lon
                                resolvedLabel = ThuringiaGeo.nearestLandmarkLabel(lat, lon)
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        ThuringiaMapCanvas(
                            pins = emptyList(),
                            selectedPinId = null,
                            pickedLatLon = selectedLat to selectedLon,
                            onMapTapLatLon = { lat, lon ->
                                selectedLat = lat
                                selectedLon = lon
                                resolvedLabel = ThuringiaGeo.nearestLandmarkLabel(lat, lon)
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ThuringiaGeo.landmarks.take(5).forEach { lm ->
                        val active = resolvedLabel.contains(lm.name)
                        FilterChip(
                            selected = active,
                            onClick = {
                                selectedLat = lm.lat
                                selectedLon = lm.lon
                                centerLat = lm.lat
                                centerLon = lm.lon
                                satZoom = 14
                                resolvedLabel = lm.name
                            },
                            label = { Text(lm.name) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EmeraldDarkContainer,
                                selectedLabelColor = MintOnContainer,
                                containerColor = ForestElevated,
                                labelColor = TextSage
                            )
                        )
                    }
                }

                Text(
                    text = "Gewählter Ort: $resolvedLabel",
                    style = MaterialTheme.typography.labelLarge,
                    color = CrownGold
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onClearLocation,
                        border = BorderStroke(1.dp, ForestOutline),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Ohne Ort", color = TextSage)
                    }
                    Button(
                        onClick = { onConfirmLocation(selectedLat, selectedLon, resolvedLabel) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldPrimary,
                            contentColor = ForestDeep
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Übernehmen", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
