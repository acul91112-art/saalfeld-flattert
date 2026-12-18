package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import com.example.data.model.MapLandmark
import com.example.data.model.ThuringiaGeo
import com.example.ui.theme.CrownGold
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ForestCanopy
import com.example.ui.theme.ForestDeep
import com.example.ui.theme.ForestElevated
import com.example.ui.theme.ForestOutline
import com.example.ui.theme.TextSage
import com.example.ui.theme.TextWhite
import com.example.ui.theme.rarityColor

data class MapPinData(
    val id: String,
    val lat: Double,
    val lon: Double,
    val rarity: Int,
    val family: String,
    val isMine: Boolean,
    val title: String,
    val subtitle: String
)

object MapProjection {
    fun latLonToNormalized(lat: Double, lon: Double): Pair<Float, Float> {
        val x = ((lon - ThuringiaGeo.MIN_LON) / (ThuringiaGeo.MAX_LON - ThuringiaGeo.MIN_LON))
            .toFloat()
            .coerceIn(0.03f, 0.97f)
        val y = (1.0 - (lat - ThuringiaGeo.MIN_LAT) / (ThuringiaGeo.MAX_LAT - ThuringiaGeo.MIN_LAT))
            .toFloat()
            .coerceIn(0.04f, 0.96f)
        return x to y
    }

    fun normalizedToLatLon(normX: Float, normY: Float): Pair<Double, Double> {
        val lon = ThuringiaGeo.MIN_LON + normX.coerceIn(0f, 1f) * (ThuringiaGeo.MAX_LON - ThuringiaGeo.MIN_LON)
        val lat = ThuringiaGeo.MAX_LAT - normY.coerceIn(0f, 1f) * (ThuringiaGeo.MAX_LAT - ThuringiaGeo.MIN_LAT)
        return lat to lon
    }
}

