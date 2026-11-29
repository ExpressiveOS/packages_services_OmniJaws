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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.axion.compose.expressive.rememberExpressiveHaptics
import com.android.axion.compose.expressive.rememberExpressiveReducedMotion
import com.android.axion.compose.preferences.PreferenceTokens
import com.android.axion.compose.theme.withTabularNums
import com.android.internal.util.android.OmniJawsClient
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.omnirom.omnijaws.R

private const val DATE_PATTERN = "yyyy-MM-dd"

@Composable
fun DailyForecastCard(
    forecasts: List<OmniJawsClient.DayForecast>,
    currentTemp: String?,
    iconPack: String,
    iconTheme: Int,
    getConditionIcon: (Int) -> Drawable?,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val reducedMotion = rememberExpressiveReducedMotion()
    val haptics = rememberExpressiveHaptics()

    val validForecasts = remember(forecasts) { forecasts.filter { it.isValid() } }
    if (validForecasts.isEmpty()) return

    val todayKey = remember(forecasts) {
        SimpleDateFormat(DATE_PATTERN, Locale.US).format(Date())
    }

    val collapsedCount = 3.coerceAtMost(validForecasts.size)

    val allLows = validForecasts.mapNotNull { it.low?.toFloatOrNull() }
    val allHighs = validForecasts.mapNotNull { it.high?.toFloatOrNull() }
    val globalMin = allLows.minOrNull() ?: 0f
    val globalMax = allHighs.maxOrNull() ?: 100f
    val currentTempFloat = currentTemp?.trim()?.toFloatOrNull()

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        shape = RoundedCornerShape(PreferenceTokens.CornerRadiusOuter),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(modifier = Modifier.padding(vertical = 16.dp)) {
            Text(
                text = stringResource(R.string.omnijaws_forecast_card_title),
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 20.dp),
            )

            Spacer(modifier = Modifier.height(12.dp))

            validForecasts.take(collapsedCount).forEach { forecast ->
                val isToday = forecast.date == todayKey
                DailyForecastRow(
                    forecast = forecast,
                    isToday = isToday,
                    globalMin = globalMin,
                    globalMax = globalMax,
                    currentTemp = if (isToday) currentTempFloat else null,
                    iconPack = iconPack,
                    iconTheme = iconTheme,
                    getConditionIcon = getConditionIcon,
                )
            }

            val extraRows: @Composable () -> Unit = {
                Column {
                    validForecasts.drop(collapsedCount).forEach { forecast ->
                        DailyForecastRow(
                            forecast = forecast,
                            isToday = false,
                            globalMin = globalMin,
                            globalMax = globalMax,
                            currentTemp = null,
                            iconPack = iconPack,
                            iconTheme = iconTheme,
                            getConditionIcon = getConditionIcon,
                        )
                    }
                }
            }

            if (reducedMotion) {
                if (expanded) {
                    extraRows()
                }
            } else {
                AnimatedVisibility(
                    visible = expanded,
                    enter = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()) +
                        expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()),
                    exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) +
                        shrinkVertically(MaterialTheme.motionScheme.fastSpatialSpec()),
                ) {
                    extraRows()
                }
            }

            if (validForecasts.size > collapsedCount) {
                BoxToggleRow(
                    expanded = expanded,
                    onToggle = {
                        val next = !expanded
                        haptics.performToggle(next)
                        expanded = next
                    },
                )
            }
        }
    }
}

