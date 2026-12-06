package com.example.traillog

import android.annotation.SuppressLint
import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Looper
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

/**
 * Holds all the app logic and data.
 * The ViewModel survives screen rotation, so a hike in progress is not lost.
 */
class HikeViewModel(application: Application) : AndroidViewModel(application) {

    private val locationManager =
        application.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private val repository = HikeRepository(application)

    // ---------- State shown on the screen ----------
    val points = mutableStateListOf<TrackPoint>()
    val photos = mutableStateListOf<HikePhoto>()      // photos of the current hike
    var isTracking by mutableStateOf(false)
        private set
    var elapsedSeconds by mutableStateOf(0L)
        private set
    var distanceMeters by mutableStateOf(0.0)
        private set
    var elevationGain by mutableStateOf(0.0)
        private set
    var currentAltitude by mutableStateOf(0.0)
        private set
    var currentSpeedKmh by mutableStateOf(0.0)
        private set
    var currentLocation by mutableStateOf<TrackPoint?>(null)
        private set
    var weather by mutableStateOf<WeatherUiState>(WeatherUiState.Idle)
        private set
    val history = mutableStateListOf<Hike>().apply { addAll(repository.loadAll()) }
    var mapStyle by mutableStateOf(MapStyle.TERRAIN)
        private set

    /** Finished hike waiting for a name (shows the "Name your hike" dialog). */
    var hikeToName by mutableStateOf<Hike?>(null)
        private set

    // ---------- Internal ----------
    private var lastLocation: Location? = null
    private var altitudeReference = 0.0   // last altitude counted for the climb
    private var startTime = 0L
    private var timerJob: Job? = null
    private var listening = false

    /** SENSOR: called every time the GPS gives a new position. */
    private val locationListener = LocationListener { location -> onNewLocation(location) }

    /** Starts listening to the GPS (called after the user gives the location permission). */
    @SuppressLint("MissingPermission")
    fun startLocationUpdates() {
        if (listening) return
        listening = true
        locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER)?.let { onNewLocation(it) }
        locationManager.requestLocationUpdates(
            LocationManager.GPS_PROVIDER,
            2000L,   // every 2 seconds
            0f,      // minimum distance between updates
            locationListener,
            Looper.getMainLooper()
        )
    }

    private fun onNewLocation(location: Location) {
        val now = System.currentTimeMillis()
        val point = TrackPoint(location.latitude, location.longitude, location.altitude, now)
        val firstFix = currentLocation == null
        currentLocation = point
        currentAltitude = location.altitude

        // First GPS position -> download the weather for this place
        if (firstFix) loadWeather()

        if (isTracking) {
            lastLocation?.let { previous ->
                val step = previous.distanceTo(location)
                distanceMeters += step

                // Climb: GPS altitude jumps up and down a few metres even when
                // standing still, so only changes of 3 m or more are counted
                if (location.hasAltitude()) {
                    val change = location.altitude - altitudeReference
                    if (change >= 3) {
                        elevationGain += change
                        altitudeReference = location.altitude
                    } else if (change <= -3) {
                        altitudeReference = location.altitude
                    }
                }

                // Current speed: from the GPS if available, otherwise distance / time
                val seconds = (location.time - previous.time) / 1000.0
                currentSpeedKmh = when {
                    location.hasSpeed() && location.speed > 0 -> location.speed * 3.6
                    seconds > 0 -> step / seconds * 3.6
                    else -> currentSpeedKmh
                }
            }
            if (lastLocation == null) altitudeReference = location.altitude
            lastLocation = location
            points.add(point)
        }
    }

    // ---------- Hike ----------

    fun startHike() {
        points.clear()
        photos.clear()
        distanceMeters = 0.0
        elevationGain = 0.0
        elapsedSeconds = 0L
        currentSpeedKmh = 0.0
        lastLocation = null
        startTime = System.currentTimeMillis()
        isTracking = true

        // Timer: updates the hike time every second
        timerJob = viewModelScope.launch {
            while (isActive) {
                delay(1000)
                elapsedSeconds = (System.currentTimeMillis() - startTime) / 1000
            }
        }
    }

    fun stopHike() {
        isTracking = false
        timerJob?.cancel()
        currentSpeedKmh = 0.0

        // Only hikes with at least 2 GPS points -> ask for a name, then save
        if (points.size >= 2) {
            hikeToName = Hike(
                id = startTime,
                startTime = startTime,
                durationSeconds = elapsedSeconds,
                distanceMeters = distanceMeters,
                elevationGain = elevationGain,
                maxAltitude = points.maxOf { it.alt },
                points = points.toList(),
                photos = photos.toList()
            )
        }
    }

    /** Saves the finished hike with the name the user typed (empty = no name). */
    fun saveNamedHike(name: String) {
        val hike = hikeToName ?: return
        val named = hike.copy(name = name.trim().ifBlank { null })
        history.removeAll { it.id == named.id }
        history.add(named)
        history.sortByDescending { it.startTime }
        repository.saveAll(history.toList())
        hikeToName = null
    }

    fun renameHike(hike: Hike, name: String) {
        val index = history.indexOfFirst { it.id == hike.id }
        if (index >= 0) {
            history[index] = hike.copy(name = name.trim().ifBlank { null })
            repository.saveAll(history.toList())
        }
    }

    fun deleteHike(hike: Hike) {
        hike.photos?.forEach { File(it.path).delete() }
        history.remove(hike)
        repository.saveAll(history.toList())
    }

    fun changeMapStyle(style: MapStyle) {
        mapStyle = style
    }

    // ---------- Camera ----------

    /** SENSOR (camera): saves the photo to the app's folder, at the current position. */
    fun addPhoto(bitmap: Bitmap) {
        val location = currentLocation ?: return
        val app = getApplication<Application>()
        viewModelScope.launch {
            val path = withContext(Dispatchers.IO) {
                val file = File(app.filesDir, "photo_${System.currentTimeMillis()}.jpg")
                FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
                file.absolutePath
            }
            photos.add(HikePhoto(path, location.lat, location.lon))
            Toast.makeText(app, "Photo added to your hike", Toast.LENGTH_SHORT).show()
        }
    }

    // ---------- GPX import ----------

    /** Imports a GPX file (e.g. exported from Strava) into the history. */
    fun importGpx(uri: Uri) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            val hike = withContext(Dispatchers.IO) {
                try {
                    app.contentResolver.openInputStream(uri)?.use { GpxParser.parse(it) }
                } catch (e: Exception) {
                    null
                }
            }
            if (hike == null) {
                Toast.makeText(app, "Could not read this GPX file", Toast.LENGTH_LONG).show()
                return@launch
            }
            history.removeAll { it.id == hike.id }   // avoid importing the same hike twice
            history.add(hike)
            history.sortByDescending { it.startTime }
            repository.saveAll(history.toList())
            Toast.makeText(
                app,
                "Imported hike: ${(hike.distanceMeters / 1000).roundToInt()} km",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    // ---------- API ----------

    /** API CALL: downloads the weather for the current GPS position. */
    fun loadWeather() {
        val location = currentLocation ?: return
        weather = WeatherUiState.Loading
        viewModelScope.launch {
            weather = try {
                val response = WeatherApi.service.getForecast(location.lat, location.lon)
                WeatherUiState.Success(response)
            } catch (e: Exception) {
                WeatherUiState.Error(e.message ?: "Unknown error")
            }
        }
    }

    override fun onCleared() {
        locationManager.removeUpdates(locationListener)
    }
}