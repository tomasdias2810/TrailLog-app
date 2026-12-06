package com.example.traillog

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.CopyrightOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

// ======================= HIKE SCREEN =======================

@Composable
fun HikeScreen(viewModel: HikeViewModel, modifier: Modifier = Modifier) {
    // CAMERA: takes a photo with the camera app and returns a small picture
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap ->
        bitmap?.let { viewModel.addPhoto(it) }
    }

    // After "Stop hike": ask for a name
    viewModel.hikeToName?.let {
        NameHikeDialog(
            title = "Name your hike",
            initial = "",
            confirmText = "Save",
            dismissText = "Skip",
            onConfirm = { name -> viewModel.saveNamedHike(name) },
            onDismiss = { viewModel.saveNamedHike("") }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        WeatherCard(state = viewModel.weather, onRefresh = { viewModel.loadWeather() })

        // Map with rounded corners + map type selector + "Recording" badge
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(20.dp))
        ) {
            RouteMap(
                points = viewModel.points,
                currentLocation = viewModel.currentLocation,
                style = viewModel.mapStyle,
                photos = viewModel.photos,
                modifier = Modifier.fillMaxSize()
            )
            MapStyleSelector(
                selected = viewModel.mapStyle,
                onSelect = { viewModel.changeMapStyle(it) },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 12.dp)
            )
            if (viewModel.isTracking) {
                RecordingBadge(Modifier.align(Alignment.BottomEnd).padding(12.dp))
            }
            if (viewModel.currentLocation == null) {
                Surface(
                    modifier = Modifier.align(Alignment.Center),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("Waiting for GPS…")
                    }
                }
            }
        }

        // Live statistics
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        ) {
            Column(modifier = Modifier.padding(vertical = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    StatItem(formatDuration(viewModel.elapsedSeconds), "Time")
                    StatItem(formatDistance(viewModel.distanceMeters), "Distance")
                    StatItem("${viewModel.currentAltitude.roundToInt()} m", "Altitude")
                    StatItem("+${viewModel.elevationGain.roundToInt()} m", "Climb")
                }
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.15f)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    StatItem(String.format(Locale.US, "%.1f km/h", viewModel.currentSpeedKmh), "Speed")
                    StatItem(formatPace(viewModel.elapsedSeconds, viewModel.distanceMeters), "Avg pace")
                    StatItem("${viewModel.photos.size}", "Photos")
                }
            }
        }

        // Start / Stop button (+ photo button during the hike)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = { if (viewModel.isTracking) viewModel.stopHike() else viewModel.startHike() },
                enabled = viewModel.currentLocation != null || viewModel.isTracking,
                shape = RoundedCornerShape(16.dp),
                colors = if (viewModel.isTracking)
                    ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                else ButtonDefaults.buttonColors(),
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp)
            ) {
                if (!viewModel.isTracking) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    if (viewModel.isTracking) "Stop hike" else "Start hike",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            if (viewModel.isTracking) {
                FilledTonalButton(
                    onClick = { takePhoto.launch(null) },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.height(56.dp)
                ) {
                    Text("📷 Photo", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@Composable
fun RecordingBadge(modifier: Modifier = Modifier) {
    val onBadge = MaterialTheme.colorScheme.onError
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.error
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(onBadge)
            )
            Spacer(Modifier.width(6.dp))
            Text("Recording", color = onBadge, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
fun StatItem(
    value: String,
    label: String,
    color: Color = MaterialTheme.colorScheme.onPrimaryContainer
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = color
        )
        Text(label, style = MaterialTheme.typography.labelMedium, color = color.copy(alpha = 0.75f))
    }
}

/** Dialog with a text field, used to name / rename a hike. */
@Composable
fun NameHikeDialog(
    title: String,
    initial: String,
    confirmText: String,
    dismissText: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                placeholder = { Text("e.g. Kasprowy Wierch") }
            )
        },
        confirmButton = { TextButton(onClick = { onConfirm(text) }) { Text(confirmText) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(dismissText) } }
    )
}

// ======================= WEATHER CARD =======================

