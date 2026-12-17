package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.BirdAvatarPreset
import com.example.data.model.UserAccount
import com.example.ui.components.BirdAvatarView
import com.example.ui.components.ForestBackdrop
import com.example.ui.theme.CrownGold
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ErrorContainerDark
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.ForestDeep
import com.example.ui.theme.ForestElevated
import com.example.ui.theme.ForestOutline
import com.example.ui.theme.ForestSurface
import com.example.ui.theme.TextSage
import com.example.ui.theme.TextWhite
import java.io.ByteArrayOutputStream

@Composable
fun AuthScreen(
    existingAccounts: List<UserAccount> = emptyList(),
    onNameLogin: (name: String, avatarId: String) -> Result<UserAccount>,
    onQuickSelectAccount: (userId: String) -> Unit = {}
) {
    var nameInput by remember { mutableStateOf("") }
    var selectedAvatarId by remember { mutableStateOf(BirdAvatarPreset.KINGFISHER.id) }
    var authError by remember { mutableStateOf<String?>(null) }

    fun submitName() {
        val result = onNameLogin(nameInput, selectedAvatarId)
        result.onFailure { err ->
            authError = err.localizedMessage ?: "Bitte gib 3 bis 24 Zeichen für deinen Namen ein."
        }.onSuccess {
            authError = null
        }
    }

    ForestBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            Column(
                modifier = Modifier.widthIn(max = 520.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(116.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .border(2.dp, CrownGold.copy(alpha = 0.6f), RoundedCornerShape(28.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_app_icon_bird_1797440361077),
                        contentDescription = "Saalfeld flattert Logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = "Saalfeld flattert",
                    style = MaterialTheme.typography.displayLarge,
                    color = TextWhite,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Dein Thüringer Vogelzähl-Begleiter",
                    style = MaterialTheme.typography.titleMedium,
                    color = EmeraldPrimary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(24.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = ForestSurface),
                    border = BorderStroke(1.dp, ForestOutline)
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(148.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_forest_hero_1797440363954),
                                contentDescription = "Saalfelder Waldlandschaft",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(Color.Transparent, ForestSurface)
                                        )
                                    )
                            )
                        }

                        Column(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FeatureBullet("Über 340 echte Thüringer Vogelarten – auch offline nutzbar")
                            FeatureBullet("Kamera & KI-Bestimmung mit einem Tipp auf Fotos")
                            FeatureBullet("Wochen-, Monats- & Jahresranglisten und Vogel-Avatare")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Column(
                modifier = Modifier.widthIn(max = 520.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (existingAccounts.isNotEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Gespeicherte Profile (antippen zum Starten):",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSage
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            existingAccounts.forEach { acc ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = ForestSurface,
                                    border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.55f)),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable { onQuickSelectAccount(acc.userId) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        BirdAvatarView(
                                            avatarId = acc.avatarId,
                                            avatarBase64 = acc.avatarBase64,
                                            size = 32.dp
                                        )
                                        Text(
                                            text = acc.username,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = TextWhite
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = nameInput,
                    onValueChange = {
                        nameInput = it.take(24)
                        if (authError != null) authError = null
                    },
                    label = { Text("Dein Name (3–24 Zeichen)") },
                    placeholder = { Text("z. B. Lukas") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = EmeraldPrimary
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submitName() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = EmeraldPrimary,
                        unfocusedBorderColor = ForestOutline,
                        focusedLabelColor = EmeraldPrimary,
                        unfocusedLabelColor = TextSage,
                        focusedTextColor = TextWhite,
                        unfocusedTextColor = TextWhite,
                        focusedContainerColor = ForestSurface,
                        unfocusedContainerColor = ForestSurface
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("name_login_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BirdAvatarPreset.entries.forEach { preset ->
                        val isSelected = selectedAvatarId == preset.id
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) ForestElevated else ForestSurface,
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) EmeraldPrimary else ForestOutline
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { selectedAvatarId = preset.id }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                BirdAvatarView(
                                    avatarId = preset.id,
                                    avatarBase64 = null,
                                    size = 30.dp,
                                    borderColor = if (isSelected) EmeraldPrimary else ForestOutline
                                )
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) EmeraldPrimary else TextSage
                                )
                            }
                        }
                    }
                }

                if (authError != null) {
                    Surface(
                        color = ErrorContainerDark,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, ErrorCoral.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = authError ?: "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextWhite,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }

                Button(
                    onClick = { submitName() },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldPrimary,
                        contentColor = ForestDeep
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("name_login_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Login,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Anmelden & losflattern",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                Text(
                    text = "Kein Passwort & keine E-Mail nötig · Einfach Namen eingeben und direkt starten",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSage,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun FeatureBullet(text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Eco,
            contentDescription = null,
            tint = EmeraldPrimary,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = TextWhite
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileSetupScreen(
    initialUsername: String,
    initialAvatarId: String,
    initialAvatarBase64: String?,
    isSaving: Boolean,
    errorMessage: String?,
    isEditingExisting: Boolean = false,
    onCancelEdit: (() -> Unit)? = null,
    onSave: (username: String, avatarId: String, avatarBase64: String?) -> Unit
) {
    val context = LocalContext.current
    var username by remember(initialUsername) { mutableStateOf(initialUsername) }
    var selectedAvatarId by remember(initialAvatarId) { mutableStateOf(initialAvatarId) }
    var customAvatarBase64 by remember(initialAvatarBase64) { mutableStateOf(initialAvatarBase64) }
    var localError by remember { mutableStateOf<String?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                val encoded = encodeAvatarThumbnailBase64(context, uri)
                if (encoded != null) {
                    customAvatarBase64 = encoded
                    selectedAvatarId = "custom"
                    localError = null
                } else {
                    localError = "Bild konnte nicht verarbeitet werden."
                }
            }
        }
    )

    ForestBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 520.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.WorkspacePremium,
                    contentDescription = null,
                    tint = CrownGold,
                    modifier = Modifier.size(40.dp)
                )

                Text(
                    text = if (isEditingExisting) "Profil bearbeiten" else "Willkommen bei Saalfeld flattert!",
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextWhite,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Wähle deinen öffentlichen Benutzernamen und optional ein Profilbild für die Bestenliste.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSage,
                    textAlign = TextAlign.Center
                )

                BirdAvatarView(
                    avatarId = selectedAvatarId,
                    avatarBase64 = customAvatarBase64,
                    size = 96.dp,
                    borderColor = CrownGold
                )

                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.6f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddAPhoto,
                        contentDescription = null,
                        tint = EmeraldPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Eigenes Profilfoto wählen (optional)", color = EmeraldPrimary)
                }

                Text(
                    text = "Oder wähle einen Thüringer Vogel-Avatar:",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSage
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BirdAvatarPreset.entries.forEach { preset ->
                        val isSelected = selectedAvatarId == preset.id && customAvatarBase64 == null
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isSelected) ForestElevated else Color.Transparent)
                                .border(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) EmeraldPrimary else ForestOutline,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable {
                                    selectedAvatarId = preset.id
                                    customAvatarBase64 = null
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            BirdAvatarView(
                                avatarId = preset.id,
                                avatarBase64 = null,
                                size = 48.dp,
                                borderColor = if (isSelected) EmeraldPrimary else ForestOutline
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) EmeraldPrimary else TextSage
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it.take(24) },
                    label = { Text("Benutzername (3–24 Zeichen)") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = EmeraldPrimary,
                        unfocusedBorderColor = ForestOutline,
                        focusedLabelColor = EmeraldPrimary,
                        unfocusedLabelColor = TextSage,
                        focusedTextColor = TextWhite,
                        unfocusedTextColor = TextWhite,
                        focusedContainerColor = ForestSurface,
                        unfocusedContainerColor = ForestSurface
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("username_input")
                )

                val displayError = localError ?: errorMessage
                if (!displayError.isNullOrBlank()) {
                    Surface(
                        color = ErrorContainerDark,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = displayError,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextWhite,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Button(
                    onClick = {
                        val trimmed = username.trim()
                        if (trimmed.length !in 3..24) {
                            localError = "Bitte gib 3 bis 24 Zeichen für deinen Benutzernamen ein."
                        } else {
                            localError = null
                            onSave(trimmed, selectedAvatarId, customAvatarBase64)
                        }
                    },
                    enabled = !isSaving,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldPrimary,
                        contentColor = ForestDeep
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("save_profile_button")
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = ForestDeep,
                            strokeWidth = 2.5.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isEditingExisting) "Änderungen speichern" else "Konto starten",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                if (onCancelEdit != null) {
                    OutlinedButton(
                        onClick = onCancelEdit,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text("Zurück", color = TextSage)
                    }
                }
            }
        }
    }
}

private fun encodeAvatarThumbnailBase64(context: Context, uri: Uri): String? {
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        var sampleSize = 1
        val largest = maxOf(bounds.outWidth, bounds.outHeight)
        while (largest > 0 && (largest / sampleSize) > 640) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, opts)
        } ?: return null
        val size = 160
        val scale = size.toFloat() / maxOf(raw.width, raw.height).toFloat()
        val targetW = (raw.width * scale).toInt().coerceAtLeast(1)
        val targetH = (raw.height * scale).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(raw, targetW, targetH, true)
        if (scaled !== raw) raw.recycle()
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 76, out)
        scaled.recycle()
        Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    } catch (_: Exception) {
        null
    }
}
