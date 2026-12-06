package com.example.traillog

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import org.osmdroid.config.Configuration
import java.io.File

class MainActivity : ComponentActivity() {

    private val viewModel: HikeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // osmdroid setup: identify the app to the map server and use the app's own folders
        Configuration.getInstance().apply {
            // OpenStreetMap blocks apps without a clear User-Agent (error 403)
            userAgentValue = "TrailLog/1.0 (student project, Bialystok University of Technology)"
            osmdroidBasePath = File(filesDir, "osmdroid")
            osmdroidTileCache = File(cacheDir, "osmdroid/tiles-v2")
        }

        enableEdgeToEdge()
        setContent {
            TrailTheme {
                TrailLogApp(viewModel)
            }
        }
    }
}

// ======================= THEME =======================

/** Mountain colours: forest green + warm orange accent. */
private val TrailColors = lightColorScheme(
    primary = Color(0xFF2E6B4F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCDEBD8),
    onPrimaryContainer = Color(0xFF0B2E1E),
    secondary = Color(0xFF5A6F63),
    tertiary = Color(0xFFE65100),
    background = Color(0xFFF4F7F2),
    surface = Color.White,
    surfaceVariant = Color(0xFFE3EBE4),
    error = Color(0xFFC62828),
    onError = Color.White
)

/** Dark mode colours (used automatically when the phone is in dark mode). */
private val TrailDarkColors = darkColorScheme(
    primary = Color(0xFF8FD4AE),
    onPrimary = Color(0xFF00391F),
    primaryContainer = Color(0xFF1F4D38),
    onPrimaryContainer = Color(0xFFCDEBD8),
    secondary = Color(0xFFB4CCBC),
    tertiary = Color(0xFFFFB68A),
    background = Color(0xFF0F1411),
    onBackground = Color(0xFFE0E4E0),
    surface = Color(0xFF1A201C),
    onSurface = Color(0xFFE0E4E0),
    surfaceVariant = Color(0xFF2A322D),
    onSurfaceVariant = Color(0xFFBFC9C1),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

@Composable
fun TrailTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    MaterialTheme(colorScheme = if (dark) TrailDarkColors else TrailColors, content = content)
}

// ======================= APP =======================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrailLogApp(viewModel: HikeViewModel) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val context = LocalContext.current

    // Asks the user for the location permission
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results[Manifest.permission.ACCESS_FINE_LOCATION] == true) {
            viewModel.startLocationUpdates()
        }
    }

    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (granted) {
            viewModel.startLocationUpdates()
        } else {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        if (selectedTab == 0) "⛰️ TrailLog" else "Hike history",
                        fontWeight = FontWeight.Bold
                    )
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.primary
                )
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Filled.LocationOn, contentDescription = null) },
                    label = { Text("Hike") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.AutoMirrored.Filled.List, contentDescription = null) },
                    label = { Text("History") }
                )
            }
        }
    ) { innerPadding ->
        when (selectedTab) {
            0 -> HikeScreen(viewModel, Modifier.padding(innerPadding))
            else -> HistoryScreen(viewModel, Modifier.padding(innerPadding))
        }
    }
}