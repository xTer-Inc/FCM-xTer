package com.xter.fcmxter.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.RemoteViews
import com.xter.fcmxter.R
import com.xter.fcmxter.calendar.LunarConverter
import com.xter.fcmxter.calendar.XiaomiLunarReader
import com.xter.fcmxter.weather.CelestialTracker
import com.xter.fcmxter.weather.RealisticCelestialRenderer
import com.xter.fcmxter.weather.SkyTimeOfDay
import com.xter.fcmxter.weather.WeatherData
import com.xter.fcmxter.weather.WeatherRepository
import com.xter.fcmxter.weather.WeatherWidgetConfig
import com.xter.fcmxter.weather.WidgetAlignment
import com.xter.fcmxter.weather.WidgetLayoutType
import com.xter.fcmxter.weather.WidgetStylePreset
import java.util.Calendar
import java.util.TimeZone

/**
 * xTer Flow Home Screen Widget Provider supporting 6+ visual layouts & 8 Widget Themes
 * (including Dynamic Weather Sky & Cosmic Dark), bundled vector drawable icons (zero broken emojis),
 * photorealistic Moon Phase / Solar Eclipse bitmap, live HH:mm + subtle ss TextClock,
 * full Vietnamese solar date, concise lunar line, 7-day eclipse badge, and 3 independent click zones.
 */
class xTerWeatherWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val config = WeatherRepository.loadConfig(context)
        val weather = WeatherRepository.loadCachedWeather(context)
        for (appWidgetId in appWidgetIds) {
            runCatching {
                val views = buildRemoteViews(context, config, weather)
                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        if (action == Intent.ACTION_DATE_CHANGED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED ||
            action == Intent.ACTION_LOCALE_CHANGED ||
            action == ACTION_FORCE_REFRESH
        ) {
            updateAllWidgets(context)
        }
    }

    companion object {
        const val ACTION_FORCE_REFRESH = "com.xter.fcmxter.ACTION_FORCE_WIDGET_REFRESH"

        fun updateAllWidgets(context: Context) {
            val appCtx = context.applicationContext ?: context
            runCatching {
                val mgr = AppWidgetManager.getInstance(appCtx) ?: return
                val cn = ComponentName(appCtx, xTerWeatherWidgetProvider::class.java)
                val ids = mgr.getAppWidgetIds(cn)
                if (ids.isEmpty()) return
                val config = WeatherRepository.loadConfig(appCtx)
                val weather = WeatherRepository.loadCachedWeather(appCtx)
                for (id in ids) {
                    mgr.updateAppWidget(id, buildRemoteViews(appCtx, config, weather))
                }
            }
        }

        fun requestPinWidget(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
            return runCatching {
                val mgr = AppWidgetManager.getInstance(context) ?: return@runCatching false
                if (!mgr.isRequestPinAppWidgetSupported) return@runCatching false
                val cn = ComponentName(context, xTerWeatherWidgetProvider::class.java)
                mgr.requestPinAppWidget(cn, null, null)
            }.getOrDefault(false)
        }

        private fun parseHexColor(hex: String, fallback: Int): Int =
            runCatching { Color.parseColor(hex) }.getOrDefault(fallback)

        private fun blendColor(base: Int, tint: Int, ratio: Float): Int {
            val inv = 1f - ratio
            val r = (Color.red(base) * inv + Color.red(tint) * ratio).toInt().coerceIn(0, 255)
            val g = (Color.green(base) * inv + Color.green(tint) * ratio).toInt().coerceIn(0, 255)
            val b = (Color.blue(base) * inv + Color.blue(tint) * ratio).toInt().coerceIn(0, 255)
            return Color.rgb(r, g, b)
        }

        private fun isLightColor(color: Int): Boolean {
            val lum = 0.299 * Color.red(color) + 0.587 * Color.green(color) + 0.114 * Color.blue(color)
            return lum > 175
        }

        private fun vietnameseWeekdayFull(dayOfWeek: Int): String = when (dayOfWeek) {
            Calendar.MONDAY -> "Thứ Hai"
            Calendar.TUESDAY -> "Thứ Ba"
            Calendar.WEDNESDAY -> "Thứ Tư"
            Calendar.THURSDAY -> "Thứ Năm"
            Calendar.FRIDAY -> "Thứ Sáu"
            Calendar.SATURDAY -> "Thứ Bảy"
            Calendar.SUNDAY -> "Chủ Nhật"
            else -> "Thứ Hai"
        }

        private fun renderAtmosphericGlassBitmap(
            config: WeatherWidgetConfig,
            weatherCode: Int,
            skyTime: SkyTimeOfDay
        ): Bitmap {
            val w = 800
            val h = 360
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)

            val userBase = parseHexColor(config.backgroundColorHex, Color.parseColor("#141828"))
            val alpha = ((config.backgroundOpacity.coerceIn(0, 100) / 100f) * 255).toInt()
            val radius = config.cornerRadiusDp.coerceIn(0, 36) * 2.3f
            val rect = RectF(2f, 2f, w - 2f, h - 2f)

            val isRainOrStorm = weatherCode in listOf(51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82, 95, 96, 99)
            val isCloudyOrFog = weatherCode in listOf(2, 3, 45, 48)
            val lightTheme = config.preset == WidgetStylePreset.CLEAN_LIGHT ||
                (config.preset != WidgetStylePreset.DYNAMIC_WEATHER && isLightColor(userBase))

            val (topCol, botCol, glowCol) = when (config.preset) {
                WidgetStylePreset.DYNAMIC_WEATHER -> when {
                    weatherCode in listOf(95, 96, 99) -> Triple(
                        Color.parseColor("#0F172A"),
                        Color.parseColor("#312E81"),
                        Color.argb((alpha * 0.30f).toInt(), 129, 140, 248)
                    )
                    isRainOrStorm -> Triple(
                        Color.parseColor("#162C47"),
                        Color.parseColor("#334155"),
                        Color.argb((alpha * 0.28f).toInt(), 56, 189, 248)
                    )
                    skyTime == SkyTimeOfDay.NIGHT -> Triple(
                        Color.parseColor("#060919"),
                        Color.parseColor("#1E2952"),
                        Color.argb((alpha * 0.26f).toInt(), 148, 163, 184)
                    )
                    skyTime == SkyTimeOfDay.DAWN || skyTime == SkyTimeOfDay.DUSK -> Triple(
                        Color.parseColor("#1E2952"),
                        Color.parseColor("#7E22CE"),
                        Color.argb((alpha * 0.36f).toInt(), 251, 146, 60)
                    )
                    skyTime == SkyTimeOfDay.GOLDEN_HOUR -> Triple(
                        Color.parseColor("#1E3A8A"),
                        Color.parseColor("#C2410C"),
                        Color.argb((alpha * 0.36f).toInt(), 253, 224, 71)
                    )
                    else -> Triple(
                        Color.parseColor("#0284C7"),
                        Color.parseColor("#1E40AF"),
                        Color.argb((alpha * 0.32f).toInt(), 125, 211, 252)
                    )
                }
                WidgetStylePreset.COSMIC_DARK -> Triple(
                    Color.parseColor("#060818"),
                    Color.parseColor("#1E1B4B"),
                    Color.argb((alpha * 0.28f).toInt(), 147, 197, 253)
                )
                WidgetStylePreset.SUNSET_GRADIENT -> Triple(
                    Color.parseColor("#4A1942"),
                    Color.parseColor("#C2410C"),
                    Color.argb((alpha * 0.36f).toInt(), 251, 191, 36)
                )
                WidgetStylePreset.CYBER_NEON -> Triple(
                    Color.parseColor("#09061A"),
                    Color.parseColor("#1E103C"),
                    Color.argb((alpha * 0.34f).toInt(), 34, 211, 238)
                )
                WidgetStylePreset.CLEAN_LIGHT -> Triple(
                    blendColor(userBase, Color.parseColor("#FFFFFF"), 0.45f),
                    blendColor(userBase, Color.parseColor("#E0F2FE"), 0.45f),
                    Color.argb((alpha * 0.20f).toInt(), 56, 189, 248)
                )
                WidgetStylePreset.HYPEROS_DARK -> Triple(
                    blendColor(userBase, Color.parseColor("#0B0D14"), 0.4f),
                    blendColor(userBase, Color.parseColor("#1E293B"), 0.4f),
                    Color.argb((alpha * 0.16f).toInt(), 96, 165, 250)
                )
                WidgetStylePreset.MINIMAL_TRANSPARENT -> Triple(
                    userBase,
                    userBase,
                    Color.TRANSPARENT
                )
                WidgetStylePreset.SOFT_GLASS -> {
                    val tintTop = if (skyTime == SkyTimeOfDay.NIGHT) Color.parseColor("#0F172A") else Color.parseColor("#0C4A6E")
                    val tintBot = if (skyTime == SkyTimeOfDay.NIGHT) Color.parseColor("#1E1B4B") else Color.parseColor("#1E3A8A")
                    Triple(
                        blendColor(userBase, tintTop, 0.45f),
                        blendColor(userBase, tintBot, 0.48f),
                        Color.argb((alpha * 0.22f).toInt(), 56, 189, 248)
                    )
                }
            }

            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, w.toFloat(), h.toFloat(),
                    Color.argb(alpha, Color.red(topCol), Color.green(topCol), Color.blue(topCol)),
                    Color.argb(alpha, Color.red(botCol), Color.green(botCol), Color.blue(botCol)),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRoundRect(rect, radius, radius, bgPaint)

            val clipPath = android.graphics.Path().apply {
                addRoundRect(rect, radius, radius, android.graphics.Path.Direction.CW)
            }
            canvas.save()
            canvas.clipPath(clipPath)

            val isMinimal = config.preset == WidgetStylePreset.MINIMAL_TRANSPARENT
            if (!isMinimal && alpha > 20) {
                if (Color.alpha(glowCol) > 0) {
                    val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = RadialGradient(
                            w * 0.80f, h * 0.22f, w * 0.48f,
                            glowCol,
                            Color.TRANSPARENT,
                            Shader.TileMode.CLAMP
                        )
                    }
                    canvas.drawRect(rect, glowPaint)
                }

                // Cyber Neon secondary corner violet glow
                if (config.preset == WidgetStylePreset.CYBER_NEON) {
                    val neonLeft = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = RadialGradient(
                            w * 0.14f, h * 0.85f, w * 0.42f,
                            Color.argb((alpha * 0.30f).toInt(), 168, 85, 247),
                            Color.TRANSPARENT,
                            Shader.TileMode.CLAMP
                        )
                    }
                    canvas.drawRect(rect, neonLeft)
                }

                // Atmospheric Starfield for Cosmic Dark or night Dynamic Weather / Soft Glass
                val drawStars = config.preset == WidgetStylePreset.COSMIC_DARK ||
                    ((config.preset == WidgetStylePreset.DYNAMIC_WEATHER || config.preset == WidgetStylePreset.SOFT_GLASS) &&
                        !lightTheme && skyTime == SkyTimeOfDay.NIGHT)
                if (drawStars) {
                    val starPaint = Paint(Paint.ANTI_ALIAS_FLAG)
                    val coords = arrayOf(
                        Triple(0.10f, 0.16f, 2.3f), Triple(0.22f, 0.11f, 1.8f),
                        Triple(0.35f, 0.24f, 2.6f), Triple(0.49f, 0.14f, 1.9f),
                        Triple(0.61f, 0.22f, 2.4f), Triple(0.70f, 0.10f, 2.0f),
                        Triple(0.44f, 0.36f, 1.7f), Triple(0.27f, 0.42f, 2.1f),
                        Triple(0.56f, 0.46f, 1.9f), Triple(0.16f, 0.56f, 1.6f),
                        Triple(0.88f, 0.52f, 2.2f), Triple(0.92f, 0.20f, 1.8f)
                    )
                    for ((sx, sy, sr) in coords) {
                        starPaint.color = Color.argb(135, 241, 245, 249)
                        canvas.drawCircle(w * sx, h * sy, sr, starPaint)
                    }
                }

                // Volumetric clouds & rain streaks baked subtly onto DYNAMIC_WEATHER preset
                if (config.preset == WidgetStylePreset.DYNAMIC_WEATHER) {
                    if (isCloudyOrFog || isRainOrStorm) {
                        val cloudColor = if (isRainOrStorm) Color.rgb(148, 163, 184) else Color.WHITE
                        val puffs = arrayOf(
                            Triple(0.25f, 0.22f, 130f),
                            Triple(0.36f, 0.18f, 155f),
                            Triple(0.50f, 0.24f, 120f),
                            Triple(0.74f, 0.30f, 140f)
                        )
                        val cPaint = Paint(Paint.ANTI_ALIAS_FLAG)
                        for ((px, py, pr) in puffs) {
                            cPaint.shader = RadialGradient(
                                w * px, h * py, pr,
                                Color.argb(46, Color.red(cloudColor), Color.green(cloudColor), Color.blue(cloudColor)),
                                Color.TRANSPARENT,
                                Shader.TileMode.CLAMP
                            )
                            canvas.drawCircle(w * px, h * py, pr, cPaint)
                        }
                    }
                    if (isRainOrStorm) {
                        val rainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = Color.argb(62, 186, 230, 253)
                            strokeWidth = 2.4f
                            strokeCap = Paint.Cap.ROUND
                        }
                        for (i in 0..14) {
                            val rx = (i * 57f + 22f) % w
                            val ry = (i * 41f + 15f) % (h * 0.75f)
                            canvas.drawLine(rx, ry, rx - 10f, ry + 34f, rainPaint)
                        }
                    }
                }

                // Top specular glass highlight
                val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, 0f, 0f, h * 0.44f,
                        Color.argb(if (lightTheme) 55 else 34, 255, 255, 255),
                        Color.TRANSPARENT,
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(rect, sheenPaint)
            }
            canvas.restore()

            if (!isMinimal) {
                val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = when {
                        config.preset == WidgetStylePreset.CYBER_NEON -> Color.argb(140, 34, 211, 238)
                        lightTheme -> Color.argb(46, 15, 23, 42)
                        else -> Color.argb(68, 255, 255, 255)
                    }
                    style = Paint.Style.STROKE
                    strokeWidth = if (config.preset == WidgetStylePreset.CYBER_NEON) 3.0f else 2.6f
                }
                canvas.drawRoundRect(rect, radius, radius, strokePaint)
            }
            return bmp
        }

        fun buildRemoteViews(
            context: Context,
            config: WeatherWidgetConfig,
            weather: WeatherData?
        ): RemoteViews {
            val layoutRes = when {
                config.useFlipClock || config.layoutType == WidgetLayoutType.FLIP_CLOCK -> R.layout.widget_weather_flip
                config.layoutType == WidgetLayoutType.SMALL -> R.layout.widget_weather_small
                config.layoutType == WidgetLayoutType.COMPACT -> R.layout.widget_weather_compact
                config.layoutType == WidgetLayoutType.WEEK_COMPACT ||
                    config.layoutType == WidgetLayoutType.WEEK_WEATHER -> R.layout.widget_weather_week
                else -> R.layout.widget_weather_large
            }
            val rv = RemoteViews(context.packageName, layoutRes)

            val primaryColor = parseHexColor(config.primaryTextColorHex, Color.WHITE)
            val secondaryColor = parseHexColor(config.secondaryTextColorHex, Color.parseColor("#E2E8F0"))
            val accentColor = parseHexColor(config.accentTextColorHex, Color.parseColor("#7DD3FC"))

            val cityTzId = weather?.timezoneId?.takeIf { it.isNotBlank() }
                ?: WeatherRepository.loadSavedTimezone(context)
            val sunStatus = CelestialTracker.computeSunStatus(
                sunrise = weather?.sunriseToday.orEmpty(),
                sunset = weather?.sunsetToday.orEmpty(),
                timezoneId = cityTzId
            )
            val isNight = !sunStatus.isDaytime
            val weatherCode = weather?.weatherCode ?: 1

            // Atmospheric translucent rounded glass background synced to chosen preset & live weather
            rv.setImageViewBitmap(
                R.id.widget_bg_image,
                renderAtmosphericGlassBitmap(config, weatherCode, sunStatus.skyTime)
            )

            // Vietnam UTC+7 date & lunar calendar (locked to UTC+7)
            val vnCal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"))
            val dd = vnCal.get(Calendar.DAY_OF_MONTH)
            val mm = vnCal.get(Calendar.MONTH) + 1
            val yy = vnCal.get(Calendar.YEAR)
            val wdFull = vietnameseWeekdayFull(vnCal.get(Calendar.DAY_OF_WEEK))
            val lunarResult = XiaomiLunarReader.getLunarForDate(context, dd, mm, yy)
            val lunar = lunarResult.date
            val yearCanChi = LunarConverter.getYearCanChi(lunar.year)

            val hourVal = if (config.is24Hour) {
                vnCal.get(Calendar.HOUR_OF_DAY)
            } else {
                val h = vnCal.get(Calendar.HOUR)
                if (h == 0) 12 else h
            }
            val minVal = vnCal.get(Calendar.MINUTE)
            val hourStr = hourVal.toString().padStart(2, '0')
            val minStr = minVal.toString().padStart(2, '0')

            val alignGravity = when (config.alignment) {
                WidgetAlignment.LEFT -> Gravity.START
                WidgetAlignment.CENTER -> Gravity.CENTER_HORIZONTAL
                WidgetAlignment.RIGHT -> Gravity.END
            }
            rv.setInt(R.id.widget_text_column, "setGravity", alignGravity)

            // 1. Clock Area (HH:mm + subtle ss)
            if (layoutRes == R.layout.widget_weather_flip) {
                rv.setTextViewText(R.id.widget_flip_hour, hourStr)
                rv.setTextViewText(R.id.widget_flip_minute, minStr)
                rv.setTextColor(R.id.widget_flip_hour, primaryColor)
                rv.setTextColor(R.id.widget_flip_minute, primaryColor)
                rv.setViewVisibility(R.id.widget_clock_zone, if (config.showClock) View.VISIBLE else View.GONE)
            } else {
                val clockFormat = if (config.is24Hour) "HH:mm" else "hh:mm"
                rv.setCharSequence(R.id.widget_clock, "setFormat24Hour", clockFormat)
                rv.setCharSequence(R.id.widget_clock, "setFormat12Hour", clockFormat)
                rv.setTextColor(R.id.widget_clock, primaryColor)
                rv.setTextColor(R.id.widget_clock_seconds, accentColor)
                val safeClockSp = when (layoutRes) {
                    R.layout.widget_weather_small -> config.clockFontSizeSp.coerceIn(22, 32).toFloat()
                    R.layout.widget_weather_compact -> config.clockFontSizeSp.coerceIn(26, 38).toFloat()
                    R.layout.widget_weather_week -> config.clockFontSizeSp.coerceIn(26, 40).toFloat()
                    else -> config.clockFontSizeSp.coerceIn(30, 50).toFloat()
                }
                rv.setTextViewTextSize(R.id.widget_clock, TypedValue.COMPLEX_UNIT_SP, safeClockSp)
                rv.setTextViewTextSize(
                    R.id.widget_clock_seconds,
                    TypedValue.COMPLEX_UNIT_SP,
                    (safeClockSp * 0.36f).coerceIn(10f, 17f)
                )
                rv.setViewVisibility(R.id.widget_clock_zone, if (config.showClock) View.VISIBLE else View.GONE)
            }

            // 2. Solar Date & Clean Non-Truncated Lunar Line
            val solarLine = if (layoutRes == R.layout.widget_weather_small) {
                "${WeatherRepository.vietnameseWeekdayShort(vnCal.get(Calendar.DAY_OF_WEEK))}, $dd/$mm"
            } else {
                "$wdFull, $dd tháng $mm"
            }
            val lunarLine = buildString {
                append(if (layoutRes == R.layout.widget_weather_small) "ÂL " else "Âm lịch ")
                append("${lunar.day}/${lunar.month}${if (lunar.isLeap) "N" else ""}")
                if (config.showCanChi && layoutRes != R.layout.widget_weather_small) {
                    append(" • $yearCanChi")
                }
            }
            rv.setTextViewText(R.id.widget_solar_date, solarLine)
            rv.setTextColor(R.id.widget_solar_date, secondaryColor)
            rv.setTextViewTextSize(
                R.id.widget_solar_date,
                TypedValue.COMPLEX_UNIT_SP,
                config.lunarFontSizeSp.coerceIn(10, 15).toFloat()
            )
            rv.setViewVisibility(R.id.widget_solar_date, if (config.showSolarDate) View.VISIBLE else View.GONE)

            rv.setTextViewText(R.id.widget_lunar_date, lunarLine)
            rv.setTextColor(R.id.widget_lunar_date, accentColor)
            rv.setTextViewTextSize(
                R.id.widget_lunar_date,
                TypedValue.COMPLEX_UNIT_SP,
                config.lunarFontSizeSp.coerceIn(10, 14).toFloat()
            )
            rv.setViewVisibility(R.id.widget_lunar_date, if (config.showLunarDate) View.VISIBLE else View.GONE)

            // 3. Weather Area — Crisp Vector Drawables + Photorealistic Moon / Eclipse Bitmap
            val tempStr = weather?.let { "${it.currentTempC.toInt()}°" } ?: "--°"
            val iconRes = WeatherRepository.weatherDrawableRes(weatherCode, isNight = isNight)
            val cityStr = weather?.cityName?.takeIf { it.isNotBlank() }
                ?: WeatherRepository.loadSavedLocation(context).third
            val condStr = weather?.let { WeatherRepository.weatherConditionLabel(it.weatherCode) }
                ?: "Chạm cập nhật"
            val todayDaily = weather?.daily?.firstOrNull()
            val hiLoStr = if (todayDaily != null) {
                "Cao ${todayDaily.tempMaxC.toInt()}° • Thấp ${todayDaily.tempMinC.toInt()}°"
            } else {
                ""
            }

            rv.setImageViewResource(R.id.widget_weather_icon, iconRes)
            rv.setViewVisibility(R.id.widget_weather_icon, if (config.showWeatherIcon) View.VISIBLE else View.GONE)

            // Render photorealistic textured Moon bitmap at night (or Cosmic Dark theme), or Solar Eclipse Sun bitmap if active today
            val solarEclipseProgress = CelestialTracker.getActiveSolarEclipseProgress()
            val showMoonOrEclipse = config.showWeatherIcon &&
                (isNight || config.preset == WidgetStylePreset.COSMIC_DARK || solarEclipseProgress > 0.05f)
            if (showMoonOrEclipse) {
                val bmp = if (solarEclipseProgress > 0.05f && !isNight) {
                    RealisticCelestialRenderer.renderSunBitmap(sizePx = 96, eclipseFraction = solarEclipseProgress)
                } else {
                    val moonInfo = CelestialTracker.computeMoonPhase()
                    CelestialTracker.renderMoonPhaseBitmap(moonInfo, sizePx = 96)
                }
                rv.setImageViewBitmap(R.id.widget_moon_phase, bmp)
                rv.setViewVisibility(R.id.widget_moon_phase, View.VISIBLE)
            } else {
                rv.setViewVisibility(R.id.widget_moon_phase, View.GONE)
            }

            rv.setTextViewText(R.id.widget_weather_temp, tempStr)
            rv.setTextColor(R.id.widget_weather_temp, primaryColor)
            val safeTempSp = when (layoutRes) {
                R.layout.widget_weather_small -> config.weatherFontSizeSp.coerceIn(16, 22).toFloat()
                R.layout.widget_weather_compact -> config.weatherFontSizeSp.coerceIn(18, 26).toFloat()
                else -> config.weatherFontSizeSp.coerceIn(22, 32).toFloat()
            }
            rv.setTextViewTextSize(R.id.widget_weather_temp, TypedValue.COMPLEX_UNIT_SP, safeTempSp)
            rv.setViewVisibility(R.id.widget_weather_temp, if (config.showTemperature) View.VISIBLE else View.GONE)

            rv.setTextViewText(R.id.widget_condition, condStr)
            rv.setTextColor(R.id.widget_condition, secondaryColor)
            rv.setViewVisibility(
                R.id.widget_condition,
                if (layoutRes == R.layout.widget_weather_large || layoutRes == R.layout.widget_weather_week) {
                    View.VISIBLE
                } else View.GONE
            )

            rv.setTextViewText(R.id.widget_hi_lo, hiLoStr)
            rv.setTextColor(R.id.widget_hi_lo, secondaryColor)
            rv.setViewVisibility(
                R.id.widget_hi_lo,
                if (hiLoStr.isNotBlank() &&
                    layoutRes != R.layout.widget_weather_small &&
                    layoutRes != R.layout.widget_weather_compact
                ) View.VISIBLE else View.GONE
            )

            rv.setTextViewText(R.id.widget_weather_location, cityStr)
            rv.setTextColor(R.id.widget_weather_location, accentColor)
            rv.setViewVisibility(
                R.id.widget_weather_location,
                if (config.showLocation && layoutRes != R.layout.widget_weather_small) View.VISIBLE else View.GONE
            )

            // 4. Optional Eclipse Alert Badge (only on layouts containing widget_eclipse_badge)
            if (layoutRes == R.layout.widget_weather_large ||
                layoutRes == R.layout.widget_weather_week ||
                layoutRes == R.layout.widget_weather_flip
            ) {
                val eclipseAlert = CelestialTracker.getUpcomingEclipseAlert(windowDays = 7)
                if (eclipseAlert != null) {
                    rv.setTextViewText(R.id.widget_eclipse_badge, eclipseAlert.badgeText)
                    rv.setViewVisibility(R.id.widget_eclipse_badge, View.VISIBLE)
                } else {
                    rv.setViewVisibility(R.id.widget_eclipse_badge, View.GONE)
                }
            }

            // 5. Populate 7-day forecast strip on Week layouts with vector drawable icons
            if (layoutRes == R.layout.widget_weather_week) {
                val showWeekWeather = config.layoutType == WidgetLayoutType.WEEK_WEATHER
                val dayIds = intArrayOf(
                    R.id.week_d0, R.id.week_d1, R.id.week_d2,
                    R.id.week_d3, R.id.week_d4, R.id.week_d5, R.id.week_d6
                )
                val iconIds = intArrayOf(
                    R.id.week_icon_0, R.id.week_icon_1, R.id.week_icon_2,
                    R.id.week_icon_3, R.id.week_icon_4, R.id.week_icon_5, R.id.week_icon_6
                )
                val tempIds = intArrayOf(
                    R.id.week_temp_0, R.id.week_temp_1, R.id.week_temp_2,
                    R.id.week_temp_3, R.id.week_temp_4, R.id.week_temp_5, R.id.week_temp_6
                )
                for (i in 0 until 7) {
                    val forecast = weather?.daily?.getOrNull(i)
                    if (showWeekWeather && forecast != null) {
                        val dayLabel = if (i == 0) "Nay" else forecast.weekdayShort
                        rv.setTextViewText(dayIds[i], dayLabel)
                        rv.setTextColor(dayIds[i], if (i == 0) accentColor else secondaryColor)
                        rv.setImageViewResource(
                            iconIds[i],
                            WeatherRepository.weatherDrawableRes(forecast.weatherCode, isNight = false)
                        )
                        rv.setViewVisibility(iconIds[i], View.VISIBLE)
                        rv.setTextViewText(
                            tempIds[i],
                            "${forecast.tempMaxC.toInt()}°/${forecast.tempMinC.toInt()}°"
                        )
                        rv.setTextColor(tempIds[i], if (i == 0) primaryColor else secondaryColor)
                        rv.setViewVisibility(tempIds[i], View.VISIBLE)
                    } else {
                        val c = (vnCal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, i) }
                        val wd = WeatherRepository.vietnameseWeekdayShort(c.get(Calendar.DAY_OF_WEEK))
                        rv.setTextViewText(dayIds[i], if (i == 0) "Nay" else wd)
                        rv.setTextColor(dayIds[i], if (i == 0) accentColor else primaryColor)
                        rv.setImageViewResource(
                            iconIds[i],
                            WeatherRepository.weatherDrawableRes(forecast?.weatherCode ?: 1, isNight = false)
                        )
                        rv.setViewVisibility(iconIds[i], if (showWeekWeather) View.VISIBLE else View.GONE)
                        rv.setTextViewText(tempIds[i], c.get(Calendar.DAY_OF_MONTH).toString())
                        rv.setTextColor(tempIds[i], if (i == 0) accentColor else secondaryColor)
                        rv.setViewVisibility(tempIds[i], View.VISIBLE)
                    }
                }
            }

            // 6. Preserve all 3 Independent Click PendingIntents
            rv.setOnClickPendingIntent(R.id.widget_clock_zone, WidgetClickIntents.clockPendingIntent(context))
            rv.setOnClickPendingIntent(R.id.widget_date_zone, WidgetClickIntents.calendarPendingIntent(context))
            rv.setOnClickPendingIntent(R.id.widget_weather_zone, WidgetClickIntents.weatherPendingIntent(context))

            return rv
        }
    }
}
