package com.xter.fcmxter.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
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
import kotlin.math.roundToInt

/**
 * xTer Flow Home Screen Widget Provider supporting 8 layouts (Small 2x1, Compact 4x1, Large 4x2,
 * Large 4x3 w/ Hourly strip, Large 4x4 w/ Hourly + 5-Day strips, Week Compact, Week Weather, Flip Clock)
 * & 8 Widget Themes, 8-frame cross-dissolve FBM clouds, bundled vector drawable icons,
 * photorealistic Moon Phase / Solar Eclipse bitmap, live HH:mm + subtle ss TextClock,
 * full Vietnamese solar/lunar dates, launcher resize adaptation, and 3 click zones.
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
                val options = appWidgetManager.getAppWidgetOptions(appWidgetId)
                val views = buildRemoteViews(context, config, weather, options)
                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        val config = WeatherRepository.loadConfig(context)
        val weather = WeatherRepository.loadCachedWeather(context)
        runCatching {
            val views = buildRemoteViews(context, config, weather, newOptions)
            appWidgetManager.updateAppWidget(appWidgetId, views)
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
                    val options = mgr.getAppWidgetOptions(id)
                    mgr.updateAppWidget(id, buildRemoteViews(appCtx, config, weather, options))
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
            weather: WeatherData?,
            widgetOptions: Bundle? = null
        ): RemoteViews {
            val layoutRes = when {
                config.useFlipClock || config.layoutType == WidgetLayoutType.FLIP_CLOCK -> R.layout.widget_weather_flip
                config.layoutType == WidgetLayoutType.SMALL -> R.layout.widget_weather_small
                config.layoutType == WidgetLayoutType.COMPACT -> R.layout.widget_weather_compact
                config.layoutType == WidgetLayoutType.LARGE_4X3 -> R.layout.widget_weather_4x3
                config.layoutType == WidgetLayoutType.LARGE_4X4 -> R.layout.widget_weather_4x4
                config.layoutType == WidgetLayoutType.WEEK_COMPACT ||
                    config.layoutType == WidgetLayoutType.WEEK_WEATHER -> R.layout.widget_weather_week
                else -> R.layout.widget_weather_large
            }
            val rv = RemoteViews(context.packageName, layoutRes)

            val minWidthDp = widgetOptions?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0) ?: 0
            val minHeightDp = widgetOptions?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0) ?: 0
            val sizeBoost = if (minWidthDp >= 300 && minHeightDp >= 160) 1.06f else 1.0f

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

            // Atmospheric rounded glass sky synced to preset, weather & 8-frame cross-dissolve FBM clouds
            if (config.enableWidgetDynamicEffects) {
                rv.setViewVisibility(R.id.widget_bg_image, View.GONE)
                rv.setViewVisibility(R.id.widget_bg_flipper, View.VISIBLE)
                val frameViewIds = intArrayOf(
                    R.id.widget_bg_frame_0,
                    R.id.widget_bg_frame_1,
                    R.id.widget_bg_frame_2,
                    R.id.widget_bg_frame_3,
                    R.id.widget_bg_frame_4,
                    R.id.widget_bg_frame_5,
                    R.id.widget_bg_frame_6,
                    R.id.widget_bg_frame_7
                )
                for (frameIdx in frameViewIds.indices) {
                    rv.setImageViewBitmap(
                        frameViewIds[frameIdx],
                        WidgetRenderEngine.renderBackgroundBitmap(
                            config = config,
                            weatherCode = weatherCode,
                            skyTime = sunStatus.skyTime,
                            locationKey = locationKey,
                            humidityPercent = humidity,
                            moonPhase = moonInfo,
                            solarEclipseProgress = solarEclipseProgress,
                            isFlipFrame = true,
                            frameIndex = frameIdx,
                            minWidthDp = minWidthDp,
                            minHeightDp = minHeightDp
                        )
                    )
                }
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
                        frameIndex = 0,
                        minWidthDp = minWidthDp,
                        minHeightDp = minHeightDp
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
                    R.layout.widget_weather_week -> config.clockFontSizeSp.coerceIn(28, 42).toFloat()
                    else -> (config.clockFontSizeSp.coerceIn(34, 52) * sizeBoost)
                }
                rv.setTextViewTextSize(R.id.widget_clock, TypedValue.COMPLEX_UNIT_SP, safeClockSp)
                rv.setTextViewTextSize(
                    R.id.widget_clock_seconds,
                    TypedValue.COMPLEX_UNIT_SP,
                    (safeClockSp * 0.36f).coerceIn(10f, 18f)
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

            // 3. Weather Area — Hero Temperature + Vector Drawables + Photorealistic Moon / Eclipse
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

            val alreadyCompositedInSky = WidgetRenderEngine.shouldCompositeCelestialInBackground(config)
            val showMoonOrEclipse = config.showWidgetCelestial && config.showWeatherIcon && !alreadyCompositedInSky &&
                (isNight || config.preset == WidgetStylePreset.COSMIC_DARK || solarEclipseProgress > 0.05f)
            if (showMoonOrEclipse) {
                val bmp = if (solarEclipseProgress > 0.05f && !isNight) {
                    RealisticCelestialRenderer.renderSunBitmap(sizePx = 96, eclipseFraction = solarEclipseProgress)
                } else {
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
                R.layout.widget_weather_small -> (config.weatherFontSizeSp + 4).coerceIn(22, 28).toFloat()
                R.layout.widget_weather_compact -> (config.weatherFontSizeSp + 6).coerceIn(24, 32).toFloat()
                R.layout.widget_weather_4x4 -> (config.weatherFontSizeSp + 16).coerceIn(32, 46).toFloat() * sizeBoost
                R.layout.widget_weather_4x3,
                R.layout.widget_weather_large -> (config.weatherFontSizeSp + 14).coerceIn(30, 42).toFloat() * sizeBoost
                else -> (config.weatherFontSizeSp + 10).coerceIn(26, 36).toFloat()
            }
            rv.setTextViewTextSize(R.id.widget_weather_temp, TypedValue.COMPLEX_UNIT_SP, safeTempSp)
            rv.setViewVisibility(R.id.widget_weather_temp, if (config.showTemperature) View.VISIBLE else View.GONE)

            val showExtendedWeather = layoutRes == R.layout.widget_weather_large ||
                layoutRes == R.layout.widget_weather_4x3 ||
                layoutRes == R.layout.widget_weather_4x4 ||
                layoutRes == R.layout.widget_weather_week

            rv.setTextViewText(R.id.widget_condition, condStr)
            rv.setTextColor(R.id.widget_condition, secondaryColor)
            rv.setViewVisibility(R.id.widget_condition, if (showExtendedWeather) View.VISIBLE else View.GONE)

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

            // 4. Optional Eclipse Alert Badge
            if (showExtendedWeather || layoutRes == R.layout.widget_weather_flip) {
                val eclipseAlert = CelestialTracker.getUpcomingEclipseAlert(windowDays = 7)
                if (eclipseAlert != null) {
                    rv.setTextViewText(R.id.widget_eclipse_badge, eclipseAlert.badgeText)
                    rv.setViewVisibility(R.id.widget_eclipse_badge, View.VISIBLE)
                } else {
                    rv.setViewVisibility(R.id.widget_eclipse_badge, View.GONE)
                }
            }

            // 5. Metrics + 5-Hour Strip for 4x3 and 4x4 Layouts
            if (layoutRes == R.layout.widget_weather_4x3 || layoutRes == R.layout.widget_weather_4x4) {
                val metricsStr = if (weather != null) {
                    val base = "Cảm giác ${weather.apparentTempC.toInt()}° • Độ ẩm ${weather.humidityPercent}% • Gió ${weather.windSpeedKmh.roundToInt()} km/h"
                    if (layoutRes == R.layout.widget_weather_4x4) {
                        "$base • UV ${weather.uvIndexNow.roundToInt()}"
                    } else base
                } else {
                    "Chạm vùng thời tiết để đồng bộ Open-Meteo"
                }
                rv.setTextViewText(R.id.widget_metrics_row, metricsStr)
                rv.setTextColor(R.id.widget_metrics_row, secondaryColor)

                val hTimeIds = intArrayOf(R.id.hourly_t0, R.id.hourly_t1, R.id.hourly_t2, R.id.hourly_t3, R.id.hourly_t4)
                val hIconIds = intArrayOf(R.id.hourly_icon_0, R.id.hourly_icon_1, R.id.hourly_icon_2, R.id.hourly_icon_3, R.id.hourly_icon_4)
                val hTempIds = intArrayOf(R.id.hourly_temp_0, R.id.hourly_temp_1, R.id.hourly_temp_2, R.id.hourly_temp_3, R.id.hourly_temp_4)
                for (i in 0 until 5) {
                    val hSlot = weather?.hourly?.getOrNull(i)
                    val label = hSlot?.timeLabel ?: "${((vnCal.get(Calendar.HOUR_OF_DAY) + i) % 24).toString().padStart(2, '0')}h"
                    val tempLabel = hSlot?.let { "${it.tempC.roundToInt()}°" } ?: tempStr
                    val slotCode = hSlot?.weatherCode ?: weatherCode
                    rv.setTextViewText(hTimeIds[i], label)
                    rv.setTextColor(hTimeIds[i], if (i == 0) accentColor else secondaryColor)
                    rv.setImageViewResource(hIconIds[i], WeatherRepository.weatherDrawableRes(slotCode, isNight = isNight))
                    rv.setTextViewText(hTempIds[i], tempLabel)
                    rv.setTextColor(hTempIds[i], primaryColor)
                }
            }

            // 6. 5-Day Forecast Strip for 4x4 Layout
            if (layoutRes == R.layout.widget_weather_4x4) {
                val dDayIds = intArrayOf(R.id.daily_d0, R.id.daily_d1, R.id.daily_d2, R.id.daily_d3, R.id.daily_d4)
                val dIconIds = intArrayOf(R.id.daily_icon_0, R.id.daily_icon_1, R.id.daily_icon_2, R.id.daily_icon_3, R.id.daily_icon_4)
                val dTempIds = intArrayOf(R.id.daily_temp_0, R.id.daily_temp_1, R.id.daily_temp_2, R.id.daily_temp_3, R.id.daily_temp_4)
                for (i in 0 until 5) {
                    val dSlot = weather?.daily?.getOrNull(i)
                    val c = (vnCal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, i) }
                    val dayText = if (i == 0) "Nay" else (dSlot?.weekdayShort ?: WeatherRepository.vietnameseWeekdayShort(c.get(Calendar.DAY_OF_WEEK)))
                    rv.setTextViewText(dDayIds[i], dayText)
                    rv.setTextColor(dDayIds[i], if (i == 0) accentColor else secondaryColor)
                    rv.setImageViewResource(dIconIds[i], WeatherRepository.weatherDrawableRes(dSlot?.weatherCode ?: weatherCode, isNight = false))
                    rv.setTextViewText(
                        dTempIds[i],
                        dSlot?.let { "${it.tempMaxC.toInt()}°/${it.tempMinC.toInt()}°" } ?: "--°/--°"
                    )
                    rv.setTextColor(dTempIds[i], if (i == 0) primaryColor else secondaryColor)
                }
            }

            // 7. 7-Day Forecast Strip on Week Layouts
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

            // 8. Preserve all 3 Independent Click PendingIntents
            rv.setOnClickPendingIntent(R.id.widget_clock_zone, WidgetClickIntents.clockPendingIntent(context))
            rv.setOnClickPendingIntent(R.id.widget_date_zone, WidgetClickIntents.calendarPendingIntent(context))
            rv.setOnClickPendingIntent(R.id.widget_weather_zone, WidgetClickIntents.weatherPendingIntent(context))

            return rv
        }
    }
}
