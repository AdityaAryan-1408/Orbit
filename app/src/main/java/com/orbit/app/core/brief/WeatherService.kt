package com.orbit.app.core.brief

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import java.util.Locale
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

data class HourlyWeatherPoint(
    val label: String,
    val tempC: Int,
    val rainChancePercent: Int,
    val weatherCode: Int
)

data class WeatherSummary(
    val locationName: String,
    val temperatureC: Int,
    val highC: Int,
    val lowC: Int,
    val condition: String,
    val weatherCode: Int,
    val hourlyForecast: List<HourlyWeatherPoint> = emptyList()
)

@Serializable
private data class OpenMeteoResponse(
    val current_weather: CurrentWeatherDto? = null,
    val daily: DailyWeatherDto? = null,
    val hourly: HourlyWeatherDto? = null
)

@Serializable
private data class HourlyWeatherDto(
    val time: List<String> = emptyList(),
    val temperature_2m: List<Double> = emptyList(),
    val precipitation_probability: List<Int> = emptyList(),
    val weathercode: List<Int> = emptyList()
)

@Serializable
private data class CurrentWeatherDto(
    val temperature: Double = 0.0,
    val weathercode: Int = 0
)

@Serializable
private data class DailyWeatherDto(
    val temperature_2m_max: List<Double> = emptyList(),
    val temperature_2m_min: List<Double> = emptyList()
)

@Singleton
class WeatherService @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val json = Json { ignoreUnknownKeys = true }

    fun hasLocationPermission(): Boolean {
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return coarse || fine
    }

    @SuppressLint("MissingPermission")
    suspend fun fetchCurrentWeather(): Result<WeatherSummary> = withContext(Dispatchers.IO) {
        runCatching {
            if (!hasLocationPermission()) error("Location permission not granted")

            val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            val providers = listOf(
                LocationManager.NETWORK_PROVIDER,
                LocationManager.GPS_PROVIDER,
                LocationManager.PASSIVE_PROVIDER
            )
            var best: Location? = null
            for (provider in providers) {
                if (lm.isProviderEnabled(provider)) {
                    val loc = runCatching { lm.getLastKnownLocation(provider) }.getOrNull()
                    if (loc != null && (best == null || loc.time > best.time)) {
                        best = loc
                    }
                }
            }
            val location = best ?: error("Location unavailable — open Maps once to warm up GPS")

            val urlStr = "https://api.open-meteo.com/v1/forecast" +
                "?latitude=${location.latitude}&longitude=${location.longitude}" +
                "&current_weather=true&daily=temperature_2m_max,temperature_2m_min" +
                "&hourly=temperature_2m,precipitation_probability,weathercode&forecast_days=2&timezone=auto"
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("User-Agent", "OrbitAndroid/1.0")
            }
            val code = conn.responseCode
            if (code !in 200..299) error("Weather HTTP $code")
            val body = conn.inputStream.bufferedReader().readText()
            val parsed = json.decodeFromString<OpenMeteoResponse>(body)
            val current = parsed.current_weather ?: error("Missing weather data")
            val high = parsed.daily?.temperature_2m_max?.firstOrNull()?.roundToInt()
                ?: current.temperature.roundToInt()
            val low = parsed.daily?.temperature_2m_min?.firstOrNull()?.roundToInt()
                ?: current.temperature.roundToInt()

            val locationName = resolveLocationName(location.latitude, location.longitude)
            val hourlyList = buildHourlyStrip(parsed.hourly, current.temperature.roundToInt(), current.weathercode)

            WeatherSummary(
                locationName = locationName,
                temperatureC = current.temperature.roundToInt(),
                highC = high,
                lowC = low,
                condition = wmoDescription(current.weathercode),
                weatherCode = current.weathercode,
                hourlyForecast = hourlyList
            )
        }
    }

    private fun buildHourlyStrip(
        hourly: HourlyWeatherDto?,
        fallbackTemp: Int,
        fallbackCode: Int
    ): List<HourlyWeatherPoint> {
        if (hourly == null || hourly.time.isEmpty()) return emptyList()
        val nowHour = java.time.LocalDateTime.now()
            .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH"))
        val startIdx = hourly.time.indexOfFirst { it.startsWith(nowHour) }.coerceAtLeast(0)
        val offsets = listOf(0 to "Now", 3 to "+3h", 6 to "+6h", 9 to "+9h")
        return offsets.mapNotNull { (offset, label) ->
            val idx = startIdx + offset
            if (idx >= hourly.time.size) return@mapNotNull null
            HourlyWeatherPoint(
                label = label,
                tempC = hourly.temperature_2m.getOrNull(idx)?.roundToInt() ?: fallbackTemp,
                rainChancePercent = hourly.precipitation_probability.getOrNull(idx) ?: 0,
                weatherCode = hourly.weathercode.getOrNull(idx) ?: fallbackCode
            )
        }
    }

    @Suppress("DEPRECATION")
    private fun resolveLocationName(lat: Double, lon: Double): String {
        return runCatching {
            val geocoder = Geocoder(context, Locale.getDefault())
            val addresses = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                var result: List<android.location.Address>? = null
                val latch = java.util.concurrent.CountDownLatch(1)
                geocoder.getFromLocation(lat, lon, 1) { list ->
                    result = list
                    latch.countDown()
                }
                latch.await(2, java.util.concurrent.TimeUnit.SECONDS)
                result
            } else {
                geocoder.getFromLocation(lat, lon, 1)
            }
            val addr = addresses?.firstOrNull()
            addr?.locality
                ?: addr?.subAdminArea
                ?: addr?.adminArea
                ?: "Your Location"
        }.getOrDefault("Your Location")
    }

    private fun wmoDescription(code: Int): String = when (code) {
        0 -> "Clear sky"
        1, 2 -> "Partly cloudy"
        3 -> "Overcast"
        45, 48 -> "Foggy"
        51, 53, 55 -> "Drizzle"
        61, 63, 65 -> "Rain"
        71, 73, 75 -> "Snow"
        80, 81, 82 -> "Showers"
        95, 96, 99 -> "Thunderstorm"
        else -> "Fair"
    }
}
