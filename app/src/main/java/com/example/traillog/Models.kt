package com.example.traillog

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

/** One GPS point of the route (time = when it was recorded, 0 if unknown). */
data class TrackPoint(
    val lat: Double,
    val lon: Double,
    val alt: Double,
    val time: Long = 0L
)

/** A photo taken during a hike, with the place where it was taken. */
data class HikePhoto(
    val path: String,
    val lat: Double,
    val lon: Double
)

/** One finished hike, saved in the history. */
data class Hike(
    val id: Long,
    val startTime: Long,
    val durationSeconds: Long,
    val distanceMeters: Double,
    val elevationGain: Double,
    val maxAltitude: Double,
    val points: List<TrackPoint>,
    val name: String? = null,              // nullable: old saved hikes have no name
    val photos: List<HikePhoto>? = null    // nullable: old saved hikes have no photos
)

/** One kilometre of the hike (for the splits table). */
data class Split(val km: Int, val seconds: Long, val meters: Double)

/** Splits the route into kilometres and measures the time of each one. */
fun computeSplits(points: List<TrackPoint>): List<Split> {
    if (points.size < 2 || points.first().time == 0L) return emptyList()
    val result = mutableListOf<Split>()
    val r = FloatArray(1)
    var total = 0.0
    var nextKm = 1000.0
    var splitStart = points.first().time
    for (i in 1 until points.size) {
        val a = points[i - 1]
        val b = points[i]
        android.location.Location.distanceBetween(a.lat, a.lon, b.lat, b.lon, r)
        total += r[0]
        if (total >= nextKm && b.time > 0) {
            result.add(Split(result.size + 1, (b.time - splitStart) / 1000, 1000.0))
            splitStart = b.time
            nextKm += 1000.0
        }
    }
    // Last (incomplete) kilometre
    val rest = total - (nextKm - 1000.0)
    if (rest > 50 && points.last().time > 0) {
        result.add(Split(result.size + 1, (points.last().time - splitStart) / 1000, rest))
    }
    return result
}

/**
 * Saves the hike history locally on the phone.
 * The list of hikes is converted to JSON with Gson and stored in SharedPreferences.
 */
class HikeRepository(context: Context) {

    private val prefs = context.getSharedPreferences("hikes", Context.MODE_PRIVATE)
    private val gson = Gson()

    fun loadAll(): List<Hike> {
        val json = prefs.getString(KEY_HIKES, null) ?: return emptyList()
        val type = object : TypeToken<List<Hike>>() {}.type
        return gson.fromJson(json, type)
    }

    fun saveAll(hikes: List<Hike>) {
        prefs.edit().putString(KEY_HIKES, gson.toJson(hikes)).apply()
    }

    companion object {
        private const val KEY_HIKES = "hikes_json"
    }
}

// ======================= GPX IMPORT =======================

/**
 * Reads a GPX file (exported from Strava, Garmin, etc.) and turns it into a Hike.
 * GPX is XML: every point is <trkpt lat=".." lon=".."><ele>..</ele><time>..</time></trkpt>
 */
object GpxParser {

    fun parse(input: java.io.InputStream): Hike? {
        val parser = android.util.Xml.newPullParser()
        parser.setFeature(org.xmlpull.v1.XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(input, null)

        val rawPoints = mutableListOf<TrackPoint>()
        val pointTimes = mutableListOf<Long?>()   // time of each point (null if missing)
        var lat = 0.0
        var lon = 0.0
        var ele = 0.0
        var time: Long? = null
        var insidePoint = false
        var currentTag = ""
        var gpxName: String? = null

        var event = parser.eventType
        while (event != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
            when (event) {
                org.xmlpull.v1.XmlPullParser.START_TAG -> {
                    currentTag = parser.name
                    if (currentTag == "trkpt" || currentTag == "rtept") {
                        insidePoint = true
                        lat = parser.getAttributeValue(null, "lat")?.toDoubleOrNull() ?: 0.0
                        lon = parser.getAttributeValue(null, "lon")?.toDoubleOrNull() ?: 0.0
                        ele = rawPoints.lastOrNull()?.alt ?: 0.0
                        time = null
                    }
                }
                org.xmlpull.v1.XmlPullParser.TEXT -> {
                    if (!insidePoint && currentTag == "name" && gpxName == null) {
                        gpxName = parser.text.trim().ifBlank { null }
                    }
                    if (insidePoint) {
                        val text = parser.text.trim()
                        when (currentTag) {
                            "ele" -> ele = text.toDoubleOrNull() ?: ele
                            "time" -> time = parseTime(text) ?: time
                        }
                    }
                }
                org.xmlpull.v1.XmlPullParser.END_TAG -> {
                    if (parser.name == "trkpt" || parser.name == "rtept") {
                        rawPoints.add(TrackPoint(lat, lon, ele, time ?: 0L))
                        pointTimes.add(time)
                        insidePoint = false
                    }
                    currentTag = ""
                }
            }
            event = parser.next()
        }

        if (rawPoints.size < 2) return null

        // Pause detection: if two points are more than 60 s apart, the recording
        // was paused (e.g. the watch was on pause). We don't count the straight
        // line between them as distance, and we don't count that time.
        val pauseLimitMs = 60_000L
        fun isPause(i: Int): Boolean {
            val t1 = pointTimes[i - 1]
            val t2 = pointTimes[i]
            return t1 != null && t2 != null && t2 - t1 > pauseLimitMs
        }

        val results = FloatArray(1)
        var distance = 0.0
        var pausedMs = 0L
        for (i in 1 until rawPoints.size) {
            if (isPause(i)) {
                pausedMs += pointTimes[i]!! - pointTimes[i - 1]!!
                continue
            }
            val a = rawPoints[i - 1]
            val b = rawPoints[i]
            android.location.Location.distanceBetween(a.lat, a.lon, b.lat, b.lon, results)
            distance += results[0]
        }

        // For the map: keep only points at least 10 m apart (faster drawing)
        val points = mutableListOf(rawPoints.first())
        for (p in rawPoints) {
            val last = points.last()
            android.location.Location.distanceBetween(last.lat, last.lon, p.lat, p.lon, results)
            if (results[0] >= 10f) points.add(p)
        }
        if (points.last() != rawPoints.last()) points.add(rawPoints.last())

        // Elevation gain: ignore small GPS jumps (< 3 m)
        var gain = 0.0
        var reference = rawPoints.first().alt
        for (p in rawPoints) {
            if (p.alt - reference >= 3) {
                gain += p.alt - reference
                reference = p.alt
            } else if (reference - p.alt >= 3) {
                reference = p.alt
            }
        }

        val start = pointTimes.firstOrNull { it != null } ?: System.currentTimeMillis()
        val end = pointTimes.lastOrNull { it != null } ?: start

        return Hike(
            id = start,
            startTime = start,
            durationSeconds = (end - start - pausedMs) / 1000,   // time without pauses
            distanceMeters = distance,
            elevationGain = gain,
            maxAltitude = rawPoints.maxOf { it.alt },
            points = points,
            name = gpxName
        )
    }

    /** GPX time is ISO 8601 in UTC, e.g. 2026-11-15T07:12:33Z */
    private fun parseTime(text: String): Long? = try {
        val format = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", java.util.Locale.US)
        format.timeZone = java.util.TimeZone.getTimeZone("UTC")
        format.parse(text.take(19))?.time
    } catch (e: Exception) {
        null
    }
}