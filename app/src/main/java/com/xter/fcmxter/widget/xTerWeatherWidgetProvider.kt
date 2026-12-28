package com.xter.fcmxter.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Build
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.RemoteViews
import com.xter.fcmxter.R
import com.xter.fcmxter.calendar.LunarConverter
import com.xter.fcmxter.calendar.XiaomiLunarReader
import com.xter.fcmxter.weather.WeatherData
import com.xter.fcmxter.weather.WeatherRepository
import com.xter.fcmxter.weather.WeatherWidgetConfig
import com.xter.fcmxter.weather.WidgetAlignment
import com.xter.fcmxter.weather.WidgetLayoutType
import java.util.Calendar
import java.util.TimeZone

/**
 * xTer Flow Home Screen Widget Provider supporting 6+ visual layouts (Nhỏ, Gọn, Lớn 4×2/4×3/4×4,
 * Tuần gọn, Tuần + thời tiết, Flip Clock), Vietnam UTC+7 lunar date & Can Chi, Open-Meteo data,
 * dynamic style rendering, and 3 independent click zones (Clock / Date-Lunar / Weather).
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

        private fun renderBackgroundBitmap(config: WeatherWidgetConfig): Bitmap {
            val w = 720
            val h = 320
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val base = parseHexColor(config.backgroundColorHex, Color.parseColor("#141828"))
            val alpha = ((config.backgroundOpacity.coerceIn(0, 100) / 100f) * 255).toInt()
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(alpha, Color.red(base), Color.green(base), Color.blue(base))
                style = Paint.Style.FILL
            }
            val radius = (config.cornerRadiusDp.coerceIn(0, 36) * 2.2f)
            val rect = RectF(2f, 2f, w - 2f, h - 2f)
            canvas.drawRoundRect(rect, radius, radius, paint)

            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                val isLight = (0.299 * Color.red(base) + 0.587 * Color.green(base) + 0.114 * Color.blue(base)) > 170
                color = if (isLight) Color.argb(40, 15, 23, 42) else Color.argb(58, 255, 255, 255)
                style = Paint.Style.STROKE
                strokeWidth = 2.5f
            }
            canvas.drawRoundRect(rect, radius, radius, strokePaint)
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
            val secondaryColor = parseHexColor(config.secondaryTextColorHex, Color.parseColor("#CBD5E1"))
            val accentColor = parseHexColor(config.accentTextColorHex, Color.parseColor("#38BDF8"))

            // Background rounded glass bitmap matching opacity & corner radius
            rv.setImageViewBitmap(R.id.widget_bg_image, renderBackgroundBitmap(config))

            val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"))
            val dd = cal.get(Calendar.DAY_OF_MONTH)
            val mm = cal.get(Calendar.MONTH) + 1
            val yy = cal.get(Calendar.YEAR)
            val wdShort = WeatherRepository.vietnameseWeekdayShort(cal.get(Calendar.DAY_OF_WEEK))
            val lunarResult = XiaomiLunarReader.getLunarForDate(context, dd, mm, yy)
            val lunar = lunarResult.date
            val canChi = LunarConverter.getDayCanChi(lunar.jd)
            val yearCanChi = LunarConverter.getYearCanChi(lunar.year)

            val hourVal = if (config.is24Hour) {
                cal.get(Calendar.HOUR_OF_DAY)
            } else {
                val h = cal.get(Calendar.HOUR)
                if (h == 0) 12 else h
            }
            val minVal = cal.get(Calendar.MINUTE)
            val hourStr = hourVal.toString().padStart(2, '0')
            val minStr = minVal.toString().padStart(2, '0')

            // Alignment helper for root container where supported
            val alignGravity = when (config.alignment) {
                WidgetAlignment.LEFT -> Gravity.START
                WidgetAlignment.CENTER -> Gravity.CENTER_HORIZONTAL
                WidgetAlignment.RIGHT -> Gravity.END
            }
            rv.setInt(R.id.widget_text_column, "setGravity", alignGravity)

            // 1. Clock Area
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
                val safeClockSp = when (layoutRes) {
                    R.layout.widget_weather_small -> config.clockFontSizeSp.coerceIn(22, 34).toFloat()
                    R.layout.widget_weather_compact -> config.clockFontSizeSp.coerceIn(24, 38).toFloat()
                    else -> config.clockFontSizeSp.coerceIn(28, 54).toFloat()
                }
                rv.setTextViewTextSize(R.id.widget_clock, TypedValue.COMPLEX_UNIT_SP, safeClockSp)
                rv.setViewVisibility(R.id.widget_clock_zone, if (config.showClock) View.VISIBLE else View.GONE)
            }

            // 2. Solar Date & Lunar Date Area
            val solarLine = "$wdShort, ${dd.toString().padStart(2, '0')}/${mm.toString().padStart(2, '0')}/$yy"
            val lunarLine = buildString {
                append("${lunar.day}/${lunar.month}${if (lunar.isLeap) "N" else ""} ÂL")
                if (config.showCanChi && layoutRes != R.layout.widget_weather_small) {
                    append(" • $canChi • Năm $yearCanChi")
                }
            }
            rv.setTextViewText(R.id.widget_solar_date, solarLine)
            rv.setTextColor(R.id.widget_solar_date, secondaryColor)
            rv.setTextViewTextSize(R.id.widget_solar_date, TypedValue.COMPLEX_UNIT_SP, config.lunarFontSizeSp.coerceIn(10, 18).toFloat())
            rv.setViewVisibility(R.id.widget_solar_date, if (config.showSolarDate) View.VISIBLE else View.GONE)

            rv.setTextViewText(R.id.widget_lunar_date, lunarLine)
            rv.setTextColor(R.id.widget_lunar_date, accentColor)
            rv.setTextViewTextSize(R.id.widget_lunar_date, TypedValue.COMPLEX_UNIT_SP, config.lunarFontSizeSp.coerceIn(10, 18).toFloat())
            rv.setViewVisibility(R.id.widget_lunar_date, if (config.showLunarDate) View.VISIBLE else View.GONE)

            // 3. Weather Area
            val tempStr = weather?.let { "${it.currentTempC.toInt()}°" } ?: "--°"
            val iconStr = weather?.let { WeatherRepository.weatherEmoji(it.weatherCode) } ?: "🌤️"
            val cityStr = weather?.cityName ?: WeatherRepository.loadSavedLocation(context).third
            val condStr = weather?.let { WeatherRepository.weatherConditionLabel(it.weatherCode) } ?: "Chạm để cập nhật"

            rv.setTextViewText(R.id.widget_weather_icon, iconStr)
            rv.setViewVisibility(R.id.widget_weather_icon, if (config.showWeatherIcon) View.VISIBLE else View.GONE)

            rv.setTextViewText(R.id.widget_weather_temp, tempStr)
            rv.setTextColor(R.id.widget_weather_temp, primaryColor)
            rv.setTextViewTextSize(R.id.widget_weather_temp, TypedValue.COMPLEX_UNIT_SP, config.weatherFontSizeSp.coerceIn(14, 30).toFloat())
            rv.setViewVisibility(R.id.widget_weather_temp, if (config.showTemperature) View.VISIBLE else View.GONE)

            rv.setTextViewText(R.id.widget_weather_location, if (config.showLocation) "$cityStr • $condStr" else condStr)
            rv.setTextColor(R.id.widget_weather_location, secondaryColor)
            rv.setViewVisibility(
                R.id.widget_weather_location,
                if (config.showLocation && layoutRes != R.layout.widget_weather_small) View.VISIBLE else View.GONE
            )

            // Populate 7-day strip on Week layouts
            if (layoutRes == R.layout.widget_weather_week) {
                val showWeekWeather = config.layoutType == WidgetLayoutType.WEEK_WEATHER
                val dayIds = intArrayOf(
                    R.id.week_d0, R.id.week_d1, R.id.week_d2,
                    R.id.week_d3, R.id.week_d4, R.id.week_d5, R.id.week_d6
                )
                val todayStart = Calendar.getInstance(TimeZone.getTimeZone("Asia/Ho_Chi_Minh")).apply {
                    val dow = get(Calendar.DAY_OF_WEEK)
                    val delta = if (dow == Calendar.SUNDAY) -6 else (Calendar.MONDAY - dow)
                    add(Calendar.DAY_OF_MONTH, delta)
                }
                for (i in 0 until 7) {
                    val c = todayStart.clone() as Calendar
                    c.add(Calendar.DAY_OF_MONTH, i)
                    val wd = WeatherRepository.vietnameseWeekdayShort(c.get(Calendar.DAY_OF_WEEK))
                    val dNum = c.get(Calendar.DAY_OF_MONTH)
                    val forecast = weather?.daily?.getOrNull(i)
                    val text = if (showWeekWeather && forecast != null) {
                        "$wd\n$dNum\n${WeatherRepository.weatherEmoji(forecast.weatherCode)} ${forecast.tempMaxC.toInt()}°"
                    } else {
                        "$wd\n$dNum"
                    }
                    rv.setTextViewText(dayIds[i], text)
                    val isToday = c.get(Calendar.YEAR) == yy &&
                        c.get(Calendar.MONTH) + 1 == mm &&
                        c.get(Calendar.DAY_OF_MONTH) == dd
                    rv.setTextColor(dayIds[i], if (isToday) accentColor else primaryColor)
                }
            }

            // 3 Independent Click PendingIntents on EVERY layout
            rv.setOnClickPendingIntent(R.id.widget_clock_zone, WidgetClickIntents.clockPendingIntent(context))
            rv.setOnClickPendingIntent(R.id.widget_date_zone, WidgetClickIntents.calendarPendingIntent(context))
            rv.setOnClickPendingIntent(R.id.widget_weather_zone, WidgetClickIntents.weatherPendingIntent(context))

            return rv
        }
    }
}