@Composable
fun WeatherCard(state: WeatherUiState, onRefresh: () -> Unit) {
    val onCard = MaterialTheme.colorScheme.onPrimary
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            when (state) {
                WeatherUiState.Idle, WeatherUiState.Loading -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = onCard
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            if (state is WeatherUiState.Idle) "Waiting for location…" else "Loading weather…",
                            color = onCard
                        )
                    }
                }

                is WeatherUiState.Error -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Could not load weather",
                            color = onCard,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onRefresh) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Refresh", tint = onCard)
                        }
                    }
                }

                is WeatherUiState.Success -> {
                    val now = state.data.current
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(weatherEmoji(now.weatherCode), fontSize = 40.sp)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${now.temperature.roundToInt()}°C",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = onCard
                            )
                            Text(
                                "${weatherDescription(now.weatherCode)} · wind ${now.windSpeed.roundToInt()} km/h",
                                style = MaterialTheme.typography.bodyMedium,
                                color = onCard.copy(alpha = 0.85f)
                            )
                        }
                        IconButton(onClick = onRefresh) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Refresh", tint = onCard)
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = onCard.copy(alpha = 0.25f))
                    Spacer(Modifier.height(10.dp))

                    val daily = state.data.daily
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        daily.time.indices.forEach { i ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    dayName(daily.time[i], i),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = onCard.copy(alpha = 0.85f)
                                )
                                Text(weatherEmoji(daily.weatherCode[i]), fontSize = 22.sp)
                                Text(
                                    "${daily.minTemp[i].roundToInt()}° / ${daily.maxTemp[i].roundToInt()}°",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = onCard
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Emoji for the WMO weather code. */
fun weatherEmoji(code: Int): String = when (code) {
    0 -> "☀️"
    1, 2 -> "⛅"
    3 -> "☁️"
    45, 48 -> "🌫️"
    in 51..67, in 80..82 -> "🌧️"
    in 71..77, 85, 86 -> "❄️"
    in 95..99 -> "⛈️"
    else -> "🌡️"
}

/** "Today", then short day names (Mon, Tue...). */
fun dayName(isoDate: String, index: Int): String {
    if (index == 0) return "Today"
    return try {
        val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(isoDate)
        SimpleDateFormat("EEE", Locale.ENGLISH).format(date!!)
    } catch (e: Exception) {
        isoDate.takeLast(5)
    }
}

// ======================= HISTORY SCREEN =======================

@Composable
fun HistoryScreen(viewModel: HikeViewModel, modifier: Modifier = Modifier) {
    var expandedId by remember { mutableStateOf<Long?>(null) }
    var hikeToRename by remember { mutableStateOf<Hike?>(null) }
    val hikes = viewModel.history
    val context = LocalContext.current

    // Opens the file picker to choose a GPX file (e.g. exported from Strava)
    val gpxPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { viewModel.importGpx(it) }
    }

    hikeToRename?.let { hike ->
        NameHikeDialog(
            title = "Rename hike",
            initial = hike.name ?: "",
            confirmText = "Save",
            dismissText = "Cancel",
            onConfirm = { name ->
                viewModel.renameHike(hike, name)
                hikeToRename = null
            },
            onDismiss = { hikeToRename = null }
        )
    }

    if (hikes.isEmpty()) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text("🥾", fontSize = 64.sp)
            Spacer(Modifier.height(12.dp))
            Text("No hikes yet", style = MaterialTheme.typography.titleLarge)
            Text(
                "Go to the Hike tab and start your first hike!",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(16.dp))
            ImportGpxButton(onClick = { gpxPicker.launch("*/*") })
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { SummaryCard(hikes) }
        item { ImportGpxButton(onClick = { gpxPicker.launch("*/*") }) }

        items(hikes, key = { it.id }) { hike ->
            HikeCard(
                hike = hike,
                expanded = expandedId == hike.id,
                style = viewModel.mapStyle,
                onClick = { expandedId = if (expandedId == hike.id) null else hike.id },
                onRename = { hikeToRename = hike },
                onShare = { shareHike(context, hike) },
                onDelete = { viewModel.deleteHike(hike) }
            )
        }
    }
}

@Composable
fun ImportGpxButton(onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(Icons.Filled.Add, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text("Import GPX (Strava, Garmin…)")
    }
}

