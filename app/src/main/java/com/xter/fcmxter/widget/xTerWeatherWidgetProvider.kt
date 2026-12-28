package com.xter.fcmxter.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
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
            val humidity = weather?.humidityPercent ?: 65
            val locationKey = weather?.cityName?.takeIf { it.isNotBlank() }
                ?: WeatherRepository.loadSavedLocation(context).third
            val moonInfo = CelestialTracker.computeMoonPhase()
            val solarEclipseProgress = CelestialTracker.getActiveSolarEclipseProgress()

            // Atmospheric translucent rounded glass background synced to chosen preset & live weather
            if (config.enableWidgetDynamicEffects) {
                rv.setViewVisibility(R.id.widget_bg_image, View.GONE)
                rv.setViewVisibility(R.id.widget_bg_flipper, View.VISIBLE)
                rv.setImageViewBitmap(
                    R.id.widget_bg_frame_a,
                    WidgetRenderEngine.renderBackgroundBitmap(
                        config = config,
                        weatherCode = weatherCode,
                        skyTime = sunStatus.skyTime,
                        locationKey = locationKey,
                        humidityPercent = humidity,
                        moonPhase = moonInfo,
                        solarEclipseProgress = solarEclipseProgress,
                        isFlipFrame = true,
                        frameIndex = 0
                    )
                )
                rv.setImageViewBitmap(
                    R.id.widget_bg_frame_b,
                    WidgetRenderEngine.renderBackgroundBitmap(
                        config = config,
                        weatherCode = weatherCode,
                        skyTime = sunStatus.skyTime,
                        locationKey = locationKey,
                        humidityPercent = humidity,
                        moonPhase = moonInfo,
                        solarEclipseProgress = solarEclipseProgress,
                        isFlipFrame = true,
                        frameIndex = 1
                    )
                )
            } else {
                rv.setViewVisibility(R.id.widget_bg_flipper, View.GONE)
                rv.setViewVisibility(R.id.widget_bg_image, View.VISIBLE)
                rv.setImageViewBitmap(
                    R.id.widget_bg_image,
                    WidgetRenderEngine.renderBackgroundBitmap(
                        config = config,
                        weatherCode = weatherCode,
                        skyTime = sunStatus.skyTime,
                        locationKey = locationKey,
                        humidityPercent = humidity,
                        moonPhase = moonInfo,
                        solarEclipseProgress = solarEclipseProgress,
                        isFlipFrame = false,
                        frameIndex = 0
                    )
                )
            }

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
            val cityStr = locationKey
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

            // Hide separate mini moon slot if already composited into atmospheric sky background
            val alreadyCompositedInSky = WidgetRenderEngine.shouldCompositeCelestialInBackground(config) &&
                config.backgroundOpacity > 20
            val showMoonOrEclipse = config.showWeatherIcon && !alreadyCompositedInSky &&
                (isNight || config.preset == WidgetStylePreset.COSMIC_DARK || solarEclipseProgress > 0.05f)
            if (showMoonOrEclipse) {
                val bmp = if (solarEclipseProgress > 0.05f && !isNight) {
                    RealisticCelestialRenderer.renderSunBitmap(sizePx = 76, eclipseFraction = solarEclipseProgress)
                } else {
                    CelestialTracker.renderMoonPhaseBitmap(moonInfo, sizePx = 76)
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
