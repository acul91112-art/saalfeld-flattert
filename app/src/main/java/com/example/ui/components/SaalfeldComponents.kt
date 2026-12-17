package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Forest
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.model.BirdAvatarPreset
import com.example.data.model.BirdSpecies
import com.example.data.model.rarityDisplayName
import com.example.ui.theme.CrownGold
import com.example.ui.theme.CrownGoldContainer
import com.example.ui.theme.CrownGoldSoft
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ForestCanopy
import com.example.ui.theme.ForestDeep
import com.example.ui.theme.ForestElevated
import com.example.ui.theme.ForestOutline
import com.example.ui.theme.ForestSurface
import com.example.ui.theme.TextSage
import com.example.ui.theme.TextWhite
import com.example.ui.theme.rarityColor

@Composable
fun ForestBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(ForestDeep, ForestCanopy, ForestDeep)
                )
            )
    ) {
        content()
    }
}

@Composable
fun CrownCounterPill(
    totalBirds: Int,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = CrownGoldContainer,
        border = BorderStroke(1.5.dp, CrownGold.copy(alpha = 0.7f)),
        tonalElevation = 4.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = totalBirds.toString(),
                style = MaterialTheme.typography.titleLarge,
                color = CrownGoldSoft,
                fontWeight = FontWeight.ExtraBold
            )
            Icon(
                imageVector = Icons.Rounded.WorkspacePremium,
                contentDescription = "Kronensymbol für gezählte Vögel",
                tint = CrownGold,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
fun RarityBadge(
    rarity: Int,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val accent = rarityColor(rarity)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = accent.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.65f))
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 8.dp else 10.dp,
                vertical = if (compact) 3.dp else 4.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Star,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(if (compact) 12.dp else 14.dp)
            )
            Text(
                text = if (compact) "Stufe $rarity" else "Stufe $rarity · ${rarityDisplayName(rarity)}",
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun BirdAvatarView(
    avatarId: String,
    avatarBase64: String?,
    size: Dp = 44.dp,
    borderColor: Color = EmeraldPrimary,
    modifier: Modifier = Modifier
) {
    val bitmap: Bitmap? = remember(avatarBase64) {
        if (avatarBase64.isNullOrBlank()) null
        else try {
            val bytes = Base64.decode(avatarBase64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }

    val preset = BirdAvatarPreset.fromId(avatarId)
    val (bgColor, icon) = avatarVisualForPreset(preset)

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bgColor)
            .border(1.5.dp, borderColor.copy(alpha = 0.7f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Profilbild",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = icon,
                contentDescription = preset.label,
                tint = TextWhite,
                modifier = Modifier.size(size * 0.55f)
            )
        }
    }
}

private fun avatarVisualForPreset(preset: BirdAvatarPreset): Pair<Color, ImageVector> = when (preset) {
    BirdAvatarPreset.KINGFISHER -> Color(0xFF0E4F6E) to Icons.Rounded.AutoAwesome
    BirdAvatarPreset.ROBIN -> Color(0xFF6B2D1E) to Icons.Rounded.Pets
    BirdAvatarPreset.EAGLE -> Color(0xFF543C11) to Icons.Rounded.EmojiEvents
    BirdAvatarPreset.OWL -> Color(0xFF3E2B5C) to Icons.Rounded.Visibility
    BirdAvatarPreset.BLACKBIRD -> Color(0xFF163D2B) to Icons.Rounded.Forest
    BirdAvatarPreset.STORK -> Color(0xFF1B4332) to Icons.Rounded.Eco
}

@Composable
fun BirdPhotoCardImage(
    species: BirdSpecies,
    onRequestImage: (BirdSpecies) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val accent = rarityColor(species.rarity)

    LaunchedEffect(species.id, species.imageUrl) {
        if (species.imageUrl.isNullOrBlank()) {
            onRequestImage(species)
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(ForestElevated)
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center
    ) {
        SubcomposeAsyncImage(
            model = ImageRequest.Builder(context)
                .data(species.localPhotoAssetUri)
                .crossfade(true)
                .build(),
            contentDescription = "Foto von ${species.germanName}",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
            loading = {
                BirdPlaceholderVisual(species = species, accent = accent)
            },
            error = {
                if (!species.imageUrl.isNullOrBlank()) {
                    SubcomposeAsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(species.imageUrl)
                            .addHeader("User-Agent", "SaalfeldFlattertApp/3.0 (Android Bird Guide)")
                            .crossfade(true)
                            .build(),
                        contentDescription = "Foto von ${species.germanName}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                        loading = {
                            BirdPlaceholderVisual(species = species, accent = accent)
                        },
                        error = {
                            BirdPlaceholderVisual(species = species, accent = accent)
                        }
                    )
                } else {
                    BirdPlaceholderVisual(species = species, accent = accent)
                }
            }
        )
    }
}

@Composable
private fun BirdPlaceholderVisual(species: BirdSpecies, accent: Color) {
    Box(modifier = Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(id = R.drawable.img_bird_badge_banner_1797440363982),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = 0.55f,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ForestDeep.copy(alpha = 0.35f)),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Rounded.Eco,
                    contentDescription = species.germanName,
                    tint = accent,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}

@Composable
fun SightingCountStepper(
    countText: String,
    onCountTextChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val parsed = countText.toIntOrNull() ?: 1
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
    ) {
        FilledTonalIconButton(
            onClick = {
                val next = (parsed - 1).coerceAtLeast(1)
                onCountTextChange(next.toString())
            },
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = ForestElevated,
                contentColor = TextWhite
            )
        ) {
            Icon(
                imageVector = Icons.Rounded.Remove,
                contentDescription = "Anzahl verringern"
            )
        }

        OutlinedTextField(
            value = countText,
            onValueChange = { raw ->
                val digitsOnly = raw.filter { it.isDigit() }.take(5)
                onCountTextChange(digitsOnly)
            },
            singleLine = true,
            textStyle = MaterialTheme.typography.headlineSmall.copy(
                textAlign = TextAlign.Center,
                color = TextWhite
            ),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = EmeraldPrimary,
                unfocusedBorderColor = ForestOutline,
                focusedContainerColor = ForestSurface,
                unfocusedContainerColor = ForestSurface
            ),
            modifier = Modifier.width(116.dp)
        )

        FilledTonalIconButton(
            onClick = {
                val next = (parsed + 1).coerceAtMost(10_000)
                onCountTextChange(next.toString())
            },
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = EmeraldPrimary.copy(alpha = 0.22f),
                contentColor = EmeraldPrimary
            )
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Anzahl erhöhen"
            )
        }
    }
}
