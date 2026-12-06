# ⛰️ TrailLog – Hiking Tracker

Android app to record hiking trips, built for the **Mobile Systems** course at Bialystok University of Technology.

**Authors:** Tomás Dias and Paulo Moura

## Features

- **Live GPS tracking** – route, distance, time, altitude, climb, speed and pace
- **Weather** at your location – current conditions and 3-day forecast
- **3 map types** – Terrain (topographic), Satellite and Streets
- **Photos** taken during the hike, shown on the map at the place they were taken
- **Hike history** – summary, route map, elevation profile, splits per km and photo gallery
- **Import GPX** files from Strava, Garmin and other apps (pauses are detected automatically)
- Name, rename, share and delete hikes
- Automatic **dark mode**

## Project requirements

| Requirement | How it is used |
|---|---|
| Sensor | **GPS** (location, altitude, speed) and **camera** (photos) |
| API call | **Open-Meteo** weather API (free, no key) |
| External library | **osmdroid** (maps), **Retrofit** (HTTP), **Gson** (JSON) |

## Technologies

- Kotlin + Jetpack Compose + Material 3
- MVVM: all logic and data are in `HikeViewModel`, which survives screen rotation
- Maps: osmdroid with Esri map tiles
- Local storage: SharedPreferences + Gson

## Project structure

| File | Content |
|---|---|
| `MainActivity.kt` | Theme, top bar, bottom navigation, location permission |
| `HikeViewModel.kt` | GPS, timer, statistics, photos, GPX import, weather loading |
| `WeatherApi.kt` | Retrofit service for Open-Meteo |
| `Screens.kt` | All the screens: hike, history, map, elevation chart, splits |
| `Models.kt` | Data classes, local storage, GPX parser |

## How to run

1. Open the project in Android Studio.
2. Run it on an emulator or an Android phone (API 24+).
3. Allow the location permission.
4. On the emulator, simulate the GPS in **Extended Controls → Location** (single point or route).