@Composable
fun ThuringiaMapCanvas(
    pins: List<MapPinData>,
    selectedPinId: String?,
    pickedLatLon: Pair<Double, Double>?,
    zoom: Float = 1f,
    panOffset: Offset = Offset.Zero,
    onMapTapLatLon: ((Double, Double) -> Unit)? = null,
    onPinTap: ((MapPinData) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val hitRadiusPx = with(LocalDensity.current) { 28.dp.toPx() }
    val labelStyle = TextStyle(
        color = TextWhite.copy(alpha = 0.9f),
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold
    )
    val riverLabelStyle = TextStyle(
        color = Color(0xFF7DD3FC),
        fontSize = 9.sp,
        fontWeight = FontWeight.Bold
    )

    Box(
        modifier = modifier.background(ForestDeep)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(pins, zoom, panOffset, hitRadiusPx, onMapTapLatLon, onPinTap) {
                    detectTapGestures { tap ->
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        val center = Offset(w / 2f, h / 2f)

                        if (onPinTap != null && pins.isNotEmpty()) {
                            val hitPin = pins.map { pin ->
                                val (nx, ny) = MapProjection.latLonToNormalized(pin.lat, pin.lon)
                                val base = Offset(nx * w, ny * h)
                                val screen = center + (base - center) * zoom + panOffset
                                pin to (tap - screen).getDistance()
                            }
                                .filter { it.second <= hitRadiusPx }
                                .minByOrNull { it.second }
                                ?.first
                            if (hitPin != null) {
                                onPinTap(hitPin)
                                return@detectTapGestures
                            }
                        }

                        if (onMapTapLatLon != null) {
                            val unscaled = center + (tap - center - panOffset) / zoom
                            val normX = (unscaled.x / w).coerceIn(0.02f, 0.98f)
                            val normY = (unscaled.y / h).coerceIn(0.02f, 0.98f)
                            val (lat, lon) = MapProjection.normalizedToLatLon(normX, normY)
                            onMapTapLatLon(lat, lon)
                        }
                    }
                }
        ) {
            val w = size.width
            val h = size.height
            val center = Offset(w / 2f, h / 2f)

            fun toScreen(nx: Float, ny: Float): Offset {
                val base = Offset(nx * w, ny * h)
                return center + (base - center) * zoom + panOffset
            }

            fun latLonScreen(lat: Double, lon: Double): Offset {
                val (nx, ny) = MapProjection.latLonToNormalized(lat, lon)
                return toScreen(nx, ny)
            }

            // Nature background gradient
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(ForestCanopy, ForestDeep),
                    center = center,
                    radius = maxOf(w, h) * 0.85f
                )
            )

            // Stylized Thüringer Wald elevation zones
            drawCircle(
                color = ForestElevated.copy(alpha = 0.45f),
                radius = minOf(w, h) * 0.38f * zoom,
                center = toScreen(0.24f, 0.68f)
            )
            drawCircle(
                color = ForestElevated.copy(alpha = 0.35f),
                radius = minOf(w, h) * 0.30f * zoom,
                center = toScreen(0.72f, 0.60f)
            )

            // Coordinate grid lines
            val gridStroke = Stroke(
                width = 1f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 10f))
            )
            for (i in 1..4) {
                val frac = i / 5f
                drawLine(
                    color = ForestOutline.copy(alpha = 0.35f),
                    start = toScreen(0f, frac),
                    end = toScreen(1f, frac),
                    strokeWidth = 1f
                )
                drawLine(
                    color = ForestOutline.copy(alpha = 0.35f),
                    start = toScreen(frac, 0f),
                    end = toScreen(frac, 1f),
                    strokeWidth = 1f
                )
            }

            // Saale river flowing from Hohenwarte -> Saalfeld -> Rudolstadt -> Jena
            val riverPoints = listOf(
                latLonScreen(50.56, 11.55),
                latLonScreen(50.6186, 11.4914), // Hohenwarte
                latLonScreen(50.6486, 11.3638), // Saalfeld
                latLonScreen(50.7204, 11.3404), // Rudolstadt
                latLonScreen(50.83, 11.52),
                latLonScreen(50.9271, 11.5892)  // Jena
            )
            val riverPath = Path().apply {
                moveTo(riverPoints.first().x, riverPoints.first().y)
                for (i in 1 until riverPoints.size) {
                    val prev = riverPoints[i - 1]
                    val curr = riverPoints[i]
                    val mid = Offset((prev.x + curr.x) / 2f, (prev.y + curr.y) / 2f)
                    quadraticTo(prev.x, prev.y, mid.x, mid.y)
                }
                lineTo(riverPoints.last().x, riverPoints.last().y)
            }
            drawPath(
                path = riverPath,
                color = Color(0xFF1D4ED8).copy(alpha = 0.32f),
                style = Stroke(width = 16f * zoom.coerceAtMost(1.8f), cap = StrokeCap.Round)
            )
            drawPath(
                path = riverPath,
                color = Color(0xFF38BDF8).copy(alpha = 0.65f),
                style = Stroke(width = 5f * zoom.coerceAtMost(1.6f), cap = StrokeCap.Round)
            )

            // Hohenwarte-Stausee water body
            val lakeCenter = latLonScreen(50.6186, 11.4914)
            drawOval(
                color = Color(0xFF0EA5E9).copy(alpha = 0.28f),
                topLeft = Offset(lakeCenter.x - 28f * zoom, lakeCenter.y - 11f * zoom),
                size = Size(56f * zoom, 22f * zoom)
            )
            drawOval(
                color = Color(0xFF38BDF8).copy(alpha = 0.55f),
                topLeft = Offset(lakeCenter.x - 20f * zoom, lakeCenter.y - 7f * zoom),
                size = Size(40f * zoom, 14f * zoom)
            )

            // Forest boundary contour ring
            drawCircle(
                color = EmeraldPrimary.copy(alpha = 0.14f),
                radius = minOf(w, h) * 0.42f * zoom,
                center = latLonScreen(ThuringiaGeo.DEFAULT_LAT, ThuringiaGeo.DEFAULT_LON),
                style = gridStroke
            )

            // River label
            val saaleLabelPos = latLonScreen(50.79, 11.45)
            if (saaleLabelPos.x in 16f..(w - 60f) && saaleLabelPos.y in 16f..(h - 24f)) {
                drawText(
                    textMeasurer = textMeasurer,
                    text = "Saale",
                    topLeft = Offset(saaleLabelPos.x + 8f, saaleLabelPos.y - 6f),
                    style = riverLabelStyle
                )
            }

            // Landmarks with readable labels
            ThuringiaGeo.landmarks.forEach { landmark: MapLandmark ->
                val pos = latLonScreen(landmark.lat, landmark.lon)
                val dotColor = when (landmark.kind) {
                    "water" -> Color(0xFF38BDF8)
                    "forest" -> EmeraldPrimary
                    else -> TextSage
                }
                drawCircle(color = ForestDeep, radius = 9f, center = pos)
                drawCircle(color = dotColor.copy(alpha = 0.9f), radius = 5.5f, center = pos)

                val shortLabel = when {
                    landmark.name.startsWith("Saalfeld") -> "Saalfeld"
                    landmark.name.startsWith("Feengrotten") -> "Feengrotten"
                    landmark.name.startsWith("Hohenwarte") -> "Hohenwarte"
                    landmark.name.startsWith("Jena") -> "Jena"
                    landmark.name.startsWith("Ilmenau") -> "Ilmenau"
                    else -> landmark.name
                }
                val measured = textMeasurer.measure(shortLabel, style = labelStyle)
                val offset = when (shortLabel) {
                    "Feengrotten" -> Offset(-measured.size.width.toFloat() - 8f, 6f)
                    "Saalfeld" -> Offset(9f, -measured.size.height.toFloat() - 2f)
                    "Hohenwarte" -> Offset(-measured.size.width.toFloat() / 2f, 12f)
                    "Bad Blankenburg" -> Offset(-measured.size.width.toFloat() - 8f, -measured.size.height.toFloat() / 2f)
                    "Ilmenau" -> Offset(9f, -measured.size.height.toFloat() / 2f)
                    else -> Offset(9f, -measured.size.height.toFloat() / 2f)
                }
                val lx = pos.x + offset.x
                val ly = pos.y + offset.y
                if (lx > 2f && lx + measured.size.width < w - 2f && ly > 2f && ly + measured.size.height < h - 2f) {
                    drawRoundRect(
                        color = ForestDeep.copy(alpha = 0.72f),
                        topLeft = Offset(lx - 4f, ly - 1.5f),
                        size = Size(measured.size.width + 8f, measured.size.height + 3f),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                    drawText(
                        textMeasurer = textMeasurer,
                        text = shortLabel,
                        topLeft = Offset(lx, ly),
                        style = labelStyle
                    )
                }
            }

            // Sighting pins with category shape accents
            pins.forEach { pin ->
                val pos = latLonScreen(pin.lat, pin.lon)
                val isSelected = pin.id == selectedPinId
                val pinColor = if (pin.isMine) rarityColor(pin.rarity) else Color(0xFF38BDF8)
                val baseRadius = if (isSelected) 21f else 15f

                if (isSelected) {
                    drawCircle(
                        color = pinColor.copy(alpha = 0.28f),
                        radius = baseRadius + 12f,
                        center = pos
                    )
                }

                // Distinct marker shape by bird family group
                val fam = pin.family.lowercase()
                when {
                    fam.contains("greif") || fam.contains("falk") || fam.contains("eul") -> {
                        // Diamond marker for raptors/owls
                        val diamond = Path().apply {
                            moveTo(pos.x, pos.y - baseRadius)
                            lineTo(pos.x + baseRadius, pos.y)
                            lineTo(pos.x, pos.y + baseRadius)
                            lineTo(pos.x - baseRadius, pos.y)
                            close()
                        }
                        drawPath(diamond, color = ForestDeep)
                        drawPath(diamond, color = pinColor, style = Stroke(width = 4f))
                        drawCircle(color = CrownGold, radius = 5f, center = pos)
                    }
                    fam.contains("ent") || fam.contains("reiher") || fam.contains("schwan") || fam.contains("möw") -> {
                        // Hexagon / wave ring for waterbirds
                        drawCircle(color = Color(0xFF0EA5E9).copy(alpha = 0.35f), radius = baseRadius + 3f, center = pos)
                        drawCircle(color = ForestDeep, radius = baseRadius, center = pos)
                        drawCircle(color = pinColor, radius = baseRadius - 3f, center = pos)
                        drawCircle(color = Color.White, radius = 4.5f, center = pos)
                    }
                    else -> {
                        // Forest / Songbird marker
                        drawCircle(color = ForestDeep, radius = baseRadius + 2f, center = pos)
                        drawCircle(color = pinColor, radius = baseRadius - 2f, center = pos)
                        drawCircle(
                            color = if (pin.isMine) ForestDeep else Color.White,
                            radius = 5f,
                            center = pos
                        )
                    }
                }
            }

            // Picked coordinate crosshair
            pickedLatLon?.let { (lat, lon) ->
                val pos = latLonScreen(lat, lon)
                drawCircle(
                    color = CrownGold.copy(alpha = 0.25f),
                    radius = 28f,
                    center = pos
                )
                drawCircle(
                    color = CrownGold,
                    radius = 12f,
                    center = pos,
                    style = Stroke(width = 4f)
                )
                drawCircle(
                    color = EmeraldPrimary,
                    radius = 5f,
                    center = pos
                )
            }
        }
    }
}