@Composable
fun SummaryCard(hikes: List<Hike>) {
    val onCard = MaterialTheme.colorScheme.onPrimary
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Your hikes", style = MaterialTheme.typography.titleMedium, color = onCard)
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                StatItem("${hikes.size}", "Hikes", onCard)
                StatItem(formatDistance(hikes.sumOf { it.distanceMeters }), "Distance", onCard)
                StatItem(formatDuration(hikes.sumOf { it.durationSeconds }), "Time", onCard)
                StatItem("+${hikes.sumOf { it.elevationGain }.roundToInt()} m", "Climb", onCard)
            }
        }
    }
}

@Composable
fun HikeCard(
    hike: Hike,
    expanded: Boolean,
    style: MapStyle,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    val onCardSoft = MaterialTheme.colorScheme.onSurfaceVariant
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // ----- Header -----
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text("⛰️", fontSize = 22.sp)
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        hikeTitle(hike),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        buildString {
                            if (hike.name != null) append("${formatDate(hike.startTime)} · ")
                            append("${formatDistance(hike.distanceMeters)} · ${formatDuration(hike.durationSeconds)}")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = onCardSoft
                    )
                }
                Icon(
                    if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                    contentDescription = null
                )
            }

            if (expanded) {
                val textColor = MaterialTheme.colorScheme.onSurface

                // ----- Stats -----
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    StatItem("+${hike.elevationGain.roundToInt()} m", "Climb", textColor)
                    StatItem("${hike.maxAltitude.roundToInt()} m", "Max alt.", textColor)
                    StatItem(formatSpeed(hike), "Avg speed", textColor)
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    StatItem(formatPace(hike.durationSeconds, hike.distanceMeters), "Avg pace", textColor)
                }

                // ----- Map -----
                Spacer(Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(16.dp))
                ) {
                    RouteMap(
                        points = hike.points,
                        currentLocation = null,
                        fitRoute = true,
                        style = style,
                        photos = hike.photos ?: emptyList(),
                        modifier = Modifier.fillMaxSize()
                    )
                    // Invisible layer over the map: the map doesn't take the finger,
                    // so you can scroll the list even when the finger starts on the map
                    Box(
                        Modifier
                            .matchParentSize()
                            .pointerInput(Unit) {
                                awaitPointerEventScope {
                                    while (true) awaitPointerEvent()
                                }
                            }
                    )
                }

                // ----- Photos -----
                val photos = hike.photos ?: emptyList()
                if (photos.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    SectionTitle("Photos (${photos.size})")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        photos.forEach { photo ->
                            loadThumbnail(photo.path, 300)?.let { bitmap ->
                                Image(
                                    bitmap = bitmap.asImageBitmap(),
                                    contentDescription = "Hike photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(84.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                            }
                        }
                    }
                }

                // ----- Elevation profile -----
                ElevationChart(hike.points, Modifier.padding(top = 16.dp))

                // ----- Splits -----
                val splits = remember(hike.id) { computeSplits(hike.points) }
                if (splits.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    SplitsTable(splits)
                }

                // ----- Actions -----
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(onClick = onRename) {
                        Icon(Icons.Filled.Edit, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Rename")
                    }
                    TextButton(onClick = onShare) {
                        Icon(Icons.Filled.Share, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Share")
                    }
                    TextButton(onClick = onDelete) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(bottom = 8.dp)
    )
}

// ======================= ELEVATION CHART =======================

/** Draws the altitude along the route (like Strava), using Canvas. */
@Composable
fun ElevationChart(points: List<TrackPoint>, modifier: Modifier = Modifier) {
    // x = distance from the start, y = altitude
    val data = remember(points) {
        val result = mutableListOf<Pair<Double, Double>>()
        val r = FloatArray(1)
        var dist = 0.0
        points.forEachIndexed { i, p ->
            if (i > 0) {
                val prev = points[i - 1]
                android.location.Location.distanceBetween(prev.lat, prev.lon, p.lat, p.lon, r)
                dist += r[0]
            }
            result.add(dist to p.alt)
        }
        result
    }
    if (data.size < 2) return
    val minAlt = data.minOf { it.second }
    val maxAlt = data.maxOf { it.second }
    val totalDist = data.last().first
    if (maxAlt - minAlt < 1 || totalDist <= 0) return   // no altitude data (e.g. emulator)

    val lineColor = MaterialTheme.colorScheme.primary
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant

    Column(modifier = modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth()) {
            SectionTitle("Elevation profile")
            Spacer(Modifier.weight(1f))
            Text(
                "${minAlt.roundToInt()} – ${maxAlt.roundToInt()} m",
                style = MaterialTheme.typography.labelMedium,
                color = labelColor
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
        ) {
            val w = size.width
            val h = size.height
            fun x(d: Double) = (d / totalDist * w).toFloat()
            fun y(a: Double) = (h - (a - minAlt) / (maxAlt - minAlt) * h * 0.9).toFloat()

            val line = Path().apply {
                moveTo(x(data[0].first), y(data[0].second))
                for (i in 1 until data.size) lineTo(x(data[i].first), y(data[i].second))
            }
            val area = Path().apply {
                addPath(line)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(area, brush = Brush.verticalGradient(listOf(lineColor.copy(alpha = 0.35f), Color.Transparent)))
            drawPath(line, color = lineColor, style = Stroke(width = 2.dp.toPx()))
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            Text("0 km", style = MaterialTheme.typography.labelSmall, color = labelColor)
            Spacer(Modifier.weight(1f))
            Text(formatDistance(totalDist), style = MaterialTheme.typography.labelSmall, color = labelColor)
        }
    }
}

// ======================= SPLITS =======================

/** Table with the time of each kilometre. The fastest one is highlighted. */
@Composable
fun SplitsTable(splits: List<Split>) {
    val fastest = splits.filter { it.meters >= 1000 }.minByOrNull { it.seconds }
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionTitle("Splits")
        Row(modifier = Modifier.fillMaxWidth()) {
            Text("Km", Modifier.weight(0.6f), style = MaterialTheme.typography.labelMedium)
            Text("Time", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
            Text("Pace", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
        }
        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
        splits.forEach { split ->
            val isFastest = split == fastest
            val color = if (isFastest) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            val weight = if (isFastest) FontWeight.Bold else FontWeight.Normal
            Row(modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp)) {
                Text(
                    if (split.meters >= 1000) "${split.km}" else "${split.km}*",
                    Modifier.weight(0.6f), color = color, fontWeight = weight
                )
                Text(formatDuration(split.seconds), Modifier.weight(1f), color = color, fontWeight = weight)
                Text(formatPace(split.seconds, split.meters), Modifier.weight(1f), color = color, fontWeight = weight)
            }
        }
    }
}

// ======================= MAP (osmdroid library) =======================

/**
 * Map tiles from Esri (free, no API key).
 * Esri uses the URL order zoom/y/x, so we build the tile URL ourselves.
 */
private fun esriTiles(name: String, service: String): OnlineTileSourceBase =
    object : OnlineTileSourceBase(
        name, 0, 19, 256, "",
        arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/$service/MapServer/tile/"),
        "Tiles © Esri"
    ) {
        override fun getTileURLString(pMapTileIndex: Long): String =
            baseUrl + MapTileIndex.getZoom(pMapTileIndex) + "/" +
                    MapTileIndex.getY(pMapTileIndex) + "/" +
                    MapTileIndex.getX(pMapTileIndex)
    }

/** The map types the user can choose. */
enum class MapStyle(val label: String, val tiles: OnlineTileSourceBase) {
    TERRAIN("Terrain", esriTiles("EsriTopo", "World_Topo_Map")),
    SATELLITE("Satellite", esriTiles("EsriImagery", "World_Imagery")),
    STREETS("Streets", esriTiles("EsriStreets", "World_Street_Map"))
}

/** Small switch on top of the map to change the map type. */
@Composable
fun MapStyleSelector(
    selected: MapStyle,
    onSelect: (MapStyle) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
        shadowElevation = 4.dp
    ) {
        Row(modifier = Modifier.padding(4.dp)) {
            MapStyle.entries.forEach { style ->
                val isSelected = style == selected
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                        .clickable { onSelect(style) }
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(
                        style.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

/**
 * EXTERNAL LIBRARY: osmdroid shows an OpenStreetMap map.
 * It is a classic Android View, so we put it inside Compose with AndroidView.
 */
@Composable
fun RouteMap(
    points: List<TrackPoint>,
    currentLocation: TrackPoint?,
    modifier: Modifier = Modifier,
    fitRoute: Boolean = false,
    style: MapStyle = MapStyle.TERRAIN,
    photos: List<HikePhoto> = emptyList()
) {
    AndroidView(
        // clipToBounds: the map must not draw over the weather card
        modifier = modifier.clipToBounds(),
        factory = { context ->
            MapView(context).apply {
                setTileSource(style.tiles)
                setMultiTouchControls(true)
                controller.setZoom(16.0)
            }
        },
        update = { map ->
            // Change the map type if the user picked another one
            if (map.tileProvider.tileSource.name() != style.tiles.name()) {
                map.setTileSource(style.tiles)
            }
            map.overlays.clear()
            map.overlays.add(CopyrightOverlay(map.context))
            val geoPoints = points.map { GeoPoint(it.lat, it.lon) }

            // Red line = the route
            if (geoPoints.size >= 2) {
                val line = Polyline(map).apply {
                    setPoints(geoPoints)
                    outlinePaint.color = android.graphics.Color.parseColor("#E65100")
                    outlinePaint.strokeWidth = 12f
                }
                map.overlays.add(line)
            }

            // Photo markers: small picture where the photo was taken
            photos.forEach { photo ->
                loadThumbnail(photo.path, 110)?.let { thumb ->
                    val photoMarker = Marker(map).apply {
                        position = GeoPoint(photo.lat, photo.lon)
                        icon = BitmapDrawable(map.context.resources, thumb)
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                        title = "Photo"
                    }
                    map.overlays.add(photoMarker)
                }
            }

            // Marker = current position
            currentLocation?.let {
                val here = GeoPoint(it.lat, it.lon)
                val marker = Marker(map).apply {
                    position = here
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    title = "You are here"
                }
                map.overlays.add(marker)
                if (!fitRoute) map.controller.setCenter(here)
            }

            // In the history: zoom so the whole route is visible
            if (fitRoute && geoPoints.size >= 2) {
                val box = BoundingBox.fromGeoPoints(geoPoints)
                map.post { map.zoomToBoundingBox(box, false, 64) }
            } else if (fitRoute && geoPoints.size == 1) {
                map.controller.setCenter(geoPoints.first())
            }

            map.invalidate()
        },
        onRelease = { map -> map.onDetach() }
    )
}

// ======================= PHOTOS =======================

private val thumbnailCache = HashMap<String, Bitmap>()

/** Loads a small version of a photo (cached, so it is fast). */
fun loadThumbnail(path: String, widthPx: Int): Bitmap? {
    val key = "$path@$widthPx"
    thumbnailCache[key]?.let { return it }
    val original = BitmapFactory.decodeFile(path) ?: return null
    val height = widthPx * original.height / original.width
    val thumb = Bitmap.createScaledBitmap(original, widthPx, height, true)
    thumbnailCache[key] = thumb
    return thumb
}

// ======================= FORMAT HELPERS =======================

/** Pace in minutes per kilometre, e.g. "12:26 /km". */
fun formatPace(seconds: Long, meters: Double): String {
    if (meters < 10 || seconds <= 0) return "--:--"
    val secPerKm = (seconds / (meters / 1000)).roundToInt()
    return String.format(Locale.US, "%d:%02d /km", secPerKm / 60, secPerKm % 60)
}

fun formatSpeed(hike: Hike): String {
    if (hike.durationSeconds <= 0) return "0.0 km/h"
    val kmh = hike.distanceMeters / hike.durationSeconds * 3.6
    return String.format(Locale.US, "%.1f km/h", kmh)
}

/** Title of a hike: its name, or "Hike" + date if it has no name. */
fun hikeTitle(hike: Hike): String = hike.name ?: "Hike ${formatDate(hike.startTime)}"

/** Opens the Android share menu with a summary of the hike. */
fun shareHike(context: Context, hike: Hike) {
    val text = buildString {
        appendLine("🥾 ${hikeTitle(hike)}")
        appendLine("📅 ${formatDate(hike.startTime)}")
        appendLine("📏 ${formatDistance(hike.distanceMeters)} · ⏱ ${formatDuration(hike.durationSeconds)}")
        appendLine("⛰️ +${hike.elevationGain.roundToInt()} m · max ${hike.maxAltitude.roundToInt()} m")
        append("Recorded with TrailLog")
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "Share hike"))
}


fun formatDuration(seconds: Long): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return String.format(Locale.US, "%d:%02d:%02d", h, m, s)
}

fun formatDistance(meters: Double): String =
    if (meters < 1000) "${meters.roundToInt()} m"
    else String.format(Locale.US, "%.2f km", meters / 1000)

fun formatDate(millis: Long): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(millis))