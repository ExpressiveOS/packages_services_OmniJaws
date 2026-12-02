/*
 * Copyright 2025-2026 AxionOS Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package org.omnirom.omnijaws.ui.components

import android.graphics.drawable.Drawable
import android.text.format.DateFormat
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.axion.compose.preferences.PreferenceTokens
import com.android.axion.compose.theme.withTabularNums
import com.android.internal.util.android.OmniJawsClient
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import org.omnirom.omnijaws.R

private val ITEM_WIDTH = 64.dp
private val ITEM_SPACING = 4.dp
private val ROW_HORIZONTAL_PADDING = 12.dp
private val GRAPH_VERTICAL_PADDING = 6.dp
private const val MAX_HOURS = 24
private const val ONE_HOUR_MS = 60L * 60L * 1000L

@Composable
fun HourlyForecastCard(
    hourlyForecasts: List<OmniJawsClient.HourlyForecast>,
    tempUnits: String,
    iconPack: String,
    iconTheme: Int,
    getConditionIcon: (Int) -> Drawable?,
) {
    val items = remember(hourlyForecasts) { hourlyForecasts.take(MAX_HOURS) }
    if (items.isEmpty()) return

    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val hourFormat = remember(configuration, DateFormat.is24HourFormat(context)) {
        val locale = Locale.getDefault()
        val pattern = DateFormat.getBestDateTimePattern(locale, "j")
        SimpleDateFormat(pattern, locale)
    }
    val nowLabel = stringResource(R.string.omnijaws_hourly_now)
    val currentHourStart = remember(items) {
        System.currentTimeMillis() / ONE_HOUR_MS * ONE_HOUR_MS
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        shape = RoundedCornerShape(PreferenceTokens.CornerRadiusOuter),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(modifier = Modifier.padding(top = 16.dp, bottom = 12.dp)) {
            Text(
                text = stringResource(R.string.omnijaws_forecast_card_hourly_title),
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 20.dp),
            )

            Spacer(modifier = Modifier.height(12.dp))

            val scrollState = rememberScrollState()
            val fontScale = LocalDensity.current.fontScale
            val itemWidth = (ITEM_WIDTH.value * fontScale.coerceAtLeast(1f)).dp
            val contentWidth = itemWidth * items.size + ITEM_SPACING * (items.size - 1)

            Column(
                modifier = Modifier
                    .horizontalScroll(scrollState)
                    .padding(horizontal = ROW_HORIZONTAL_PADDING),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(ITEM_SPACING)) {
                    items.forEach { hourly ->
                        HourlyItem(
                            hourly = hourly,
                            tempUnits = tempUnits,
                            iconPack = iconPack,
                            iconTheme = iconTheme,
                            getConditionIcon = getConditionIcon,
                            hourFormat = hourFormat,
                            nowLabel = nowLabel,
                            currentHourStart = currentHourStart,
                            itemWidth = itemWidth,
                        )
                    }
                }

                if (items.count { it.temperature.isFinite() } > 1) {
                    Spacer(modifier = Modifier.height(8.dp))
                    TemperatureGraph(
                        temps = items.map { it.temperature },
                        itemWidth = itemWidth,
                        modifier = Modifier
                            .width(contentWidth)
                            .height(48.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun HourlyItem(
    hourly: OmniJawsClient.HourlyForecast,
    tempUnits: String,
    iconPack: String,
    iconTheme: Int,
    getConditionIcon: (Int) -> Drawable?,
    hourFormat: SimpleDateFormat,
    nowLabel: String,
    currentHourStart: Long,
    itemWidth: Dp,
) {
    val timeText = remember(hourly.timestamp, hourFormat, currentHourStart) {
        when {
            hourly.timestamp <= 0L -> nowLabel
            hourly.timestamp < currentHourStart + ONE_HOUR_MS &&
                hourly.timestamp >= currentHourStart -> nowLabel
            else -> hourFormat.format(Date(hourly.timestamp))
        }
    }
    val icon = remember(hourly.conditionCode, iconPack, iconTheme) {
        if (hourly.conditionCode < 0) null else getConditionIcon(hourly.conditionCode)
    }
    val tempText = remember(hourly.temperature) {
        if (hourly.temperature.isFinite()) "${hourly.temperature.roundToInt()}°" else "–"
    }

    Column(
        modifier = Modifier
            .width(itemWidth)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = tempText,
            style = MaterialTheme.typography.bodyLargeEmphasized.withTabularNums(),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(4.dp))
        if (icon != null) {
            Image(
                painter = rememberDrawablePainter(icon),
                contentDescription = listOfNotNull(
                    hourly.condition?.takeIf { it.isNotBlank() },
                    if (hourly.temperature.isFinite()) {
                        "${hourly.temperature.roundToInt()}$tempUnits"
                    } else null,
                ).joinToString(", ").ifEmpty { null },
                modifier = Modifier.size(28.dp),
            )
        } else {
            Spacer(modifier = Modifier.size(28.dp))
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = timeText,
            style = MaterialTheme.typography.labelMedium.withTabularNums(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TemperatureGraph(
    temps: List<Float>,
    itemWidth: Dp,
    modifier: Modifier = Modifier,
) {
    val lineColor = MaterialTheme.colorScheme.primary
    val density = LocalDensity.current
    val itemWidthPx = with(density) { itemWidth.toPx() }
    val cellStepPx = with(density) { (itemWidth + ITEM_SPACING).toPx() }

    Box(
        modifier = modifier.drawWithCache {
            val finite = temps.filter { it.isFinite() }
            if (finite.size < 2) {
                return@drawWithCache onDrawBehind {}
            }

            val minTemp = finite.min()
            val maxTemp = finite.max()
            val range = (maxTemp - minTemp).coerceAtLeast(1f)
            val paddingY = GRAPH_VERTICAL_PADDING.toPx()

            val cachedPath = Path()
            temps.forEachIndexed { index, temp ->
                if (!temp.isFinite()) return@forEachIndexed
                val x = index * cellStepPx + itemWidthPx / 2f
                val y = paddingY + (1f - (temp - minTemp) / range) * (size.height - 2 * paddingY)
                if (cachedPath.isEmpty) cachedPath.moveTo(x, y) else cachedPath.lineTo(x, y)
            }
            val cachedStroke = Stroke(
                width = 2.5.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            )

            onDrawBehind {
                drawPath(
                    path = cachedPath,
                    color = lineColor,
                    style = cachedStroke,
                )
            }
        },
    )
}
