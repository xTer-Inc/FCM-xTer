package com.xter.fcmxter.weather

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import com.xter.fcmxter.R
import com.xter.fcmxter.notification.LocalAlertNotifier
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * 100% free Open-Meteo weather client, Geocoding city search, GPS resolver with
 * coordinate fallback, local cache, and widget customization persistence.
 * Zero paid API keys required.
 */
object WeatherRepository {
    private const val PREFS_NAME = "xter_weather_prefs"
    private const val KEY_CONFIG_JSON = "widget_config_json"
    private const val KEY_WEATHER_CACHE_JSON = "weather_cache_json"
    private const val KEY_SAVED_LAT = "saved_lat"
    private const val KEY_SAVED_LON = "saved_lon"
    private const val KEY_SAVED_CITY = "saved_city"
    private const val KEY_SAVED_COUNTRY = "saved_country_code"
    private const val KEY_SAVED_TZ = "saved_timezone"
    private const val KEY_SAVED_LOCATIONS_LIST = "saved_locations_list_json"
    private const val KEY_LAST_ALERT_KEY = "last_alert_key"

    // Default fallback: Ho Chi Minh City, Vietnam
    private const val DEFAULT_LAT = 10.8231
    private const val DEFAULT_LON = 106.6297
    private const val DEFAULT_CITY = "TP. Hồ Chí Minh"

    fun loadConfig(context: Context): WeatherWidgetConfig {
        val prefs = context.applicationContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?: return WeatherWidgetConfig()
        val raw = prefs.getString(KEY_CONFIG_JSON, null) ?: return WeatherWidgetConfig()
        return parseConfigJson(raw)
    }

    fun saveConfig(context: Context, config: WeatherWidgetConfig) {
        val prefs = context.applicationContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?: return
        prefs.edit().putString(KEY_CONFIG_JSON, configToJson(config)).apply()
    }

    fun loadSavedLocation(context: Context): Triple<Double, Double, String> {
        val prefs = context.applicationContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?: return Triple(DEFAULT_LAT, DEFAULT_LON, DEFAULT_CITY)
        val lat = prefs.getString(KEY_SAVED_LAT, null)?.toDoubleOrNull() ?: DEFAULT_LAT
        val lon = prefs.getString(KEY_SAVED_LON, null)?.toDoubleOrNull() ?: DEFAULT_LON
        val city = prefs.getString(KEY_SAVED_CITY, DEFAULT_CITY).orEmpty().ifBlank { DEFAULT_CITY }
        return Triple(lat, lon, city)
    }

    fun saveLocation(
        context: Context,
        lat: Double,
        lon: Double,
        city: String,
        countryCode: String = "VN",
        timezoneId: String = "Asia/Ho_Chi_Minh"
    ) {
        val prefs = context.applicationContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?: return
        prefs.edit()
            .putString(KEY_SAVED_LAT, lat.toString())
            .putString(KEY_SAVED_LON, lon.toString())
            .putString(KEY_SAVED_CITY, city.ifBlank { DEFAULT_CITY })
            .putString(KEY_SAVED_COUNTRY, countryCode.ifBlank { "VN" })
            .putString(KEY_SAVED_TZ, timezoneId.ifBlank { "Asia/Ho_Chi_Minh" })
            .apply()
    }

    fun loadSavedCountryCode(context: Context): String {
        val prefs = context.applicationContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?: return "VN"
        return prefs.getString(KEY_SAVED_COUNTRY, "VN").orEmpty().ifBlank { "VN" }
    }

    fun loadSavedTimezone(context: Context): String {
        val prefs = context.applicationContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?: return "Asia/Ho_Chi_Minh"
        return prefs.getString(KEY_SAVED_TZ, "Asia/Ho_Chi_Minh").orEmpty().ifBlank { "Asia/Ho_Chi_Minh" }
    }