@Composable
private fun BoxToggleRow(
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    val stateDesc = stringResource(
        if (expanded) R.string.omnijaws_state_expanded else R.string.omnijaws_state_collapsed,
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        horizontalArrangement = Arrangement.Center,
    ) {
        Row(
            modifier = Modifier
                .defaultMinSize(minHeight = 48.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .semantics { stateDescription = stateDesc }
                .clickable(role = Role.Button, onClick = onToggle)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = if (expanded) {
                    stringResource(R.string.omnijaws_forecast_show_less)
                } else {
                    stringResource(R.string.omnijaws_forecast_show_more)
                },
                style = MaterialTheme.typography.labelLargeEmphasized,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(
                imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun DailyForecastRow(
    forecast: OmniJawsClient.DayForecast,
    isToday: Boolean,
    globalMin: Float,
    globalMax: Float,
    currentTemp: Float?,
    iconPack: String,
    iconTheme: Int,
    getConditionIcon: (Int) -> Drawable?,
) {
    val icon = remember(forecast.conditionCode, iconPack, iconTheme) {
        if (forecast.conditionCode < 0) null else getConditionIcon(forecast.conditionCode)
    }
    val todayLabel = stringResource(R.string.omnijaws_forecast_today)
    val dayName = remember(forecast.date, isToday, todayLabel) {
        formatDayName(forecast.date, isToday, todayLabel)
    }

    val fontScale = LocalDensity.current.fontScale
    val tempMinWidth = (44f * fontScale.coerceIn(1f, 2f)).dp
    val dayStyle = if (isToday) {
        MaterialTheme.typography.bodyLargeEmphasized
    } else {
        MaterialTheme.typography.bodyLarge
    }

    if (fontScale >= 1.5f) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = dayName,
                    style = dayStyle,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (icon != null) {
                    Image(
                        painter = rememberDrawablePainter(icon),
                        contentDescription = forecast.condition,
                        modifier = Modifier.size(24.dp),
                    )
                } else {
                    Spacer(modifier = Modifier.size(24.dp))
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${forecast.low}°",
                    style = MaterialTheme.typography.bodyMedium.withTabularNums(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Start,
                    modifier = Modifier.widthIn(min = tempMinWidth),
                )
                TemperatureBar(
                    low = forecast.low?.toFloatOrNull() ?: 0f,
                    high = forecast.high?.toFloatOrNull() ?: 0f,
                    globalMin = globalMin,
                    globalMax = globalMax,
                    currentTemp = currentTemp,
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .padding(horizontal = 8.dp),
                )
                Text(
                    text = "${forecast.high}°",
                    style = MaterialTheme.typography.bodyMediumEmphasized.withTabularNums(),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                    modifier = Modifier.widthIn(min = tempMinWidth),
                )
            }
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = dayName,
                style = dayStyle,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(min = 56.dp),
            )

            Spacer(modifier = Modifier.width(8.dp))

            if (icon != null) {
                Image(
                    painter = rememberDrawablePainter(icon),
                    contentDescription = forecast.condition,
                    modifier = Modifier.size(24.dp),
                )
            } else {
                Spacer(modifier = Modifier.size(24.dp))
            }

            Spacer(modifier = Modifier.width(12.dp))

            Text(
                text = "${forecast.low}°",
                style = MaterialTheme.typography.bodyMedium.withTabularNums(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End,
                modifier = Modifier.widthIn(min = tempMinWidth),
            )

            TemperatureBar(
                low = forecast.low?.toFloatOrNull() ?: 0f,
                high = forecast.high?.toFloatOrNull() ?: 0f,
                globalMin = globalMin,
                globalMax = globalMax,
                currentTemp = currentTemp,
                modifier = Modifier
                    .weight(1f)
                    .height(6.dp)
                    .padding(horizontal = 8.dp),
            )

            Text(
                text = "${forecast.high}°",
                style = MaterialTheme.typography.bodyMediumEmphasized.withTabularNums(),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End,
                modifier = Modifier.widthIn(min = tempMinWidth),
            )
        }
    }
}

@Composable
private fun TemperatureBar(
    low: Float,
    high: Float,
    globalMin: Float,
    globalMax: Float,
    currentTemp: Float?,
    modifier: Modifier = Modifier,
) {
    val range = (globalMax - globalMin).coerceAtLeast(1f)
    val startFraction = ((low - globalMin) / range).coerceIn(0f, 1f)
    val endFraction = ((high - globalMin) / range).coerceIn(0f, 1f)
    val primaryColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val markerRing = MaterialTheme.colorScheme.surfaceContainerLow
    val markerColor = MaterialTheme.colorScheme.onSurface

    Canvas(modifier = modifier) {
        val radius = size.height / 2
        val usable = (size.width - 2 * radius).coerceAtLeast(0f)

        drawLine(
            color = trackColor,
            start = Offset(radius, size.height / 2),
            end = Offset(size.width - radius, size.height / 2),
            strokeWidth = size.height,
            cap = StrokeCap.Round,
        )

        val barStart = radius + usable * startFraction
        val barEnd = (radius + usable * endFraction).coerceAtLeast(barStart)
        drawLine(
            color = primaryColor,
            start = Offset(barStart, size.height / 2),
            end = Offset(barEnd, size.height / 2),
            strokeWidth = size.height,
            cap = StrokeCap.Round,
        )

        if (currentTemp != null && currentTemp.isFinite()) {
            val currentFraction = ((currentTemp - globalMin) / range).coerceIn(0f, 1f)
            val cx = radius + usable * currentFraction
            drawCircle(
                color = markerRing,
                radius = radius,
                center = Offset(cx, size.height / 2),
            )
            drawCircle(
                color = markerColor,
                radius = radius * 0.6f,
                center = Offset(cx, size.height / 2),
            )
        }
    }
}

private fun formatDayName(dateStr: String?, isToday: Boolean, todayLabel: String): String {
    if (isToday) return todayLabel
    if (dateStr == null) return ""
    return try {
        val sdf = SimpleDateFormat(DATE_PATTERN, Locale.US)
        val date = sdf.parse(dateStr) ?: return dateStr
        SimpleDateFormat("EEE", Locale.getDefault()).format(date)
    } catch (_: Exception) {
        dateStr
    }
}

private fun OmniJawsClient.DayForecast.isValid(): Boolean {
    val d = date
    if (d.isNullOrBlank() || d.equals("NaN", ignoreCase = true)) return false

    val lowVal = low?.toFloatOrNull()
    val highVal = high?.toFloatOrNull()
    if (lowVal == null || highVal == null) return false
    if (!lowVal.isFinite() || !highVal.isFinite()) return false

    return true
}
