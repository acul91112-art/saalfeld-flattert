package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.example.data.model.ThuringiaGeo
import com.example.ui.theme.CrownGold
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ForestDeep
import com.example.ui.theme.TextSage
import com.example.ui.theme.TextWhite
import com.example.ui.theme.rarityColor
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sinh
import kotlin.math.tan

object WebMercatorProjection {
    const val TILE_SIZE = 256.0
    const val MIN_ZOOM = 9
    const val MAX_ZOOM = 16

    fun latLonToWorldPixel(lat: Double, lon: Double, zoom: Int): Pair<Double, Double> {
        val clampedLat = lat.coerceIn(-85.05112878, 85.05112878)
        val scale = TILE_SIZE * 2.0.pow(zoom.toDouble())
        val x = ((lon + 180.0) / 360.0) * scale
        val latRad = clampedLat * PI / 180.0
        val y = ((1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0) * scale
        return x to y
    }

    fun worldPixelToLatLon(wx: Double, wy: Double, zoom: Int): Pair<Double, Double> {
        val scale = TILE_SIZE * 2.0.pow(zoom.toDouble())
        val lon = (wx / scale) * 360.0 - 180.0
        val n = PI - (2.0 * PI * wy) / scale
        val lat = (180.0 / PI) * atan(sinh(n))
        return lat.coerceIn(-85.05112878, 85.05112878) to lon.coerceIn(-180.0, 180.0)
    }

    fun latLonToScreen(
        lat: Double,
        lon: Double,
        centerLat: Double,
        centerLon: Double,
        zoom: Int,
        viewWidthPx: Float,
        viewHeightPx: Float
    ): Offset {
        val (cx, cy) = latLonToWorldPixel(centerLat, centerLon, zoom)
        val (px, py) = latLonToWorldPixel(lat, lon, zoom)
        return Offset(
            x = (viewWidthPx / 2.0 + (px - cx)).toFloat(),
            y = (viewHeightPx / 2.0 + (py - cy)).toFloat()
        )
    }

    fun screenToLatLon(
        screen: Offset,
        centerLat: Double,
        centerLon: Double,
        zoom: Int,
        viewWidthPx: Float,
        viewHeightPx: Float
    ): Pair<Double, Double> {
        val (cx, cy) = latLonToWorldPixel(centerLat, centerLon, zoom)
        val wx = cx + (screen.x - viewWidthPx / 2.0)
        val wy = cy + (screen.y - viewHeightPx / 2.0)
        return worldPixelToLatLon(wx, wy, zoom)
    }

    fun tileUrl(zoom: Int, x: Int, y: Int): String {
        return "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/$zoom/$y/$x"
    }
}

@Composable
fun SatelliteMapView(
    centerLat: Double,
    centerLon: Double,
    zoom: Int,
    pins: List<MapPinData>,
    selectedPinId: String?,
    pickedLatLon: Pair<Double, Double>?,
    onCenterChange: (Double, Double) -> Unit,
    onMapTapLatLon: ((Double, Double) -> Unit)? = null,
    onPinTap: ((MapPinData) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val safeZoom = zoom.coerceIn(WebMercatorProjection.MIN_ZOOM, WebMercatorProjection.MAX_ZOOM)
    val context = LocalContext.current
    val density = LocalDensity.current
    val hitRadiusPx = with(density) { 28.dp.toPx() }
    val textMeasurer = rememberTextMeasurer()

    val labelStyle = remember {
        TextStyle(
            color = TextWhite,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )
    }

    BoxWithConstraints(
        modifier = modifier
            .background(ForestDeep)
            .clipToBounds()
    ) {
        val viewW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val viewH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val tileSizePx = WebMercatorProjection.TILE_SIZE
        val tileSizeDp = with(density) { tileSizePx.toFloat().toDp() }
        val maxTileIndex = (1 shl safeZoom) - 1

        val (centerWx, centerWy) = WebMercatorProjection.latLonToWorldPixel(centerLat, centerLon, safeZoom)
        val topLeftWx = centerWx - viewW / 2.0
        val topLeftWy = centerWy - viewH / 2.0

        val startTileX = floor(topLeftWx / tileSizePx).toInt()
        val endTileX = floor((topLeftWx + viewW) / tileSizePx).toInt()
        val startTileY = floor(topLeftWy / tileSizePx).toInt().coerceAtLeast(0)
        val endTileY = floor((topLeftWy + viewH) / tileSizePx).toInt().coerceAtMost(maxTileIndex)

        // Satellite tile layer (Esri World Imagery)
        Box(modifier = Modifier.fillMaxSize()) {
            for (ty in startTileY..endTileY) {
                for (tx in startTileX..endTileX) {
                    val wrappedX = ((tx % (maxTileIndex + 1)) + (maxTileIndex + 1)) % (maxTileIndex + 1)
                    val offsetX = (tx * tileSizePx - topLeftWx).roundToInt()
                    val offsetY = (ty * tileSizePx - topLeftWy).roundToInt()
                    val url = WebMercatorProjection.tileUrl(safeZoom, wrappedX, ty)
                    val req = remember(url, context) {
                        ImageRequest.Builder(context)
                            .data(url)
                            .addHeader("User-Agent", "VogelKing/3.0 (Android Birding App)")
                            .diskCachePolicy(CachePolicy.ENABLED)
                            .memoryCachePolicy(CachePolicy.ENABLED)
                            .crossfade(false)
                            .build()
                    }
                    AsyncImage(
                        model = req,
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier
                            .offset { IntOffset(offsetX, offsetY) }
                            .size(tileSizeDp + 0.5.dp)
                    )
                }
            }
        }

        // Interactive overlay canvas for landmarks, sighting pins, crosshair, pan & tap
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(centerLat, centerLon, safeZoom, viewW, viewH) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        val (cx, cy) = WebMercatorProjection.latLonToWorldPixel(centerLat, centerLon, safeZoom)
                        val nextWx = cx - dragAmount.x
                        val nextWy = cy - dragAmount.y
                        val (nextLat, nextLon) = WebMercatorProjection.worldPixelToLatLon(nextWx, nextWy, safeZoom)
                        onCenterChange(
                            nextLat.coerceIn(ThuringiaGeo.MIN_LAT - 0.15, ThuringiaGeo.MAX_LAT + 0.15),
                            nextLon.coerceIn(ThuringiaGeo.MIN_LON - 0.25, ThuringiaGeo.MAX_LON + 0.25)
                        )
                    }
                }
                .pointerInput(pins, centerLat, centerLon, safeZoom, viewW, viewH, hitRadiusPx, onMapTapLatLon, onPinTap) {
                    detectTapGestures { tap ->
                        if (onPinTap != null && pins.isNotEmpty()) {
                            val hitPin = pins.map { pin ->
                                val screen = WebMercatorProjection.latLonToScreen(
                                    pin.lat, pin.lon, centerLat, centerLon, safeZoom, viewW, viewH
                                )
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
                            val (lat, lon) = WebMercatorProjection.screenToLatLon(
                                tap, centerLat, centerLon, safeZoom, viewW, viewH
                            )
                            onMapTapLatLon(lat, lon)
                        }
                    }
                }
        ) {
            val w = size.width
            val h = size.height

            // Slight readability vignette so white/gold pins pop on satellite photos
            drawRect(color = Color.Black.copy(alpha = 0.12f))

            // Landmark labels
            ThuringiaGeo.landmarks.forEach { landmark ->
                val pos = WebMercatorProjection.latLonToScreen(
                    landmark.lat, landmark.lon, centerLat, centerLon, safeZoom, w, h
                )
                if (pos.x !in -40f..(w + 40f) || pos.y !in -40f..(h + 40f)) return@forEach
                val dotColor = when (landmark.kind) {
                    "water" -> Color(0xFF38BDF8)
                    "forest" -> EmeraldPrimary
                    else -> TextSage
                }
                drawCircle(color = Color.Black.copy(alpha = 0.75f), radius = 9f, center = pos)
                drawCircle(color = dotColor, radius = 5f, center = pos)

                val shortLabel = when {
                    landmark.name.startsWith("Saalfeld") -> "Saalfeld"
                    landmark.name.startsWith("Feengrotten") -> "Feengrotten"
                    landmark.name.startsWith("Hohenwarte") -> "Hohenwarte"
                    landmark.name.startsWith("Jena") -> "Jena"
                    landmark.name.startsWith("Ilmenau") -> "Ilmenau"
                    else -> landmark.name
                }
                val measured = textMeasurer.measure(shortLabel, style = labelStyle)
                val lx = (pos.x - measured.size.width / 2f).coerceIn(4f, (w - measured.size.width - 4f).coerceAtLeast(4f))
                val ly = pos.y + 11f
                if (ly + measured.size.height < h - 4f) {
                    drawRoundRect(
                        color = Color.Black.copy(alpha = 0.65f),
                        topLeft = Offset(lx - 5f, ly - 1.5f),
                        size = Size(measured.size.width + 10f, measured.size.height + 3f),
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

            // Sighting pins
            pins.forEach { pin ->
                val pos = WebMercatorProjection.latLonToScreen(
                    pin.lat, pin.lon, centerLat, centerLon, safeZoom, w, h
                )
                if (pos.x !in -32f..(w + 32f) || pos.y !in -32f..(h + 32f)) return@forEach
                val isSelected = pin.id == selectedPinId
                val pinColor = if (pin.isMine) rarityColor(pin.rarity) else Color(0xFF38BDF8)
                val baseRadius = if (isSelected) 22f else 16f

                if (isSelected) {
                    drawCircle(color = pinColor.copy(alpha = 0.32f), radius = baseRadius + 13f, center = pos)
                }

                val fam = pin.family.lowercase()
                when {
                    fam.contains("greif") || fam.contains("falk") || fam.contains("eul") -> {
                        val diamond = Path().apply {
                            moveTo(pos.x, pos.y - baseRadius)
                            lineTo(pos.x + baseRadius, pos.y)
                            lineTo(pos.x, pos.y + baseRadius)
                            lineTo(pos.x - baseRadius, pos.y)
                            close()
                        }
                        drawPath(diamond, color = Color.Black.copy(alpha = 0.85f))
                        drawPath(diamond, color = pinColor, style = Stroke(width = 4.5f))
                        drawCircle(color = CrownGold, radius = 5.5f, center = pos)
                    }
                    fam.contains("ent") || fam.contains("reiher") || fam.contains("schwan") || fam.contains("möw") -> {
                        drawCircle(color = Color(0xFF0EA5E9).copy(alpha = 0.45f), radius = baseRadius + 4f, center = pos)
                        drawCircle(color = Color.Black.copy(alpha = 0.85f), radius = baseRadius, center = pos)
                        drawCircle(color = pinColor, radius = baseRadius - 3f, center = pos)
                        drawCircle(color = Color.White, radius = 4.5f, center = pos)
                    }
                    else -> {
                        drawCircle(color = Color.Black.copy(alpha = 0.85f), radius = baseRadius + 2f, center = pos)
                        drawCircle(color = pinColor, radius = baseRadius - 2f, center = pos)
                        drawCircle(color = if (pin.isMine) Color.Black else Color.White, radius = 5f, center = pos)
                    }
                }
            }

            // Picked coordinate crosshair
            pickedLatLon?.let { (lat, lon) ->
                val pos = WebMercatorProjection.latLonToScreen(
                    lat, lon, centerLat, centerLon, safeZoom, w, h
                )
                drawCircle(color = CrownGold.copy(alpha = 0.28f), radius = 30f, center = pos)
                drawCircle(color = CrownGold, radius = 13f, center = pos, style = Stroke(width = 4.5f))
                drawCircle(color = EmeraldPrimary, radius = 5.5f, center = pos)
            }
        }

        // Esri attribution pill bottom-left
        Surface(
            color = Color.Black.copy(alpha = 0.62f),
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(8.dp)
        ) {
            Text(
                text = "© Esri World Imagery",
                fontSize = 9.sp,
                color = TextWhite.copy(alpha = 0.85f),
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}
