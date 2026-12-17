package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.model.BirdSpecies
import com.example.data.model.BirdWithProgress
import com.example.data.model.SightingSource
import com.example.ui.components.RarityBadge
import com.example.ui.components.SightingCountStepper
import com.example.ui.theme.CrownGold
import com.example.ui.theme.EmeraldDarkContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ForestDeep
import com.example.ui.theme.ForestElevated
import com.example.ui.theme.ForestOutline
import com.example.ui.theme.ForestSurface
import com.example.ui.theme.TextSage
import com.example.ui.theme.TextWhite
import com.example.ui.viewmodel.PhotoStage
import java.io.File

@Composable
fun PhotosIdentifyScreen(
    stage: PhotoStage,
    allBirds: List<BirdWithProgress>,
    onPhotoReady: (Bitmap) -> Unit,
    onSwitchToManual: () -> Unit,
    onSelectSpeciesManually: (BirdSpecies, Int) -> Unit,
    onConfirmOkay: (BirdSpecies, Int, SightingSource) -> Unit,
    onCancel: () -> Unit,
    contentPadding: PaddingValues
) {
    val context = LocalContext.current
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var permissionMessage by remember { mutableStateOf<String?>(null) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
        onResult = { success ->
            val uri = pendingCameraUri
            if (success && uri != null) {
                loadOrientedBitmap(context, uri)?.let { onPhotoReady(it) }
            }
        }
    )

    val launchCamera: () -> Unit = {
        val uri = createTempPhotoUri(context)
        pendingCameraUri = uri
        takePictureLauncher.launch(uri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            if (granted) {
                permissionMessage = null
                launchCamera()
            } else {
                permissionMessage = "Kameraberechtigung verweigert. Du kannst weiterhin ein Foto aus deiner Galerie wählen."
            }
        }
    )

    val galleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                permissionMessage = null
                loadOrientedBitmap(context, uri)?.let { onPhotoReady(it) }
            }
        }
    )

    when (stage) {
        PhotoStage.Idle -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding)
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier.widthIn(max = 500.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(22.dp)
                ) {
                    Text(
                        text = "Fotos & Vogelbestimmung",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextWhite,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = "Fotografiere einen Vogel oder lade ein Bild aus deiner Galerie – unsere KI erkennt heimische Thüringer Arten automatisch.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSage,
                        textAlign = TextAlign.Center
                    )

                    // Großes weißes Kamerasymbol auf dunklem Hintergrund
                    Box(
                        modifier = Modifier.size(230.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_bird_badge_banner_1797440363982),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                                .border(1.5.dp, ForestOutline, CircleShape)
                        )

                        Surface(
                            onClick = {
                                val hasPerm = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.CAMERA
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasPerm) {
                                    permissionMessage = null
                                    launchCamera()
                                } else {
                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                }
                            },
                            shape = CircleShape,
                            color = Color.White,
                            shadowElevation = 12.dp,
                            modifier = Modifier
                                .size(116.dp)
                                .testTag("camera_capture_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.PhotoCamera,
                                    contentDescription = "Kamera öffnen und Vogel fotografieren",
                                    tint = ForestDeep,
                                    modifier = Modifier.size(54.dp)
                                )
                            }
                        }
                    }

                    if (permissionMessage != null) {
                        Text(
                            text = permissionMessage ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = CrownGold,
                            textAlign = TextAlign.Center
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            galleryPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.5.dp, EmeraldPrimary.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("gallery_pick_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhotoLibrary,
                            contentDescription = null,
                            tint = EmeraldPrimary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Vorhandenes Foto aus Galerie wählen",
                            style = MaterialTheme.typography.labelLarge,
                            color = EmeraldPrimary
                        )
                    }
                }
            }
        }

        is PhotoStage.Identifying -> {
            BackHandler { onCancel() }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier.widthIn(max = 500.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Image(
                        bitmap = stage.bitmap.asImageBitmap(),
                        contentDescription = "Aufgenommenes Vogelfoto",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .border(2.dp, EmeraldPrimary.copy(alpha = 0.6f), RoundedCornerShape(22.dp))
                    )
                    CircularProgressIndicator(color = EmeraldPrimary)
                    Text(
                        text = "Vogel wird bestimmt...",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextWhite
                    )
                    Text(
                        text = "Abgleich mit der Thüringer Artenliste läuft.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSage
                    )
                    OutlinedButton(
                        onClick = onSwitchToManual,
                        border = BorderStroke(1.dp, ForestOutline)
                    ) {
                        Text("Stattdessen manuell wählen", color = TextWhite)
                    }
                }
            }
        }

        is PhotoStage.ManualPicker -> {
            BackHandler { onCancel() }
            var queryField by rememberSaveable(stateSaver = TextFieldValue.Saver) {
                mutableStateOf(TextFieldValue(""))
            }
            val filtered = remember(queryField.text, allBirds) {
                val q = queryField.text.trim().lowercase()
                if (q.isEmpty()) allBirds
                else allBirds.filter {
                    it.species.germanName.lowercase().contains(q) ||
                        it.species.scientificName.lowercase().contains(q) ||
                        it.species.family.lowercase().contains(q)
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(modifier = Modifier.widthIn(max = 640.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Vogelart manuell wählen",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextWhite
                        )
                        TextButton(onClick = onCancel) {
                            Text("Abbrechen", color = TextSage)
                        }
                    }

                    if (!stage.infoMessage.isNullOrBlank()) {
                        Surface(
                            color = ForestElevated,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, CrownGold.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp)
                        ) {
                            Text(
                                text = stage.infoMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = CrownGold,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = queryField,
                        onValueChange = { queryField = it },
                        placeholder = { Text("Vogelart im Register suchen...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = EmeraldPrimary) },
                        trailingIcon = {
                            if (queryField.text.isNotEmpty()) {
                                IconButton(onClick = { queryField = TextFieldValue("") }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Suche leeren", tint = TextSage)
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

                    Spacer(modifier = Modifier.height(10.dp))

                    if (filtered.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Keine passende Vogelart gefunden.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSage,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(filtered, key = { it.species.id }) { item ->
                            Surface(
                                color = ForestSurface,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, ForestOutline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        onSelectSpeciesManually(item.species, item.count)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.species.germanName,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = TextWhite
                                        )
                                        Text(
                                            text = item.species.scientificName,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontStyle = FontStyle.Italic,
                                            color = TextSage
                                        )
                                    }
                                    RarityBadge(rarity = item.species.rarity, compact = true)
                                }
                            }
                        }
                        }
                    }
                }
            }
        }

        is PhotoStage.Confirmation -> {
            BackHandler { onCancel() }
            var countText by remember(stage.species.id) { mutableStateOf("1") }
            val parsedCount = (countText.toIntOrNull() ?: 0).coerceIn(1, 10_000)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier.widthIn(max = 580.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Beobachtung bestätigen",
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextWhite
                    )

                    Image(
                        bitmap = stage.bitmap.asImageBitmap(),
                        contentDescription = "Foto von ${stage.species.germanName}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .border(1.5.dp, EmeraldPrimary.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
                    )

                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = ForestSurface),
                        border = BorderStroke(1.dp, ForestOutline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (stage.aiConfidence != null) {
                                Surface(
                                    color = EmeraldDarkContainer,
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = EmeraldPrimary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "KI-Treffer (${stage.aiConfidence}%)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = EmeraldPrimary
                                        )
                                    }
                                }
                            }

                            Text(
                                text = stage.species.germanName,
                                style = MaterialTheme.typography.headlineMedium,
                                color = TextWhite
                            )
                            Text(
                                text = stage.species.scientificName,
                                style = MaterialTheme.typography.bodyMedium,
                                fontStyle = FontStyle.Italic,
                                color = TextSage
                            )

                            RarityBadge(rarity = stage.species.rarity, compact = false)

                            if (!stage.aiReasoning.isNullOrBlank()) {
                                Text(
                                    text = stage.aiReasoning,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSage
                                )
                            }

                            Text(
                                text = "Bisher von dir beobachtet: ${stage.previousCount}×",
                                style = MaterialTheme.typography.titleSmall,
                                color = CrownGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (stage.alternatives.isNotEmpty()) {
                        Text(
                            text = "Weitere KI-Vorschläge:",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSage
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            stage.alternatives.take(2).forEach { alt ->
                                val prev = allBirds.firstOrNull { it.species.id == alt.id }?.count ?: 0
                                OutlinedButton(
                                    onClick = { onSelectSpeciesManually(alt, prev) },
                                    border = BorderStroke(1.dp, ForestOutline),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(alt.germanName, maxLines = 1, color = TextWhite)
                                }
                            }
                        }
                    }

                    TextButton(
                        onClick = onSwitchToManual,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Text("Andere Vogelart aus Register wählen", color = EmeraldPrimary)
                    }

                    Text(
                        text = "Anzahl der neu beobachteten Vögel:",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextWhite,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )

                    SightingCountStepper(
                        countText = countText,
                        onCountTextChange = { countText = it }
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    // Zwei Schaltflächen: Okay und Abbrechen
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = onCancel,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.5.dp, ForestOutline),
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .testTag("cancel_sighting_button")
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = null, tint = TextSage)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Abbrechen", color = TextWhite, style = MaterialTheme.typography.labelLarge)
                        }

                        Button(
                            onClick = { onConfirmOkay(stage.species, parsedCount, stage.source) },
                            enabled = (countText.toIntOrNull() ?: 0) > 0,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldPrimary,
                                contentColor = ForestDeep
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .testTag("confirm_sighting_button")
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Okay", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

private fun createTempPhotoUri(context: Context): Uri {
    val photoDir = File(context.cacheDir, "photos").apply { mkdirs() }
    val photoFile = File(photoDir, "bird_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        photoFile
    )
}

private fun loadOrientedBitmap(context: Context, uri: Uri): Bitmap? {
    return try {
        val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream)
        } ?: return null

        val rotation = context.contentResolver.openInputStream(uri)?.use { stream ->
            val exif = ExifInterface(stream)
            when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } ?: 0f

        if (rotation == 0f) raw
        else {
            val matrix = Matrix().apply { postRotate(rotation) }
            Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        }
    } catch (_: Exception) {
        null
    }
}