    fun loadSavedLocationsList(context: Context): List<CityOption> {
        val prefs = context.applicationContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?: return emptyList()
        val raw = prefs.getString(KEY_SAVED_LOCATIONS_LIST, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val out = ArrayList<CityOption>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                out.add(
                    CityOption(
                        name = o.optString("name"),
                        region = o.optString("region"),
                        country = o.optString("country"),
                        latitude = o.optDouble("lat"),
                        longitude = o.optDouble("lon"),
                        countryCode = o.optString("cc", "VN"),
                        timezoneId = o.optString("tz", "auto")
                    )
                )
            }
            out
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun addSavedLocation(context: Context, city: CityOption): List<CityOption> {
        val current = loadSavedLocationsList(context).toMutableList()
        current.removeAll { it.name.equals(city.name, ignoreCase = true) }
        current.add(0, city)
        val trimmed = current.take(10)
        persistSavedLocationsList(context, trimmed)
        return trimmed
    }

    fun removeSavedLocation(context: Context, city: CityOption): List<CityOption> {
        val next = loadSavedLocationsList(context).filterNot {
            it.name.equals(city.name, ignoreCase = true) && it.countryCode.equals(city.countryCode, ignoreCase = true)
        }
        persistSavedLocationsList(context, next)
        return next
    }

    private fun persistSavedLocationsList(context: Context, list: List<CityOption>) {
        val prefs = context.applicationContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?: return
        val arr = JSONArray()
        for (c in list) {
            arr.put(
                JSONObject()
                    .put("name", c.name)
                    .put("region", c.region)
                    .put("country", c.country)
                    .put("lat", c.latitude)
                    .put("lon", c.longitude)
                    .put("cc", c.countryCode)
                    .put("tz", c.timezoneId)
            )
        }
        prefs.edit().putString(KEY_SAVED_LOCATIONS_LIST, arr.toString()).apply()
    }

    fun loadCachedWeather(context: Context): WeatherData? {
        val prefs = context.applicationContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?: return null
        val raw = prefs.getString(KEY_WEATHER_CACHE_JSON, null) ?: return null
        return parseWeatherCacheJson(raw)
    }

    private fun saveCachedWeather(context: Context, data: WeatherData) {
        val prefs = context.applicationContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?: return
        prefs.edit().putString(KEY_WEATHER_CACHE_JSON, weatherToJson(data)).apply()
    }

    @SuppressLint("MissingPermission")
    fun resolveBestGpsLocation(context: Context): Triple<Double, Double, String>? {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!fine && !coarse) return null

        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )
        var best: Location? = null
        for (p in providers) {
            val loc = runCatching { lm.getLastKnownLocation(p) }.getOrNull() ?: continue
            if (best == null || loc.time > best.time) {
                best = loc
            }
        }
        val finalLoc = best ?: return null
        val saved = loadSavedLocation(context)
        val city = resolveCityName(context, finalLoc.latitude, finalLoc.longitude)
            ?: saved.third
        return Triple(finalLoc.latitude, finalLoc.longitude, city)
    }

    private fun resolveCityName(context: Context, lat: Double, lon: Double): String? {
        return VietnamLocationResolver.reverseGeocodeWardProvince(context, lat, lon)
    }

    fun fetchWeather(
        context: Context,
        useGpsIfEnabled: Boolean = true,
        overrideLocation: Triple<Double, Double, String>? = null,
        overrideCountryCode: String? = null,
        overrideTimezone: String? = null
    ): Result<WeatherData> {
        val config = loadConfig(context)
        val saved = loadSavedLocation(context)
        var countryCode = overrideCountryCode ?: loadSavedCountryCode(context)
        var tzHint = overrideTimezone ?: loadSavedTimezone(context)

        val location = when {
            overrideLocation != null -> {
                val formatted = if (countryCode.equals("VN", ignoreCase = true)) {
                    VietnamLocationResolver.normalizeDisplayLocation(overrideLocation.third)
                } else {
                    overrideLocation.third.trim()
                }
                val next = Triple(overrideLocation.first, overrideLocation.second, formatted)
                saveLocation(context, next.first, next.second, next.third, countryCode, tzHint)
                next
            }
            useGpsIfEnabled -> {
                val gps = resolveBestGpsLocation(context)
                if (gps != null) {
                    val movedMeters = VietnamLocationResolver.distanceMeters(
                        saved.first, saved.second, gps.first, gps.second
                    )
                    val shouldUpdateName = !config.autoFollowLocation ||
                        movedMeters >= 800f ||
                        VietnamLocationResolver.isCoarseOrUnaccented(saved.third)
                    val resolvedName = if (shouldUpdateName) {
                        VietnamLocationResolver.normalizeDisplayLocation(gps.third)
                    } else {
                        saved.third
                    }
                    countryCode = "VN"
                    tzHint = "Asia/Ho_Chi_Minh"
                    val next = Triple(gps.first, gps.second, resolvedName)
                    saveLocation(context, next.first, next.second, next.third, countryCode, tzHint)
                    next
                } else {
                    if (countryCode.equals("VN", true) && VietnamLocationResolver.isCoarseOrUnaccented(saved.third)) {
                        resolveCityName(context, saved.first, saved.second)?.let {
                            val next = Triple(saved.first, saved.second, it)
                            saveLocation(context, next.first, next.second, next.third, countryCode, tzHint)
                            next
                        } ?: saved
                    } else saved
                }
            }
            else -> {
                if (countryCode.equals("VN", true) && VietnamLocationResolver.isCoarseOrUnaccented(saved.third)) {
                    resolveCityName(context, saved.first, saved.second)?.let {
                        val next = Triple(saved.first, saved.second, it)
                        saveLocation(context, next.first, next.second, next.third, countryCode, tzHint)
                        next
                    } ?: saved
                } else saved
            }
        }

        val lat = location.first
        val lon = location.second
        val city = location.third

        return try {
            val urlStr = buildString {
                append("https://api.open-meteo.com/v1/forecast")
                append("?latitude=").append(lat)
                append("&longitude=").append(lon)
                append("&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m,uv_index,precipitation_probability")
                append("&hourly=temperature_2m,weather_code,precipitation_probability,uv_index")
                append("&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,uv_index_max,sunrise,sunset")
                append("&forecast_days=10")
                append("&timezone=auto")
            }
            val body = httpGet(urlStr)
            val parsed = parseOpenMeteoResponse(body, city, lat, lon, countryCode)
            saveLocation(context, lat, lon, city, parsed.countryCode, parsed.timezoneId)
            saveCachedWeather(context, parsed)
            maybeSendWeatherAlert(context, config, parsed)
            Result.success(parsed)
        } catch (t: Throwable) {
            val cached = loadCachedWeather(context)
            if (cached != null) Result.success(cached) else Result.failure(t)
        }
    }

    fun searchCities(query: String): List<CityOption> {
        return GlobalGeocoder.searchGlobal(query)
    }

    private fun httpGet(urlString: String): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 9_000
            readTimeout = 10_000
            setRequestProperty("User-Agent", "xTerFlow-Android/1.2.35")
        }
        return try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code")
            }
            BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun parseOpenMeteoResponse(
        body: String,
        cityName: String,
        lat: Double,
        lon: Double,
        countryCode: String = "VN"
    ): WeatherData {
        val root = JSONObject(body)
        val timezoneId = root.optString("timezone").ifBlank { "Asia/Ho_Chi_Minh" }
        val current = root.optJSONObject("current") ?: JSONObject()
        val hourlyObj = root.optJSONObject("hourly")
        val dailyObj = root.optJSONObject("daily")

        val hourlyList = ArrayList<HourlyForecast>()
        if (hourlyObj != null) {
            val times = hourlyObj.optJSONArray("time") ?: JSONArray()
            val temps = hourlyObj.optJSONArray("temperature_2m") ?: JSONArray()
            val codes = hourlyObj.optJSONArray("weather_code") ?: JSONArray()
            val probs = hourlyObj.optJSONArray("precipitation_probability") ?: JSONArray()
            val uvs = hourlyObj.optJSONArray("uv_index") ?: JSONArray()

            val currentTimeIso = current.optString("time", "")
            var startIdx = 0
            if (currentTimeIso.length >= 13) {
                val prefix = currentTimeIso.take(13)
                for (i in 0 until times.length()) {
                    if (times.optString(i).startsWith(prefix)) {
                        startIdx = i
                        break
                    }
                }
            }
            val endIdx = (startIdx + 24).coerceAtMost(times.length())
            for (i in startIdx until endIdx) {
                val rawTime = times.optString(i)
                val hhMm = if (rawTime.length >= 16) rawTime.substring(11, 16) else rawTime
                hourlyList.add(
                    HourlyForecast(
                        timeLabel = if (i == startIdx) "Bây giờ" else hhMm,
                        tempC = temps.optDouble(i, current.optDouble("temperature_2m", 28.0)),
                        weatherCode = codes.optInt(i, 0),
                        precipitationProb = probs.optInt(i, 0),
                        uvIndex = uvs.optDouble(i, 0.0)
                    )
                )
            }
        }

        val dailyList = ArrayList<DailyForecast>()
        if (dailyObj != null) {
            val dates = dailyObj.optJSONArray("time") ?: JSONArray()
            val maxT = dailyObj.optJSONArray("temperature_2m_max") ?: JSONArray()
            val minT = dailyObj.optJSONArray("temperature_2m_min") ?: JSONArray()
            val codes = dailyObj.optJSONArray("weather_code") ?: JSONArray()
            val probs = dailyObj.optJSONArray("precipitation_probability_max") ?: JSONArray()
            val uvs = dailyObj.optJSONArray("uv_index_max") ?: JSONArray()
            val sunrises = dailyObj.optJSONArray("sunrise") ?: JSONArray()
            val sunsets = dailyObj.optJSONArray("sunset") ?: JSONArray()
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)

            for (i in 0 until dates.length()) {
                val iso = dates.optString(i)
                val cal = Calendar.getInstance()
                runCatching { cal.time = sdf.parse(iso)!! }
                val weekday = vietnameseWeekdayShort(cal.get(Calendar.DAY_OF_WEEK))
                val dmLabel = if (iso.length >= 10) "${iso.substring(8, 10)}/${iso.substring(5, 7)}" else iso
                val sr = sunrises.optString(i).let { if (it.length >= 16) it.substring(11, 16) else "--:--" }
                val ss = sunsets.optString(i).let { if (it.length >= 16) it.substring(11, 16) else "--:--" }
                dailyList.add(
                    DailyForecast(
                        dateIso = iso,
                        dayLabel = if (i == 0) "Hôm nay" else dmLabel,
                        weekdayShort = weekday,
                        tempMaxC = maxT.optDouble(i, 30.0),
                        tempMinC = minT.optDouble(i, 24.0),
                        weatherCode = codes.optInt(i, 0),
                        precipitationProbMax = probs.optInt(i, 0),
                        uvIndexMax = uvs.optDouble(i, 0.0),
                        sunrise = sr,
                        sunset = ss
                    )
                )
            }
        }

        val todayDaily = dailyList.firstOrNull()
        return WeatherData(
            cityName = cityName,
            latitude = lat,
            longitude = lon,
            updatedAtMillis = System.currentTimeMillis(),
            currentTempC = current.optDouble("temperature_2m", 28.0),
            apparentTempC = current.optDouble("apparent_temperature", 30.0),
            humidityPercent = current.optInt("relative_humidity_2m", 70),
            windSpeedKmh = current.optDouble("wind_speed_10m", 8.0),
            weatherCode = current.optInt("weather_code", 0),
            uvIndexNow = current.optDouble("uv_index", todayDaily?.uvIndexMax ?: 0.0),
            precipitationProbNow = current.optInt("precipitation_probability", todayDaily?.precipitationProbMax ?: 0),
            sunriseToday = todayDaily?.sunrise ?: "--:--",
            sunsetToday = todayDaily?.sunset ?: "--:--",
            hourly = hourlyList,
            daily = dailyList,
            countryCode = countryCode,
            timezoneId = timezoneId
        )
    }

    private fun maybeSendWeatherAlert(context: Context, config: WeatherWidgetConfig, data: WeatherData) {
        val prefs = context.applicationContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) ?: return
        val dayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Asia/Ho_Chi_Minh")
        }.format(System.currentTimeMillis())

        val alertMsg = when {
            config.alertRainEnabled && data.precipitationProbNow >= 75 ->
                "rain|Khả năng mưa lớn ${data.precipitationProbNow}% tại ${data.cityName}. Nhớ mang theo áo mưa hoặc ô!"
            config.alertUvEnabled && data.uvIndexNow >= 8.0 ->
                "uv|Chỉ số UV rất cao (${data.uvIndexNow.toInt()}) tại ${data.cityName}. Nên chống nắng khi ra ngoài."
            config.alertExtremeTempEnabled && data.currentTempC >= 37.0 ->
                "heat|Nhiệt độ nắng nóng ${data.currentTempC.toInt()}°C tại ${data.cityName}. Chú ý bổ sung nước."
            config.alertExtremeTempEnabled && data.currentTempC <= 12.0 ->
                "cold|Trời rét ${data.currentTempC.toInt()}°C tại ${data.cityName}. Nhớ mặc ấm khi di chuyển."
            else -> null
        } ?: return

        val (kind, body) = alertMsg.split("|", limit = 2)
        val dedupKey = "$dayKey|$kind"
        if (prefs.getString(KEY_LAST_ALERT_KEY, "") == dedupKey) return
        val posted = LocalAlertNotifier.notifyWeatherAlert(context, "xTer Flow — Cảnh báo thời tiết", body)
        if (posted) {
            prefs.edit().putString(KEY_LAST_ALERT_KEY, dedupKey).apply()
        }
    }

    fun vietnameseWeekdayShort(dayOfWeek: Int): String = when (dayOfWeek) {
        Calendar.MONDAY -> "T2"
        Calendar.TUESDAY -> "T3"
        Calendar.WEDNESDAY -> "T4"
        Calendar.THURSDAY -> "T5"
        Calendar.FRIDAY -> "T6"
        Calendar.SATURDAY -> "T7"
        Calendar.SUNDAY -> "CN"
        else -> "T2"
    }

    fun weatherConditionLabel(code: Int): String = when (code) {
        0 -> "Trời quang"
        1 -> "Ít mây"
        2 -> "Có mây"
        3 -> "Nhiều mây"
        45, 48 -> "Sương mù"
        51, 53, 55, 56, 57 -> "Mưa phùn"
        61, 63, 65, 66, 67 -> "Mưa"
        71, 73, 75, 77 -> "Tuyết"
        80, 81, 82 -> "Mưa rào"
        85, 86 -> "Mưa tuyết"
        95, 96, 99 -> "Dông sét"
        else -> "Có mây"
    }

    fun weatherEmoji(code: Int): String = when (code) {
        0 -> "☀️"
        1 -> "🌤️"
        2 -> "⛅"
        3 -> "☁️"
        45, 48 -> "🌫️"
        51, 53, 55, 56, 57 -> "🌦️"
        61, 63, 65, 66, 67, 80, 81, 82 -> "🌧️"
        71, 73, 75, 77, 85, 86 -> "❄️"
        95, 96, 99 -> "⛈️"
        else -> "🌤️"
    }

    fun weatherDrawableRes(code: Int, isNight: Boolean = false): Int = when (code) {
        0 -> if (isNight) R.drawable.ic_weather_moon else R.drawable.ic_weather_sun
        1, 2 -> if (isNight) R.drawable.ic_weather_moon else R.drawable.ic_weather_partly_cloudy
        3 -> R.drawable.ic_weather_cloud
        45, 48 -> R.drawable.ic_weather_fog
        51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> R.drawable.ic_weather_rain
        71, 73, 75, 77, 85, 86 -> R.drawable.ic_weather_snow
        95, 96, 99 -> R.drawable.ic_weather_storm
        else -> if (isNight) R.drawable.ic_weather_moon else R.drawable.ic_weather_partly_cloudy
    }

    private fun configToJson(c: WeatherWidgetConfig): String = JSONObject()
        .put("layoutType", c.layoutType.id)
        .put("preset", c.preset.id)
        .put("showClock", c.showClock)
        .put("is24Hour", c.is24Hour)
        .put("useFlipClock", c.useFlipClock)
        .put("showSolarDate", c.showSolarDate)
        .put("showLunarDate", c.showLunarDate)
        .put("showCanChi", c.showCanChi)
        .put("showTemperature", c.showTemperature)
        .put("showWeatherIcon", c.showWeatherIcon)
        .put("showLocation", c.showLocation)
        .put("refreshIntervalMinutes", c.refreshIntervalMinutes)
        .put("autoGpsSync", c.autoGpsSync)
        .put("backgroundColorHex", c.backgroundColorHex)
        .put("backgroundOpacity", c.backgroundOpacity)
        .put("blurIntensity", c.blurIntensity)
        .put("cornerRadiusDp", c.cornerRadiusDp)
        .put("primaryTextColorHex", c.primaryTextColorHex)
        .put("secondaryTextColorHex", c.secondaryTextColorHex)
        .put("accentTextColorHex", c.accentTextColorHex)
        .put("clockFontSizeSp", c.clockFontSizeSp)
        .put("lunarFontSizeSp", c.lunarFontSizeSp)
        .put("weatherFontSizeSp", c.weatherFontSizeSp)
        .put("clockBold", c.clockBold)
        .put("lunarBold", c.lunarBold)
        .put("weatherBold", c.weatherBold)
        .put("iconStyle", c.iconStyle.id)
        .put("alignment", c.alignment.id)
        .put("alertRainEnabled", c.alertRainEnabled)
        .put("alertUvEnabled", c.alertUvEnabled)
        .put("alertExtremeTempEnabled", c.alertExtremeTempEnabled)
        .put("autoFollowLocation", c.autoFollowLocation)
        .put("fastLocationInterval", c.fastLocationInterval)
        .put("enable3DWeatherEffects", c.enable3DWeatherEffects)
        .put("renderQuality", c.renderQuality.id)
        .put("enableWidgetDynamicEffects", c.enableWidgetDynamicEffects)
        .put("showWidgetCelestial", c.showWidgetCelestial)
        .put("widgetMoonSizeDp", c.widgetMoonSizeDp.coerceIn(24, 96))
        .put("widgetSunSizeDp", c.widgetSunSizeDp.coerceIn(24, 96))
        .put("widgetCelestialPosition", c.widgetCelestialPosition.id)
        .toString()

    private fun parseConfigJson(raw: String): WeatherWidgetConfig = try {
        val o = JSONObject(raw)
        WeatherWidgetConfig(
            layoutType = WidgetLayoutType.fromId(o.optString("layoutType")),
            preset = WidgetStylePreset.fromId(o.optString("preset")),
            showClock = o.optBoolean("showClock", true),
            is24Hour = o.optBoolean("is24Hour", true),
            useFlipClock = o.optBoolean("useFlipClock", false),
            showSolarDate = o.optBoolean("showSolarDate", true),
            showLunarDate = o.optBoolean("showLunarDate", true),
            showCanChi = o.optBoolean("showCanChi", true),
            showTemperature = o.optBoolean("showTemperature", true),
            showWeatherIcon = o.optBoolean("showWeatherIcon", true),
            showLocation = o.optBoolean("showLocation", true),
            refreshIntervalMinutes = o.optInt("refreshIntervalMinutes", 30),
            autoGpsSync = o.optBoolean("autoGpsSync", true),
            backgroundColorHex = o.optString("backgroundColorHex", "#141828"),
            backgroundOpacity = o.optInt("backgroundOpacity", 64).coerceIn(0, 100),
            blurIntensity = o.optInt("blurIntensity", 24).coerceIn(0, 40),
            cornerRadiusDp = o.optInt("cornerRadiusDp", 24).coerceIn(0, 36),
            primaryTextColorHex = o.optString("primaryTextColorHex", "#FFFFFF"),
            secondaryTextColorHex = o.optString("secondaryTextColorHex", "#CBD5E1"),
            accentTextColorHex = o.optString("accentTextColorHex", "#38BDF8"),
            clockFontSizeSp = o.optInt("clockFontSizeSp", 42).coerceIn(22, 64),
            lunarFontSizeSp = o.optInt("lunarFontSizeSp", 13).coerceIn(10, 20),
            weatherFontSizeSp = o.optInt("weatherFontSizeSp", 18).coerceIn(12, 32),
            clockBold = o.optBoolean("clockBold", true),
            lunarBold = o.optBoolean("lunarBold", false),
            weatherBold = o.optBoolean("weatherBold", true),
            iconStyle = WidgetIconStyle.fromId(o.optString("iconStyle")),
            alignment = WidgetAlignment.fromId(o.optString("alignment")),
            alertRainEnabled = o.optBoolean("alertRainEnabled", true),
            alertUvEnabled = o.optBoolean("alertUvEnabled", true),
            alertExtremeTempEnabled = o.optBoolean("alertExtremeTempEnabled", true),
            autoFollowLocation = o.optBoolean("autoFollowLocation", false),
            fastLocationInterval = o.optBoolean("fastLocationInterval", false),
            enable3DWeatherEffects = o.optBoolean("enable3DWeatherEffects", true),
            renderQuality = RenderQuality.fromId(o.optString("renderQuality")),
            enableWidgetDynamicEffects = o.optBoolean("enableWidgetDynamicEffects", false),
            showWidgetCelestial = o.optBoolean("showWidgetCelestial", true),
            widgetMoonSizeDp = o.optInt("widgetMoonSizeDp", 52).coerceIn(24, 96),
            widgetSunSizeDp = o.optInt("widgetSunSizeDp", 52).coerceIn(24, 96),
            widgetCelestialPosition = WidgetCelestialPosition.fromId(o.optString("widgetCelestialPosition"))
        )
    } catch (_: Throwable) {
        WeatherWidgetConfig()
    }

    private fun weatherToJson(d: WeatherData): String {
        val hArr = JSONArray()
        for (h in d.hourly) {
            hArr.put(
                JSONObject()
                    .put("t", h.timeLabel)
                    .put("temp", h.tempC)
                    .put("code", h.weatherCode)
                    .put("prob", h.precipitationProb)
                    .put("uv", h.uvIndex)
            )
        }
        val dArr = JSONArray()
        for (day in d.daily) {
            dArr.put(
                JSONObject()
                    .put("iso", day.dateIso)
                    .put("label", day.dayLabel)
                    .put("wd", day.weekdayShort)
                    .put("max", day.tempMaxC)
                    .put("min", day.tempMinC)
                    .put("code", day.weatherCode)
                    .put("prob", day.precipitationProbMax)
                    .put("uv", day.uvIndexMax)
                    .put("sr", day.sunrise)
                    .put("ss", day.sunset)
            )
        }
        return JSONObject()
            .put("city", d.cityName)
            .put("lat", d.latitude)
            .put("lon", d.longitude)
            .put("updatedAt", d.updatedAtMillis)
            .put("temp", d.currentTempC)
            .put("appTemp", d.apparentTempC)
            .put("hum", d.humidityPercent)
            .put("wind", d.windSpeedKmh)
            .put("code", d.weatherCode)
            .put("uv", d.uvIndexNow)
            .put("prob", d.precipitationProbNow)
            .put("sr", d.sunriseToday)
            .put("ss", d.sunsetToday)
            .put("hourly", hArr)
            .put("daily", dArr)
            .put("cc", d.countryCode)
            .put("tz", d.timezoneId)
            .toString()
    }

    private fun parseWeatherCacheJson(raw: String): WeatherData? = try {
        val o = JSONObject(raw)
        val hArr = o.optJSONArray("hourly") ?: JSONArray()
        val hourly = ArrayList<HourlyForecast>(hArr.length())
        for (i in 0 until hArr.length()) {
            val h = hArr.optJSONObject(i) ?: continue
            hourly.add(
                HourlyForecast(
                    timeLabel = h.optString("t"),
                    tempC = h.optDouble("temp"),
                    weatherCode = h.optInt("code"),
                    precipitationProb = h.optInt("prob"),
                    uvIndex = h.optDouble("uv")
                )
            )
        }
        val dArr = o.optJSONArray("daily") ?: JSONArray()
        val daily = ArrayList<DailyForecast>(dArr.length())
        for (i in 0 until dArr.length()) {
            val day = dArr.optJSONObject(i) ?: continue
            daily.add(
                DailyForecast(
                    dateIso = day.optString("iso"),
                    dayLabel = day.optString("label"),
                    weekdayShort = day.optString("wd"),
                    tempMaxC = day.optDouble("max"),
                    tempMinC = day.optDouble("min"),
                    weatherCode = day.optInt("code"),
                    precipitationProbMax = day.optInt("prob"),
                    uvIndexMax = day.optDouble("uv"),
                    sunrise = day.optString("sr"),
                    sunset = day.optString("ss")
                )
            )
        }
        WeatherData(
            cityName = o.optString("city", DEFAULT_CITY),
            latitude = o.optDouble("lat", DEFAULT_LAT),
            longitude = o.optDouble("lon", DEFAULT_LON),
            updatedAtMillis = o.optLong("updatedAt", 0L),
            currentTempC = o.optDouble("temp", 28.0),
            apparentTempC = o.optDouble("appTemp", 30.0),
            humidityPercent = o.optInt("hum", 70),
            windSpeedKmh = o.optDouble("wind", 8.0),
            weatherCode = o.optInt("code", 0),
            uvIndexNow = o.optDouble("uv", 0.0),
            precipitationProbNow = o.optInt("prob", 0),
            sunriseToday = o.optString("sr", "--:--"),
            sunsetToday = o.optString("ss", "--:--"),
            hourly = hourly,
            daily = daily,
            countryCode = o.optString("cc", "VN"),
            timezoneId = o.optString("tz", "Asia/Ho_Chi_Minh")
        )
    } catch (_: Throwable) {
        null
    }
}
