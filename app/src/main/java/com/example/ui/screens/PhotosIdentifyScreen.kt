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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.local.PhotoStorageManager
import com.example.data.model.BirdSpecies
import com.example.data.model.BirdWithProgress
import com.example.data.model.SavedBirdPhoto
import com.example.data.model.SightingSource
import com.example.ui.components.RarityBadge
import com.example.ui.components.SightingCountStepper
import com.example.ui.theme.CrownGold
import com.example.ui.theme.CrownGoldContainer
import com.example.ui.theme.EmeraldDarkContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ErrorContainerDark
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.ForestDeep
import com.example.ui.theme.ForestElevated
import com.example.ui.theme.ForestOutline
import com.example.ui.theme.ForestSurface
import com.example.ui.theme.MintOnContainer
import com.example.ui.theme.TextSage
import com.example.ui.theme.TextWhite
import com.example.ui.viewmodel.PhotoStage
import androidx.compose.runtime.produceState
import com.example.ui.viewmodel.rankBirdProgressByQuery
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class PhotoTabMode(val label: String) {
    IDENTIFY("Bestimmen"),
    ALBUM("Fotoalbum")
}

@Composable
fun PhotosIdentifyScreen(
    stage: PhotoStage,
    allBirds: List<BirdWithProgress>,
    savedPhotos: List<SavedBirdPhoto>,
    onPhotoReady: (Bitmap) -> Unit,
    onSwitchToManual: () -> Unit,
    onSelectSpeciesManually: (BirdSpecies, Int) -> Unit,
    onConfirmOkay: (BirdSpecies, Int, SightingSource, Bitmap) -> Unit,
    onSavePhotoDirectly: (Bitmap, BirdSpecies?) -> Unit,
    onAssignPhotoSpecies: (String, BirdSpecies?) -> Unit,
    onDeletePhoto: (String) -> Unit,
    onOpenSpeciesDetail: (BirdWithProgress) -> Unit,
    onCancel: () -> Unit,
    contentPadding: PaddingValues
) {
    val context = LocalContext.current
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    var permissionMessage by remember { mutableStateOf<String?>(null) }
    var mode by rememberSaveable { mutableStateOf(PhotoTabMode.IDENTIFY) }
    var selectedAlbumPhoto by remember { mutableStateOf<SavedBirdPhoto?>(null) }
    var pickingDirectlyForAlbum by remember { mutableStateOf(false) }

    val birdsById = remember(allBirds) { allBirds.associateBy { it.species.id } }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
        onResult = { success ->
            val uri = pendingCameraUri
            val tempFile = pendingCameraFile
            pendingCameraUri = null
            pendingCameraFile = null
            if (success && uri != null) {
                val bmp = loadOrientedBitmap(context, uri)
                tempFile?.delete()
                if (bmp != null) {
                    permissionMessage = null
                    if (pickingDirectlyForAlbum) {
                        pickingDirectlyForAlbum = false
                        onSavePhotoDirectly(bmp, null)
                        mode = PhotoTabMode.ALBUM
                    } else {
                        onPhotoReady(bmp)
                    }
                } else {
                    pickingDirectlyForAlbum = false
                    permissionMessage = "Das aufgenommene Foto konnte nicht geladen werden. Bitte versuche es erneut."
                }
            } else {
                tempFile?.delete()
                pickingDirectlyForAlbum = false
            }
        }
    )

    val launchCamera: () -> Unit = {
        val (uri, file) = createTempPhotoUriAndFile(context)
        pendingCameraUri = uri
        pendingCameraFile = file
        takePictureLauncher.launch(uri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            if (granted) {
                permissionMessage = null
                launchCamera()
            } else {
                pickingDirectlyForAlbum = false
                permissionMessage = "Kameraberechtigung verweigert. Du kannst weiterhin ein Foto aus deiner Galerie wählen."
            }
        }
    )

    val requestCameraWithPermission: (Boolean) -> Unit = { directlyToAlbum ->
        pickingDirectlyForAlbum = directlyToAlbum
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
    }

    val galleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                val bmp = loadOrientedBitmap(context, uri)
                if (bmp != null) {
                    permissionMessage = null
                    if (pickingDirectlyForAlbum) {
                        pickingDirectlyForAlbum = false
                        onSavePhotoDirectly(bmp, null)
                        mode = PhotoTabMode.ALBUM
                    } else {
                        onPhotoReady(bmp)
                    }
                } else {
                    pickingDirectlyForAlbum = false
                    permissionMessage = "Das ausgewählte Foto konnte nicht geöffnet werden. Bitte wähle ein anderes Bild."
                }
            } else {
                pickingDirectlyForAlbum = false
            }
        }
    )

    when (stage) {
        PhotoStage.Idle -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
                    ) {
                        FilterChip(
                            selected = mode == PhotoTabMode.IDENTIFY,
                            onClick = { mode = PhotoTabMode.IDENTIFY },
                            label = { Text("KI-Bestimmung") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EmeraldDarkContainer,
                                selectedLabelColor = MintOnContainer,
                                containerColor = ForestSurface,
                                labelColor = TextSage
                            )
                        )
                        FilterChip(
                            selected = mode == PhotoTabMode.ALBUM,
                            onClick = { mode = PhotoTabMode.ALBUM },
                            label = { Text("Mein Fotoalbum (${savedPhotos.size})") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EmeraldDarkContainer,
                                selectedLabelColor = MintOnContainer,
                                containerColor = ForestSurface,
                                labelColor = TextSage
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (mode == PhotoTabMode.IDENTIFY) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                modifier = Modifier.widthIn(max = 500.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(20.dp)
                            ) {
                                Text(
                                    text = "Fotos & Vogelbestimmung",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = TextWhite,
                                    textAlign = TextAlign.Center
                                )

                                Text(
                                    text = "Fotografiere einen Vogel oder lade ein Bild aus deiner Galerie – es wird automatisch komprimiert im Album gesichert.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSage,
                                    textAlign = TextAlign.Center
                                )

                                Box(
                                    modifier = Modifier.size(220.dp),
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
                                        onClick = { requestCameraWithPermission(false) },
                                        shape = CircleShape,
                                        color = Color.White,
                                        shadowElevation = 12.dp,
                                        modifier = Modifier
                                            .size(112.dp)
                                            .testTag("camera_capture_button")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.PhotoCamera,
                                                contentDescription = "Kamera öffnen und Vogel fotografieren",
                                                tint = ForestDeep,
                                                modifier = Modifier.size(52.dp)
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
                                        pickingDirectlyForAlbum = false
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
                    } else {
                        // Persönliches Fotoalbum
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = {
                                        pickingDirectlyForAlbum = true
                                        galleryPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = EmeraldPrimary,
                                        contentColor = ForestDeep
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Aus Galerie", fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = { requestCameraWithPermission(true) },
                                    border = BorderStroke(1.5.dp, EmeraldPrimary.copy(alpha = 0.7f)),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Icon(Icons.Rounded.PhotoCamera, contentDescription = null, tint = EmeraldPrimary)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Kamera", color = EmeraldPrimary, fontWeight = FontWeight.Bold)
                                }
                            }

                            if (permissionMessage != null) {
                                Text(
                                    text = permissionMessage ?: "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CrownGold
                                )
                            }

                            if (savedPhotos.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Dein persönliches Fotoalbum ist noch leer. Fotografiere einen Vogel oder speichere ein Foto aus der Galerie – jedes Bild wird platzsparend optimiert.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSage,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            } else {
                                LazyVerticalGrid(
                                    columns = GridCells.Adaptive(148.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    items(savedPhotos, key = { it.id }) { photo ->
                                        val bmp by produceState<Bitmap?>(initialValue = null, photo.filePath) {
                                            value = withContext(Dispatchers.IO) {
                                                PhotoStorageManager.loadThumbnailBitmap(photo.filePath)
                                            }
                                        }
                                        val species = photo.speciesId?.let { birdsById[it]?.species }
                                        Card(
                                            shape = RoundedCornerShape(16.dp),
                                            colors = CardDefaults.cardColors(containerColor = ForestSurface),
                                            border = BorderStroke(1.dp, ForestOutline),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(16.dp))
                                                .clickable { selectedAlbumPhoto = photo }
                                        ) {
                                            Column {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(132.dp)
                                                        .background(ForestElevated),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    val loadedBmp = bmp
                                                    if (loadedBmp != null) {
                                                        Image(
                                                            bitmap = loadedBmp.asImageBitmap(),
                                                            contentDescription = species?.germanName ?: "Gespeichertes Vogelfoto",
                                                            contentScale = ContentScale.Crop,
                                                            modifier = Modifier.fillMaxSize()
                                                        )
                                                    } else {
                                                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = TextSage)
                                                    }
                                                }
                                                Column(
                                                    modifier = Modifier.padding(10.dp),
                                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    Text(
                                                        text = species?.germanName ?: "Ohne Zuordnung",
                                                        style = MaterialTheme.typography.labelLarge,
                                                        color = if (species != null) EmeraldPrimary else CrownGold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = formatPhotoDate(photo.capturedAtMillis),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = TextSage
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
            var showAllSpecies by remember { mutableStateOf(false) }
            val filtered = remember(queryField.text, allBirds, showAllSpecies) {
                if (queryField.text.isNotBlank()) {
                    rankBirdProgressByQuery(allBirds, queryField.text)
                } else if (showAllSpecies) {
                    allBirds
                } else {
                    allBirds.filter { it.species.rarity == 1 }.take(15)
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
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = stage.infoMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CrownGold
                                )
                                OutlinedButton(
                                    onClick = { onPhotoReady(stage.bitmap) },
                                    border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.7f)),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("retry_ai_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = EmeraldPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Erneut mit KI versuchen", color = EmeraldPrimary)
                                }
                            }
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

                    Spacer(modifier = Modifier.height(8.dp))

                    if (stage.suggestedSpecies.isNotEmpty()) {
                        Text(
                            text = "KI-Vorschläge zum schnellen Antippen:",
                            style = MaterialTheme.typography.labelMedium,
                            color = CrownGold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            stage.suggestedSpecies.take(2).forEach { suggested ->
                                val prev = birdsById[suggested.id]?.count ?: 0
                                OutlinedButton(
                                    onClick = { onSelectSpeciesManually(suggested, prev) },
                                    border = BorderStroke(1.dp, CrownGold.copy(alpha = 0.65f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                ) {
                                    Text(suggested.germanName, maxLines = 1, overflow = TextOverflow.Ellipsis, color = CrownGold)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = when {
                                queryField.text.isNotBlank() -> "${filtered.size} Treffer für „${queryField.text.trim()}“"
                                showAllSpecies -> "Alle ${allBirds.size} Arten im Register"
                                else -> "Schnellauswahl (häufige Arten)"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSage
                        )
                        if (queryField.text.isBlank()) {
                            TextButton(onClick = { showAllSpecies = !showAllSpecies }) {
                                Text(
                                    text = if (showAllSpecies) "Weniger" else "Alle ${allBirds.size} zeigen",
                                    color = EmeraldPrimary,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }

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
                                        .heightIn(min = 48.dp)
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
                                val uncertain = stage.isUncertainAiMatch
                                Surface(
                                    color = if (uncertain) CrownGoldContainer else EmeraldDarkContainer,
                                    border = if (uncertain) BorderStroke(1.dp, CrownGold.copy(alpha = 0.7f)) else null,
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (uncertain) Icons.Rounded.WarningAmber else Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = if (uncertain) CrownGold else EmeraldPrimary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = if (uncertain) {
                                                "Unsichere Erkennung (${stage.aiConfidence}%) – Bitte prüfen"
                                            } else {
                                                "KI-Treffer (${stage.aiConfidence}%)"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (uncertain) CrownGold else EmeraldPrimary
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

                    if (!stage.saveError.isNullOrBlank()) {
                        Surface(
                            color = ErrorContainerDark,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, ErrorCoral.copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stage.saveError,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextWhite,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = onCancel,
                            enabled = !stage.isSaving,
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
                            onClick = {
                                onConfirmOkay(stage.species, parsedCount, stage.source, stage.bitmap)
                            },
                            enabled = !stage.isSaving && (countText.toIntOrNull() ?: 0) > 0,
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
                            if (stage.isSaving) {
                                CircularProgressIndicator(
                                    color = ForestDeep,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(20.dp)
                                )
                            } else {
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

    selectedAlbumPhoto?.let { photo ->
        AlbumPhotoDetailDialog(
            photo = photo,
            assignedBird = photo.speciesId?.let { birdsById[it] },
            allBirds = allBirds,
            onDismiss = { selectedAlbumPhoto = null },
            onAssignSpecies = { species ->
                onAssignPhotoSpecies(photo.id, species)
                selectedAlbumPhoto = photo.copy(speciesId = species?.id)
            },
            onOpenSpeciesDetail = { birdItem ->
                selectedAlbumPhoto = null
                onOpenSpeciesDetail(birdItem)
            },
            onDelete = {
                selectedAlbumPhoto = null
                onDeletePhoto(photo.id)
            }
        )
    }
}

@Composable
private fun AlbumPhotoDetailDialog(
    photo: SavedBirdPhoto,
    assignedBird: BirdWithProgress?,
    allBirds: List<BirdWithProgress>,
    onDismiss: () -> Unit,
    onAssignSpecies: (BirdSpecies?) -> Unit,
    onOpenSpeciesDetail: (BirdWithProgress) -> Unit,
    onDelete: () -> Unit
) {
    val bmp by produceState<Bitmap?>(initialValue = null, photo.filePath) {
        value = withContext(Dispatchers.IO) {
            PhotoStorageManager.loadPhotoBitmap(photo.filePath)
        }
    }
    var showSpeciesPicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = ForestSurface,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, ForestOutline),
            modifier = Modifier
                .fillMaxWidth(0.93f)
                .padding(vertical = 16.dp)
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
                    Text(
                        text = assignedBird?.species?.germanName ?: "Foto im Album",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextWhite
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Schließen", tint = TextSage)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(250.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(ForestElevated),
                    contentAlignment = Alignment.Center
                ) {
                    val loadedBmp = bmp
                    if (loadedBmp != null) {
                        Image(
                            bitmap = loadedBmp.asImageBitmap(),
                            contentDescription = "Vogelfoto",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = TextSage)
                    }
                }

                Text(
                    text = "Aufgenommen: ${formatPhotoDate(photo.capturedAtMillis)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSage
                )

                Button(
                    onClick = { showSpeciesPicker = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldDarkContainer,
                        contentColor = TextWhite
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (assignedBird != null) "Vogelart ändern" else "Vogelart zuordnen")
                }

                if (assignedBird != null) {
                    Button(
                        onClick = { onOpenSpeciesDetail(assignedBird) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldPrimary,
                            contentColor = ForestDeep
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text("Steckbrief von ${assignedBird.species.germanName}", fontWeight = FontWeight.Bold)
                    }
                }

                OutlinedButton(
                    onClick = { showDeleteConfirm = true },
                    border = BorderStroke(1.dp, ErrorCoral.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.Delete, contentDescription = null, tint = ErrorCoral)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Foto löschen", color = ErrorCoral)
                }
            }
        }
    }

    if (showSpeciesPicker) {
        var searchField by remember { mutableStateOf(TextFieldValue("")) }
        val filtered = remember(searchField.text, allBirds) {
            rankBirdProgressByQuery(allBirds, searchField.text).take(60)
        }
        AlertDialog(
            onDismissRequest = { showSpeciesPicker = false },
            containerColor = ForestSurface,
            title = { Text("Vogelart zuordnen", color = TextWhite) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = searchField,
                        onValueChange = { searchField = it },
                        placeholder = { Text("Art suchen...") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = EmeraldPrimary,
                            unfocusedBorderColor = ForestOutline,
                            focusedTextColor = TextWhite,
                            unfocusedTextColor = TextWhite
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(modifier = Modifier.height(260.dp)) {
                        items(filtered, key = { it.species.id }) { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable {
                                        showSpeciesPicker = false
                                        onAssignSpecies(item.species)
                                    }
                                    .padding(vertical = 12.dp, horizontal = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(item.species.germanName, color = TextWhite, style = MaterialTheme.typography.bodyMedium)
                                RarityBadge(rarity = item.species.rarity, compact = true)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSpeciesPicker = false }) {
                    Text("Schließen", color = EmeraldPrimary)
                }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = ForestSurface,
            title = { Text("Foto löschen?", color = TextWhite) },
            text = { Text("Das gespeicherte Foto wird dauerhaft entfernt.", color = TextSage) },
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

private fun formatPhotoDate(millis: Long): String {
    if (millis <= 0L) return "Unbekanntes Datum"
    return SimpleDateFormat("dd.MM.yyyy · HH:mm", Locale.GERMANY).format(Date(millis))
}

private fun createTempPhotoUriAndFile(context: Context): Pair<Uri, File> {
    val photoDir = File(context.cacheDir, "photos").apply { mkdirs() }
    val photoFile = File(photoDir, "bird_${System.currentTimeMillis()}.jpg")
    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        photoFile
    )
    return uri to photoFile
}

private fun loadOrientedBitmap(context: Context, uri: Uri, maxDimension: Int = 1600): Bitmap? {
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        var sampleSize = 1
        val largest = maxOf(bounds.outWidth, bounds.outHeight)
        while (largest > 0 && (largest / sampleSize) > maxDimension * 2) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val orientation = context.contentResolver.openInputStream(uri)?.use { stream ->
            val exif = ExifInterface(stream)
            exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL

        val matrix = Matrix()
        var needsTransform = true
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> needsTransform = false
        }

        if (!needsTransform) {
            raw
        } else {
            val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
            if (rotated !== raw) raw.recycle()
            rotated
        }
    } catch (_: Exception) {
        null
    }
}
