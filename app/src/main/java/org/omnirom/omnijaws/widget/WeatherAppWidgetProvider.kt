/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */
package org.omnirom.omnijaws.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PaintFlagsDrawFilter
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.os.Looper
import android.util.ArrayMap
import android.util.Log
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews

import androidx.preference.PreferenceManager

import com.android.internal.util.android.OmniJawsClient

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

import org.omnirom.omnijaws.Config
import org.omnirom.omnijaws.R
import org.omnirom.omnijaws.icon.IconPack
import org.omnirom.omnijaws.icon.IconProvider
import org.omnirom.omnijaws.ui.WeatherDashboardActivity
import org.omnirom.omnijaws.ui.WeatherSettingsActivity

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class WeatherAppWidgetProvider : AppWidgetProvider() {

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        if (LOGGING) {
            Log.i(TAG, "onEnabled")
        }
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        if (LOGGING) {
            Log.i(TAG, "onDisabled")
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        for (id in appWidgetIds) {
            if (LOGGING) {
                Log.i(TAG, "onDeleted: $id")
            }
            WidgetConfig.clearPrefs(context, id)
        }
    }

    override fun onRestored(context: Context, oldWidgetIds: IntArray, newWidgetIds: IntArray) {
        var i = 0
        for (oldWidgetId in oldWidgetIds) {
            if (LOGGING) {
                Log.i(TAG, "onRestored $oldWidgetId ${newWidgetIds[i]}")
            }
            WidgetConfig.remapPrefs(context, oldWidgetId, newWidgetIds[i])
            i++
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (LOGGING) {
            Log.i(TAG, "onReceive: $action")
        }
        if (Intent.ACTION_LOCALE_CHANGED == action) {
            val pendingResult = goAsync()
            val appContext = context.applicationContext
            widgetScope.launch {
                try {
                    updateAllWidgetsSync(appContext)
                } finally {
                    pendingResult.finish()
                }
            }
            return
        }
        super.onReceive(context, intent)
    }

    override fun onUpdate(
        context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray
    ) {
        if (LOGGING) {
            Log.i(TAG, "onUpdate")
        }
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        val ids = appWidgetIds.copyOf()
        widgetScope.launch {
            try {
                updateWidgetsSync(appContext, appWidgetManager, ids)
            } finally {
                pendingResult.finish()
            }
        }
    }

    @Suppress("DEPRECATION")
    override fun onAppWidgetOptionsChanged(
        context: Context, appWidgetManager: AppWidgetManager,
        appWidgetId: Int, newOptions: Bundle
    ) {
        if (LOGGING) {
            Log.i(TAG, "onAppWidgetOptionsChanged")
            val sizes = newOptions.getParcelableArrayList<SizeF>(
                AppWidgetManager.OPTION_APPWIDGET_SIZES
            )
            Log.d(TAG, "size = $sizes")
        }

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        widgetScope.launch {
            try {
                updateWidgetsSync(appContext, appWidgetManager, intArrayOf(appWidgetId))
            } finally {
                pendingResult.finish()
            }
        }
    }

    data class IconBitmapKey(
        val conditionCode: Int,
        val iconNightMode: Int,
        val useResourceIcon: Boolean,
    )

    companion object {
        private const val TAG = "WeatherAppWidgetProvider"
        private const val LOGGING = false
        private const val EXTRA_ERROR_DISABLED = 2
        private const val FORECAST_DAYS = 5
        private const val FALLBACK_ICON_DP = 48f

        internal val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        private val FORECAST_IMAGE_IDS = intArrayOf(
            R.id.forecast_image_0, R.id.forecast_image_1, R.id.forecast_image_2,
            R.id.forecast_image_3, R.id.forecast_image_4
        )
        private val FORECAST_TEXT_IDS = intArrayOf(
            R.id.forecast_text_0, R.id.forecast_text_1, R.id.forecast_text_2,
            R.id.forecast_text_3, R.id.forecast_text_4
        )
        private val FORECAST_DATA_IDS = intArrayOf(
            R.id.forecast_data_0, R.id.forecast_data_1, R.id.forecast_data_2,
            R.id.forecast_data_3, R.id.forecast_data_4
        )

        private inline fun runOffMainThread(crossinline block: () -> Unit) {
            if (Looper.myLooper() == Looper.getMainLooper()) {
                widgetScope.launch { block() }
            } else {
                block()
            }
        }

        @JvmStatic
        fun updateAfterConfigure(context: Context, appWidgetId: Int) {
            if (LOGGING) {
                Log.i(TAG, "updateAfterConfigure")
            }
            val appContext = context.applicationContext
            runOffMainThread {
                val appWidgetManager = AppWidgetManager.getInstance(appContext) ?: return@runOffMainThread
                // The configure activity is shared with the pebble widget.
                val provider = appWidgetManager.getAppWidgetInfo(appWidgetId)?.provider
                if (provider?.className == WeatherPebbleAppWidgetProvider::class.java.name) {
                    WeatherPebbleAppWidgetProvider.updateWidgetsSync(
                        appContext, appWidgetManager, intArrayOf(appWidgetId)
                    )
                    return@runOffMainThread
                }
                updateWidgetsSync(appContext, appWidgetManager, intArrayOf(appWidgetId))
            }
        }

        @JvmStatic
        fun updateAllWeather(context: Context) {
            if (LOGGING) {
                Log.i(TAG, "updateAllWeather at = " + Date())
            }
            val appContext = context.applicationContext
            runOffMainThread {
                val appWidgetManager = AppWidgetManager.getInstance(appContext) ?: return@runOffMainThread
                val componentName = ComponentName(appContext, WeatherAppWidgetProvider::class.java)
                val appWidgetIds = appWidgetManager.getAppWidgetIds(componentName)
                updateWidgetsSync(appContext, appWidgetManager, appWidgetIds)
            }
        }

        private fun getSettingsIntent(context: Context): PendingIntent {
            val configureIntent = Intent(context, WeatherSettingsActivity::class.java)
            return PendingIntent.getActivity(
                context, 0, configureIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun getWeatherActivityIntent(context: Context): PendingIntent {
            val configureIntent = Intent(context, WeatherDashboardActivity::class.java)
            return PendingIntent.getActivity(
                context, 0, configureIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        @JvmStatic
        fun updateWeather(
            context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int
        ) {
            val appContext = context.applicationContext
            runOffMainThread {
                updateWidgetsSync(appContext, appWidgetManager, intArrayOf(appWidgetId))
            }
        }

        internal fun updateWidgetsSync(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray,
            queryFirst: Boolean = true,
            bitmapCache: MutableMap<IconBitmapKey, Bitmap> = mutableMapOf(),
        ) {
            if (appWidgetIds.isEmpty()) return
            if (queryFirst) {
                OmniJawsClient.get().queryWeather(context)
            }
            for (appWidgetId in appWidgetIds) {
                if (LOGGING) {
                    Log.i(TAG, "updateWeather $appWidgetId")
                }
                appWidgetManager.updateAppWidget(
                    appWidgetId,
                    createRemoteViews(context, appWidgetManager, appWidgetId, bitmapCache)
                )
            }
        }

        private fun setupRemoteView(
            context: Context, appWidgetManager: AppWidgetManager,
            appWidgetId: Int, widget: RemoteViews,
            bgTrans: Int, iconPack: IconPack?, useResourceIcon: Boolean, iconNightMode: Int,
            bitmapCache: MutableMap<IconBitmapKey, Bitmap>
        ) {
            if (!Config.isEnabled(context)) {
                showError(context, appWidgetManager, appWidgetId, EXTRA_ERROR_DISABLED, widget)
                return
            }

            val weatherData = OmniJawsClient.get().weatherInfo
            val forecasts = weatherData?.forecasts

            initWidget(widget)
            widget.setOnClickPendingIntent(R.id.weather_data, getWeatherActivityIntent(context))

            if (weatherData == null || forecasts == null || forecasts.isEmpty()) {
                Log.e(
                    TAG, "updateWeather weatherData == null or forecasts missing " +
                            "(forecasts = ${forecasts?.size ?: "null"})"
                )
                widget.setViewVisibility(R.id.forecast_line, View.GONE)
                widget.setViewVisibility(R.id.current_weather_line, View.GONE)
                widget.setViewVisibility(R.id.current_condition_line, View.GONE)
                widget.setViewVisibility(R.id.info_container, View.VISIBLE)
                widget.setTextViewText(
                    R.id.info_text,
                    context.resources.getString(R.string.omnijaws_service_error_long)
                )
                return
            }

            val sdf = SimpleDateFormat("EE", Locale.getDefault())
            val cal = Calendar.getInstance()

            val days = minOf(FORECAST_DAYS, forecasts.size)
            for (i in 0 until days) {
                val day = forecasts[i]
                val dayShort = sdf.format(Date(cal.timeInMillis))
                val forecastData = getWeatherDataString(day.low, day.high, weatherData.tempUnits)

                setImageView(
                    context, widget, iconPack, FORECAST_IMAGE_IDS[i],
                    day.conditionCode, useResourceIcon, iconNightMode, bitmapCache
                )
                widget.setTextViewText(FORECAST_TEXT_IDS[i], dayShort)
                widget.setTextViewText(FORECAST_DATA_IDS[i], forecastData)
                widget.setViewVisibility(FORECAST_IMAGE_IDS[i], View.VISIBLE)
                widget.setViewVisibility(FORECAST_TEXT_IDS[i], View.VISIBLE)
                widget.setViewVisibility(FORECAST_DATA_IDS[i], View.VISIBLE)

                cal.add(Calendar.DATE, 1)
            }
            for (i in days until FORECAST_DAYS) {
                widget.setViewVisibility(FORECAST_IMAGE_IDS[i], View.INVISIBLE)
                widget.setViewVisibility(FORECAST_TEXT_IDS[i], View.INVISIBLE)
                widget.setViewVisibility(FORECAST_DATA_IDS[i], View.INVISIBLE)
            }

            val currentData = getWeatherDataString(weatherData.temp, null, weatherData.tempUnits)
            setImageView(
                context, widget, iconPack, R.id.current_image,
                weatherData.conditionCode, useResourceIcon, iconNightMode, bitmapCache
            )
            widget.setTextViewText(R.id.current_data, currentData)
            widget.setTextViewText(R.id.current_weather_city, weatherData.city ?: "")
            widget.setImageViewResource(
                R.id.current_humidity_image, R.drawable.ic_humidity_symbol_small
            )
            widget.setTextViewText(R.id.current_humidity, weatherData.humidity ?: "")
            widget.setImageViewResource(R.id.current_wind_image, R.drawable.ic_wind_symbol_small)
            widget.setTextViewText(
                R.id.current_wind,
                listOfNotNull(weatherData.windSpeed, weatherData.windUnits).joinToString(" ").trim()
            )
            widget.setImageViewResource(
                R.id.current_wind_direction_image, R.drawable.ic_wind_direction_symbol_small
            )
            widget.setTextViewText(R.id.current_wind_direction, weatherData.pinWheel ?: "")

            tintSymbol(widget, R.id.current_wind_image)
            tintSymbol(widget, R.id.current_wind_direction_image)
            tintSymbol(widget, R.id.current_humidity_image)

            val alpha = when (bgTrans) {
                WidgetConfig.BG_TRANS_FULL -> 0f
                WidgetConfig.BG_TRANS_SOLID -> 1f
                else -> 0.8f // BG_TRANS_SEMI
            }
            widget.setFloat(R.id.background, "setAlpha", alpha)

            val options = appWidgetManager.getAppWidgetOptions(appWidgetId)
            val minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
            val showConditionLine = minWidth > 300
            widget.setViewVisibility(
                R.id.current_condition_line, if (showConditionLine) View.VISIBLE else View.GONE
            )
        }

        @JvmStatic
        @JvmOverloads
        fun createRemoteViews(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
            bitmapCache: MutableMap<IconBitmapKey, Bitmap> = mutableMapOf(),
        ): RemoteViews {
            if (LOGGING) {
                Log.i(TAG, "createRemoteViews")
            }
            val prefs = PreferenceManager.getDefaultSharedPreferences(context)
            val theme = prefs.getInt(
                WidgetConfig.KEY_COLOR_THEME + "_" + appWidgetId, WidgetConfig.COLOR_THEME_DEFAULT
            )
            val bgTrans = prefs.getInt(
                WidgetConfig.KEY_BG_TRANS + "_" + appWidgetId, WidgetConfig.BG_TRANS_DEFAULT
            )
            val widgetIconTheme = prefs.getInt(
                WidgetConfig.KEY_ICON_THEME + "_" + appWidgetId,
                IconProvider.WIDGET_ICON_THEME_DEFAULT
            )

            var smallWidgetResId = R.layout.weather_appwidget_small_system
            var largeWidgetResId = R.layout.weather_appwidget_large_system
            var wideWidgetResId = R.layout.weather_appwidget_wide_system

            val iconPack = IconPack.fromConfig(context)

            val appIconTheme = Config.getIconTheme(context)
            val iconNightMode = IconProvider.getWidgetIconNightMode(
                widgetIconTheme, appIconTheme, theme
            )

            val useResourceIcon = iconPack != null
                    && iconPack.supportsTheming
                    && iconPack.canUseLocalResources(context)

            when (theme) {
                WidgetConfig.COLOR_THEME_SYSTEM -> {
                    smallWidgetResId = R.layout.weather_appwidget_small_system
                    largeWidgetResId = R.layout.weather_appwidget_large_system
                    wideWidgetResId = R.layout.weather_appwidget_wide_system
                }

                WidgetConfig.COLOR_THEME_DARK -> {
                    smallWidgetResId = R.layout.weather_appwidget_small_dark
                    largeWidgetResId = R.layout.weather_appwidget_large_dark
                    wideWidgetResId = R.layout.weather_appwidget_wide_dark
                }

                WidgetConfig.COLOR_THEME_LIGHT -> {
                    smallWidgetResId = R.layout.weather_appwidget_small_light
                    largeWidgetResId = R.layout.weather_appwidget_large_light
                    wideWidgetResId = R.layout.weather_appwidget_wide_light
                }
            }

            val smallView = RemoteViews(context.packageName, smallWidgetResId)
            setupRemoteView(
                context, appWidgetManager, appWidgetId, smallView,
                bgTrans, iconPack, useResourceIcon, iconNightMode, bitmapCache
            )
            val largeView = RemoteViews(context.packageName, largeWidgetResId)
            setupRemoteView(
                context, appWidgetManager, appWidgetId, largeView,
                bgTrans, iconPack, useResourceIcon, iconNightMode, bitmapCache
            )
            val wideView = RemoteViews(context.packageName, wideWidgetResId)
            setupRemoteView(
                context, appWidgetManager, appWidgetId, wideView,
                bgTrans, iconPack, useResourceIcon, iconNightMode, bitmapCache
            )

            val viewMapping = ArrayMap<SizeF, RemoteViews>()
            viewMapping[SizeF(50f, 50f)] = smallView
            viewMapping[SizeF(260f, 150f)] = largeView
            viewMapping[SizeF(200f, 50f)] = wideView
            return RemoteViews(viewMapping)
        }

        private fun showError(
            context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int,
            errorReason: Int, widget: RemoteViews
        ) {
            if (LOGGING) {
                Log.i(TAG, "showError $appWidgetId errorReason = $errorReason")
            }

            initWidget(widget)
            widget.setOnClickPendingIntent(R.id.weather_data, getSettingsIntent(context))

            if (errorReason == EXTRA_ERROR_DISABLED) {
                widget.setViewVisibility(R.id.forecast_line, View.GONE)
                widget.setViewVisibility(R.id.current_weather_line, View.GONE)
                widget.setViewVisibility(R.id.current_condition_line, View.GONE)
                widget.setViewVisibility(R.id.info_container, View.VISIBLE)
                widget.setTextViewText(
                    R.id.info_text,
                    context.resources.getString(R.string.omnijaws_service_disabled)
                )
            } else {
                // should never happen
                widget.setViewVisibility(R.id.forecast_line, View.GONE)
                widget.setViewVisibility(R.id.current_weather_line, View.GONE)
                widget.setViewVisibility(R.id.current_condition_line, View.GONE)
                widget.setViewVisibility(R.id.info_container, View.VISIBLE)
                widget.setTextViewText(
                    R.id.info_text,
                    context.resources.getString(R.string.omnijaws_service_unknown)
                )
            }
        }

        private fun initWidget(widget: RemoteViews) {
            widget.setViewVisibility(R.id.forecast_line, View.VISIBLE)
            widget.setViewVisibility(R.id.current_weather_line, View.VISIBLE)
            widget.setViewVisibility(R.id.current_condition_line, View.VISIBLE)
            widget.setViewVisibility(R.id.info_container, View.GONE)
        }

        private fun tintSymbol(widget: RemoteViews, viewId: Int) {
            widget.setColorAttr(viewId, "setColorFilter", android.R.attr.textColorPrimary)
        }

        private fun drawableToBitmap(context: Context, image: Drawable?): Bitmap? {
            if (image == null) return null
            if (image is BitmapDrawable) {
                val existing = image.bitmap
                if (existing != null && !existing.isRecycled && existing.width > 0 && existing.height > 0) {
                    return existing
                }
            }
            val fallbackPx = (FALLBACK_ICON_DP * context.resources.displayMetrics.density)
                .toInt().coerceAtLeast(1)
            val imageWidth = if (image.intrinsicWidth > 0) image.intrinsicWidth else fallbackPx
            val imageHeight = if (image.intrinsicHeight > 0) image.intrinsicHeight else fallbackPx

            val bmp = Bitmap.createBitmap(imageWidth, imageHeight, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            canvas.drawFilter = PaintFlagsDrawFilter(
                Paint.ANTI_ALIAS_FLAG, Paint.FILTER_BITMAP_FLAG
            )
            image.setBounds(0, 0, imageWidth, imageHeight)
            image.draw(canvas)
            return bmp
        }

        @JvmStatic
        @JvmOverloads
        fun setImageView(
            context: Context, widget: RemoteViews, iconPack: IconPack?, viewId: Int,
            conditionCode: Int, useResourceIcon: Boolean, iconNightMode: Int,
            bitmapCache: MutableMap<IconBitmapKey, Bitmap>? = null
        ) {
            val cacheKey = IconBitmapKey(conditionCode, iconNightMode, useResourceIcon)
            if (useResourceIcon && iconPack != null) {
                val iconContext = IconProvider.getIconContext(context, iconNightMode)
                val resId = iconPack.getLocalResId(iconContext, conditionCode)

                if (resId != IconPack.RESOURCE_NOT_FOUND) {
                    if (iconNightMode == Configuration.UI_MODE_NIGHT_UNDEFINED) {
                        widget.setImageViewResource(viewId, resId)
                        return
                    }
                    val cached = bitmapCache?.get(cacheKey)
                    if (cached != null && !cached.isRecycled) {
                        widget.setImageViewBitmap(viewId, cached)
                        return
                    }
                    val bmp = drawableToBitmap(iconContext, iconContext.getDrawable(resId))
                    if (bmp != null) {
                        bitmapCache?.put(cacheKey, bmp)
                        widget.setImageViewBitmap(viewId, bmp)
                        return
                    }
                }
            }

            val cached = bitmapCache?.get(cacheKey)
            if (cached != null && !cached.isRecycled) {
                widget.setImageViewBitmap(viewId, cached)
                return
            }
            val d = OmniJawsClient.get().getWeatherConditionImage(context, conditionCode)
            val bmp = drawableToBitmap(context, d) ?: return
            bitmapCache?.put(cacheKey, bmp)
            widget.setImageViewBitmap(viewId, bmp)
        }

        private fun getWeatherDataString(min: String?, max: String?, tempUnits: String?): String {
            val safeMin = min?.takeIf { it.isNotBlank() } ?: "--"
            val safeUnits = tempUnits ?: ""
            return if (max != null) {
                val safeMax = max.takeIf { it.isNotBlank() } ?: "--"
                "$safeMin/$safeMax$safeUnits"
            } else {
                "$safeMin$safeUnits"
            }
        }

        internal fun updateAllWidgetsSync(context: Context) {
            val appWidgetManager = AppWidgetManager.getInstance(context) ?: return
            val weatherIds = appWidgetManager.getAppWidgetIds(
                ComponentName(context, WeatherAppWidgetProvider::class.java)
            )
            val pebbleIds = appWidgetManager.getAppWidgetIds(
                ComponentName(context, WeatherPebbleAppWidgetProvider::class.java)
            )
            if (weatherIds.isEmpty() && pebbleIds.isEmpty()) return

            OmniJawsClient.get().queryWeather(context)
            val bitmapCache = mutableMapOf<IconBitmapKey, Bitmap>()
            updateWidgetsSync(context, appWidgetManager, weatherIds, queryFirst = false, bitmapCache = bitmapCache)
            WeatherPebbleAppWidgetProvider.updateWidgetsSync(
                context, appWidgetManager, pebbleIds, queryFirst = false, bitmapCache = bitmapCache
            )
        }

        @JvmStatic
        fun updateAllWidgets(context: Context) {
            val appContext = context.applicationContext
            runOffMainThread {
                updateAllWidgetsSync(appContext)
            }
        }

        @JvmStatic
        fun disableAllWidgets(context: Context) {
            val appContext = context.applicationContext
            runOffMainThread {
                updateAllWidgetsSync(appContext)
            }
        }
    }
}
