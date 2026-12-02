/*
 * Copyright 2025 AxionOS Project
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
@file:OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)

package org.omnirom.omnijaws.ui.components

import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.DeviceThermostat
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.android.axion.compose.preferences.PreferenceTokens
import com.android.axion.compose.theme.withTabularNums
import com.android.internal.util.android.OmniJawsClient
import com.google.android.material.color.MaterialColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay
import org.omnirom.omnijaws.R

@Composable
private fun isDarkSurfaceTheme(): Boolean = MaterialTheme.colorScheme.surface.luminance() < 0.5f

private fun Color.harmonizedWith(primaryArgb: Int): Color =
    Color(MaterialColors.harmonize(this.toArgb(), primaryArgb))

@Composable
fun DetailCardsGrid(weather: OmniJawsClient.WeatherInfo) {
    val isMetric = (weather.tempUnits ?: "").contains("C", ignoreCase = true)

    val cards = buildList<@Composable (Modifier) -> Unit> {
        if (!weather.feelsLike.isNaN()) {
            add { m ->
                FeelsLikeCard(weather.feelsLike, weather.temp, weather.tempUnits ?: "", m)
            }
        }
        if (!weather.uvi.isNaN()) {
            add { m -> UvIndexCard(weather.uvi, m) }
        }
        if (weather.humidity.hasReading()) {
            add { m -> HumidityCard(weather.humidity, m) }
        }
        if (weather.windSpeed.hasReading()) {
            add { m ->
                WindCard(
                    speed = weather.windSpeed,
                    direction = weather.pinWheel ?: "",
                    windUnits = weather.windUnits ?: "",
                    windDeg = weather.windDirection?.replace("°", "")?.trim()?.toIntOrNull() ?: 0,
                    modifier = m
                )
            }
        }
        if (!weather.pressure.isNaN()) {
            add { m -> PressureCard(weather.pressure, m) }
        }
        if (!weather.visibility.isNaN()) {
            add { m -> VisibilityCard(weather.visibility, isMetric, m) }
        }
        if (weather.sunrise > 0 && weather.sunset > weather.sunrise) {
            add { m -> SunriseSunsetCard(weather.sunrise, weather.sunset, m) }
        }
        if (!weather.dewPoint.isNaN()) {
            add { m ->
                DewPointCard(weather.dewPoint, weather.tempUnits ?: "", m)
            }
        }
    }

    if (cards.isEmpty()) return

    val singleColumn = LocalDensity.current.fontScale >= 1.5f
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (singleColumn) {
            cards.forEach { card ->
                card(Modifier.fillMaxWidth())
            }
        } else {
            cards.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    pair.forEach { card ->
                        card(Modifier.weight(1f).fillMaxHeight())
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

private fun String?.hasReading(): Boolean =
    !this.isNullOrBlank() && this.any { it.isDigit() }

@Composable
private fun DetailCard(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.heightIn(min = 160.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        shape = RoundedCornerShape(PreferenceTokens.CornerRadiusOuter),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMediumEmphasized,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
private fun FeelsLikeCard(
    feelsLike: Float,
    actualTemp: String?,
    tempUnits: String,
    modifier: Modifier
) {
    val actual = remember(actualTemp) { actualTemp?.trim()?.toFloatOrNull() }
    val isFahrenheit = tempUnits.contains("F", ignoreCase = true)
    val minT = if (isFahrenheit) 14f else -10f
    val maxT = if (isFahrenheit) 104f else 40f
    fun frac(t: Float) = ((t - minT) / (maxT - minT)).coerceIn(0f, 1f)

    DetailCard(
        icon = Icons.Outlined.DeviceThermostat,
        title = stringResource(R.string.omnijaws_detail_feels_like),
        modifier = modifier
    ) {
        Text(
            text = "${feelsLike.roundToInt()}$tempUnits",
            style = MaterialTheme.typography.headlineLargeEmphasized.withTabularNums(),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (actual != null) {
            val delta = (feelsLike - actual).roundToInt()
            val deltaText = when {
                delta > 0 -> "Δ +$delta°"
                delta < 0 -> "Δ -${abs(delta)}°"
                else -> "Δ 0°"
            }
            Text(
                text = deltaText,
                style = MaterialTheme.typography.bodyMedium.withTabularNums(),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Spacer(modifier = Modifier.weight(1f))
        FeelsLikeBar(
            feelsFraction = frac(feelsLike),
            actualFraction = actual?.let { frac(it) },
            modifier = Modifier.fillMaxWidth().height(12.dp)
        )
    }
}

@Composable
private fun FeelsLikeBar(
    feelsFraction: Float,
    actualFraction: Float?,
    modifier: Modifier
) {
    val darkTheme = isDarkSurfaceTheme()
    val primaryArgb = MaterialTheme.colorScheme.primary.toArgb()
    val gradient = remember(darkTheme, primaryArgb) {
        val base = if (darkTheme) {
            listOf(
                Color(0xFF64B5F6),
                Color(0xFF81C784),
                Color(0xFFFFB74D),
                Color(0xFFEF5350),
            )
        } else {
            listOf(
                Color(0xFF1565C0),
                Color(0xFF2E7D32),
                Color(0xFFD84315),
                Color(0xFFC62828),
            )
        }
        base.map { it.harmonizedWith(primaryArgb) }
    }
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val markerColor = MaterialTheme.colorScheme.onSurface
    val markerCore = MaterialTheme.colorScheme.surfaceContainerLow
    val f = feelsFraction.coerceIn(0f, 1f)

    Box(
        modifier = modifier.drawWithCache {
            val y = size.height / 2f
            val markerRadius = 5.dp.toPx()
            val barStroke = 6.dp.toPx()
            val trackStroke = 8.dp.toPx()
            val startX = markerRadius
            val endX = (size.width - markerRadius).coerceAtLeast(startX)
            val usable = (endX - startX).coerceAtLeast(0f)
            val barBrush = Brush.horizontalGradient(
                colors = gradient,
                startX = startX,
                endX = endX.coerceAtLeast(startX + 1f),
            )
            val actualStroke = Stroke(width = 2.dp.toPx())
            val actualRadius = 4.dp.toPx()
            val coreRadius = 3.dp.toPx()

            onDrawBehind {
                drawLine(
                    color = trackColor,
                    start = Offset(startX, y),
                    end = Offset(endX, y),
                    strokeWidth = trackStroke,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    brush = barBrush,
                    start = Offset(startX, y),
                    end = Offset(endX, y),
                    strokeWidth = barStroke,
                    cap = StrokeCap.Round,
                )
                actualFraction?.let { af ->
                    val ax = (startX + usable * af.coerceIn(0f, 1f)).coerceIn(startX, endX)
                    drawCircle(markerColor, actualRadius, Offset(ax, y), style = actualStroke)
                }
                val fx = (startX + usable * f).coerceIn(startX, endX)
                drawCircle(markerColor, markerRadius, Offset(fx, y))
                drawCircle(markerCore, coreRadius, Offset(fx, y))
            }
        }
    )
}

@Composable
private fun UvIndexCard(uvi: Float, modifier: Modifier) {
    val levelRes = remember(uvi) {
        when {
            uvi <= 2 -> R.string.omnijaws_uv_level_low
            uvi <= 5 -> R.string.omnijaws_uv_level_moderate
            uvi <= 7 -> R.string.omnijaws_uv_level_high
            uvi <= 10 -> R.string.omnijaws_uv_level_very_high
            else -> R.string.omnijaws_uv_level_extreme
        }
    }

    DetailCard(
        icon = Icons.Outlined.WbSunny,
        title = stringResource(R.string.omnijaws_detail_uv_index),
        modifier = modifier
    ) {
        Text(
            text = "${uvi.roundToInt()}",
            style = MaterialTheme.typography.headlineLargeEmphasized.withTabularNums(),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = stringResource(levelRes),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(10.dp))
        Spacer(modifier = Modifier.weight(1f))
        UvBar(uvi = uvi, modifier = Modifier.fillMaxWidth().height(6.dp))
    }
}

@Composable
private fun UvBar(uvi: Float, modifier: Modifier) {
    val fraction = (uvi / 11f).coerceIn(0f, 1f)
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val activeColor = when {
        uvi <= 2 -> MaterialTheme.colorScheme.tertiary
        uvi <= 5 -> MaterialTheme.colorScheme.secondary
        uvi <= 7 -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.error
    }

    Canvas(modifier = modifier) {
        val radius = size.height / 2f
        val startX = radius
        val endX = (size.width - radius).coerceAtLeast(startX)
        val usable = (endX - startX).coerceAtLeast(0f)
        val y = size.height / 2f

        drawLine(
            color = trackColor,
            start = Offset(startX, y),
            end = Offset(endX, y),
            strokeWidth = size.height,
            cap = StrokeCap.Round
        )
        if (fraction > 0f) {
            drawLine(
                color = activeColor,
                start = Offset(startX, y),
                end = Offset(startX + usable * fraction, y),
                strokeWidth = size.height,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun ProgressBar(
    fraction: Float,
    gradient: List<Color>,
    modifier: Modifier
) {
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val f = fraction.coerceIn(0f, 1f)

    Box(
        modifier = modifier.drawWithCache {
            val y = size.height / 2f
            val radius = size.height / 2f
            val startX = radius
            val endX = (size.width - radius).coerceAtLeast(startX)
            val usable = (endX - startX).coerceAtLeast(0f)
            val activeBrush = Brush.horizontalGradient(
                colors = gradient,
                startX = startX,
                endX = endX.coerceAtLeast(startX + 1f),
            )

            onDrawBehind {
                drawLine(
                    color = trackColor,
                    start = Offset(startX, y),
                    end = Offset(endX, y),
                    strokeWidth = size.height,
                    cap = StrokeCap.Round,
                )
                if (f > 0f) {
                    drawLine(
                        brush = activeBrush,
                        start = Offset(startX, y),
                        end = Offset(startX + usable * f, y),
                        strokeWidth = size.height,
                        cap = StrokeCap.Round,
                    )
                }
            }
        }
    )
}

@Composable
private fun ScaleBar(
    fraction: Float,
    gradient: List<Color>,
    modifier: Modifier
) {
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val markerColor = MaterialTheme.colorScheme.onSurface
    val markerCore = MaterialTheme.colorScheme.surfaceContainerLow
    val f = fraction.coerceIn(0f, 1f)

    Box(
        modifier = modifier.drawWithCache {
            val y = size.height / 2f
            val markerRadius = 5.dp.toPx()
            val coreRadius = 3.dp.toPx()
            val barHeight = 6.dp.toPx()
            val trackHeight = 8.dp.toPx()
            val startX = markerRadius
            val endX = (size.width - markerRadius).coerceAtLeast(startX)
            val usable = (endX - startX).coerceAtLeast(0f)
            val barBrush = Brush.horizontalGradient(
                colors = gradient,
                startX = startX,
                endX = endX.coerceAtLeast(startX + 1f),
            )

            onDrawBehind {
                drawLine(
                    color = trackColor,
                    start = Offset(startX, y),
                    end = Offset(endX, y),
                    strokeWidth = trackHeight,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    brush = barBrush,
                    start = Offset(startX, y),
                    end = Offset(endX, y),
                    strokeWidth = barHeight,
                    cap = StrokeCap.Round,
                )
                val markerX = (startX + usable * f).coerceIn(startX, endX)
                drawCircle(markerColor, markerRadius, Offset(markerX, y))
                drawCircle(markerCore, coreRadius, Offset(markerX, y))
            }
        }
    )
}

@Composable
private fun HumidityCard(humidity: String?, modifier: Modifier) {
    val text = humidity ?: ""
    val percent = remember(text) {
        text.filter { it.isDigit() }.toIntOrNull()
    }
    val darkTheme = isDarkSurfaceTheme()
    val primaryArgb = MaterialTheme.colorScheme.primary.toArgb()
    val humidityGradient = remember(darkTheme, primaryArgb) {
        val base = if (darkTheme) {
            listOf(Color(0xFF81D4FA), Color(0xFF29B6F6))
        } else {
            listOf(Color(0xFF0277BD), Color(0xFF01579B))
        }
        base.map { it.harmonizedWith(primaryArgb) }
    }

    DetailCard(
        icon = Icons.Outlined.WaterDrop,
        title = stringResource(R.string.omnijaws_detail_humidity),
        modifier = modifier
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.headlineLargeEmphasized.withTabularNums(),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (percent != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Spacer(modifier = Modifier.weight(1f))
            ProgressBar(
                fraction = percent / 100f,
                gradient = humidityGradient,
                modifier = Modifier.fillMaxWidth().height(6.dp)
            )
        }
    }
}

@Composable
private fun WindCard(
    speed: String?,
    direction: String,
    windUnits: String,
    windDeg: Int,
    modifier: Modifier
) {
    DetailCard(
        icon = Icons.Outlined.Air,
        title = stringResource(R.string.omnijaws_detail_wind),
        modifier = modifier
    ) {
        Text(
            text = "${speed ?: ""} $windUnits".trim(),
            style = MaterialTheme.typography.headlineSmallEmphasized.withTabularNums(),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = direction,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(10.dp))
        Spacer(modifier = Modifier.weight(1f))
        WindCompass(
            degrees = windDeg,
            modifier = Modifier
                .size(72.dp)
                .align(Alignment.CenterHorizontally)
        )
    }
}

@Composable
private fun WindCompass(degrees: Int, modifier: Modifier) {
    val outlineColor = MaterialTheme.colorScheme.outline
    val primaryColor = MaterialTheme.colorScheme.primary
    val faintColor = MaterialTheme.colorScheme.onSurfaceVariant

    Canvas(modifier = modifier) {
        val cx = size.width / 2
        val cy = size.height / 2
        val radius = size.minDimension / 2 - 4.dp.toPx()

        drawCircle(
            color = outlineColor,
            radius = radius,
            center = Offset(cx, cy),
            style = Stroke(width = 1.5.dp.toPx())
        )

        val tickLength = 6.dp.toPx()
        for (i in 0 until 4) {
            val angle = (i * 90 - 90) * PI / 180
            val startX = cx + (radius - tickLength) * cos(angle).toFloat()
            val startY = cy + (radius - tickLength) * sin(angle).toFloat()
            val endX = cx + radius * cos(angle).toFloat()
            val endY = cy + radius * sin(angle).toFloat()
            drawLine(outlineColor, Offset(startX, startY), Offset(endX, endY), 1.5.dp.toPx())
        }

        drawCircle(faintColor, 1.5.dp.toPx(), Offset(cx, cy - radius))

        val angle = (degrees - 90) * PI / 180
        val tipLen = radius - 8.dp.toPx()
        val tipX = cx + tipLen * cos(angle).toFloat()
        val tipY = cy + tipLen * sin(angle).toFloat()

        val tailLen = radius - 14.dp.toPx()
        val tailX = cx - tailLen * cos(angle).toFloat()
        val tailY = cy - tailLen * sin(angle).toFloat()
        drawLine(outlineColor, Offset(cx, cy), Offset(tailX, tailY), 2.dp.toPx(), cap = StrokeCap.Round)

        drawLine(primaryColor, Offset(cx, cy), Offset(tipX, tipY), 2.5.dp.toPx(), cap = StrokeCap.Round)
        val headLen = 7.dp.toPx()
        val headSpread = (20 * PI / 180)
        val leftX = tipX - headLen * cos(angle - headSpread).toFloat()
        val leftY = tipY - headLen * sin(angle - headSpread).toFloat()
        val rightX = tipX - headLen * cos(angle + headSpread).toFloat()
        val rightY = tipY - headLen * sin(angle + headSpread).toFloat()
        drawLine(primaryColor, Offset(tipX, tipY), Offset(leftX, leftY), 2.5.dp.toPx(), cap = StrokeCap.Round)
        drawLine(primaryColor, Offset(tipX, tipY), Offset(rightX, rightY), 2.5.dp.toPx(), cap = StrokeCap.Round)

        drawCircle(outlineColor, 2.dp.toPx(), Offset(cx, cy))
    }
}

@Composable
private fun PressureCard(pressure: Float, modifier: Modifier) {
    val levelRes = remember(pressure) {
        when {
            pressure < 1009 -> R.string.omnijaws_pressure_level_low
            pressure > 1022 -> R.string.omnijaws_pressure_level_high
            else -> R.string.omnijaws_pressure_level_normal
        }
    }
    val fraction = remember(pressure) { ((pressure - 980f) / 60f).coerceIn(0f, 1f) }
    val gradient = listOf(
        MaterialTheme.colorScheme.tertiary,
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.error
    )

    DetailCard(
        icon = Icons.Outlined.Compress,
        title = stringResource(R.string.omnijaws_detail_pressure),
        modifier = modifier
    ) {
        Text(
            text = "${pressure.roundToInt()}",
            style = MaterialTheme.typography.headlineLargeEmphasized.withTabularNums(),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "${stringResource(R.string.omnijaws_unit_hpa)} · ${stringResource(levelRes)}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(10.dp))
        Spacer(modifier = Modifier.weight(1f))
        ScaleBar(
            fraction = fraction,
            gradient = gradient,
            modifier = Modifier.fillMaxWidth().height(12.dp)
        )
    }
}

@Composable
private fun VisibilityCard(visibility: Float, isMetric: Boolean, modifier: Modifier) {
    val clearAt = if (isMetric) 10f else 6f
    val goodAt = if (isMetric) 4f else 2.5f
    val moderateAt = if (isMetric) 1f else 0.6f

    val levelRes = remember(visibility, isMetric) {
        when {
            visibility >= clearAt -> R.string.omnijaws_visibility_level_clear
            visibility >= goodAt -> R.string.omnijaws_visibility_level_good
            visibility >= moderateAt -> R.string.omnijaws_visibility_level_moderate
            else -> R.string.omnijaws_visibility_level_poor
        }
    }
    val fraction = remember(visibility, isMetric) { (visibility / clearAt).coerceIn(0f, 1f) }
    val unit = stringResource(
        if (isMetric) R.string.omnijaws_unit_km else R.string.omnijaws_unit_mi
    )
    val darkTheme = isDarkSurfaceTheme()
    val outline = MaterialTheme.colorScheme.outline
    val primaryArgb = MaterialTheme.colorScheme.primary.toArgb()
    val gradient = remember(darkTheme, outline, primaryArgb) {
        if (darkTheme) {
            listOf(
                outline,
                Color(0xFF90A4AE).harmonizedWith(primaryArgb),
                Color(0xFF4FC3F7).harmonizedWith(primaryArgb),
            )
        } else {
            listOf(
                outline,
                Color(0xFF546E7A).harmonizedWith(primaryArgb),
                Color(0xFF0277BD).harmonizedWith(primaryArgb),
            )
        }
    }

    DetailCard(
        icon = Icons.Outlined.Visibility,
        title = stringResource(R.string.omnijaws_detail_visibility),
        modifier = modifier
    ) {
        Text(
            text = String.format(Locale.getDefault(), "%.1f", visibility),
            style = MaterialTheme.typography.headlineLargeEmphasized.withTabularNums(),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "$unit · ${stringResource(levelRes)}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(10.dp))
        Spacer(modifier = Modifier.weight(1f))
        ScaleBar(
            fraction = fraction,
            gradient = gradient,
            modifier = Modifier.fillMaxWidth().height(12.dp)
        )
    }
}

@Composable
private fun SunriseSunsetCard(sunrise: Long, sunset: Long, modifier: Modifier) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val timeFormat = remember(configuration, DateFormat.is24HourFormat(context)) {
        val locale = Locale.getDefault()
        SimpleDateFormat(DateFormat.getBestDateTimePattern(locale, "jm"), locale)
    }
    val sunriseTime = remember(sunrise, timeFormat) { timeFormat.format(Date(sunrise)) }
    val sunsetTime = remember(sunset, timeFormat) { timeFormat.format(Date(sunset)) }
    val daylightHours = remember(sunrise, sunset, context) {
        val diff = (sunset - sunrise).coerceAtLeast(0L)
        val hours = diff / 3600000
        val minutes = (diff % 3600000) / 60000
        context.getString(R.string.omnijaws_daylight_duration_format, hours, minutes)
    }

    DetailCard(
        icon = Icons.Outlined.WbTwilight,
        title = stringResource(R.string.omnijaws_detail_sunrise_sunset),
        modifier = modifier
    ) {
        Text(
            text = daylightHours,
            style = MaterialTheme.typography.bodyMedium.withTabularNums(),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(10.dp))
        Spacer(modifier = Modifier.weight(1f))
        SunArc(
            sunrise = sunrise,
            sunset = sunset,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        )
        Spacer(modifier = Modifier.height(4.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = sunriseTime,
                style = MaterialTheme.typography.labelSmall.withTabularNums(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = sunsetTime,
                style = MaterialTheme.typography.labelSmall.withTabularNums(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SunArc(sunrise: Long, sunset: Long, modifier: Modifier) {
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val horizonColor = MaterialTheme.colorScheme.outlineVariant
    val sunColor = MaterialTheme.colorScheme.primary
    val nightSunColor = MaterialTheme.colorScheme.onSurfaceVariant
    val darkTheme = isDarkSurfaceTheme()

    val lifecycleOwner = LocalLifecycleOwner.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(lifecycleOwner, sunrise, sunset) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                now = System.currentTimeMillis()
                delay(60_000L)
            }
        }
    }
    val dayLength = (sunset - sunrise).coerceAtLeast(1L)
    val isDay = now in sunrise..sunset
    val progress = ((now - sunrise).toFloat() / dayLength).coerceIn(0f, 1f)

    val primaryArgb = MaterialTheme.colorScheme.primary.toArgb()
    val skyGradient = remember(darkTheme, primaryArgb) {
        val base = if (darkTheme) {
            listOf(Color(0xFFFFB74D), Color(0xFFFFD54F), Color(0xFFFF8A65))
        } else {
            listOf(Color(0xFFD84315), Color(0xFFB26A00), Color(0xFFBF360C))
        }
        base.map { it.harmonizedWith(primaryArgb) }
    }

    Box(
        modifier = modifier.drawWithCache {
            val w = size.width
            val h = size.height
            val sunHaloRadius = 9.dp.toPx()
            val arcPad = sunHaloRadius.coerceAtLeast(4.dp.toPx())
            val belowHorizon = 8.dp.toPx()
            val baseY = h - belowHorizon
            val domeH = (baseY - arcPad).coerceAtLeast(1f)

            fun arcX(t: Float) = arcPad + (w - 2 * arcPad).coerceAtLeast(0f) * t
            fun arcY(t: Float) = baseY - domeH * sin(PI * t).toFloat()

            val steps = 60
            val trackPath = Path()
            for (i in 0..steps) {
                val t = i.toFloat() / steps
                if (i == 0) trackPath.moveTo(arcX(t), arcY(t)) else trackPath.lineTo(arcX(t), arcY(t))
            }

            val activePath = if (isDay && progress > 0f) {
                val activeSteps = (steps * progress).toInt().coerceAtLeast(1)
                Path().apply {
                    for (i in 0..activeSteps) {
                        val t = i.toFloat() / steps
                        if (i == 0) moveTo(arcX(t), arcY(t)) else lineTo(arcX(t), arcY(t))
                    }
                }
            } else {
                null
            }

            val trackStroke = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round)
            val activeStroke = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round)
            val nightStroke = Stroke(width = 1.5.dp.toPx())
            val skyBrush = Brush.horizontalGradient(
                colors = skyGradient,
                startX = arcPad,
                endX = (w - arcPad).coerceAtLeast(arcPad + 1f),
            )
            val horizonStrokeWidth = 1.dp.toPx()
            val horizonDotRadius = 2.dp.toPx()
            val sunCoreRadius = 4.5.dp.toPx()
            val nightSunRadius = 4.dp.toPx()
            val sunX = if (isDay) arcX(progress) else if (now < sunrise) arcX(0f) else arcX(1f)
            val sunY = if (isDay) arcY(progress) else baseY + belowHorizon / 2f

            onDrawBehind {
                drawLine(
                    color = horizonColor,
                    start = Offset(0f, baseY),
                    end = Offset(w, baseY),
                    strokeWidth = horizonStrokeWidth,
                )
                drawCircle(horizonColor, horizonDotRadius, Offset(arcX(0f), baseY))
                drawCircle(horizonColor, horizonDotRadius, Offset(arcX(1f), baseY))
                drawPath(trackPath, trackColor, style = trackStroke)

                if (isDay) {
                    if (activePath != null) {
                        drawPath(activePath, brush = skyBrush, style = activeStroke)
                    }
                    drawCircle(sunColor.copy(alpha = 0.22f), sunHaloRadius, Offset(sunX, sunY))
                    drawCircle(sunColor, sunCoreRadius, Offset(sunX, sunY))
                } else {
                    drawCircle(
                        nightSunColor.copy(alpha = 0.5f),
                        nightSunRadius,
                        Offset(sunX, sunY),
                        style = nightStroke,
                    )
                }
            }
        }
    )
}

@Composable
private fun DewPointCard(dewPoint: Float, tempUnits: String, modifier: Modifier) {
    val isFahrenheit = tempUnits.contains("F", ignoreCase = true)
    val levelRes = remember(dewPoint, isFahrenheit) {
        if (isFahrenheit) {
            when {
                dewPoint < 50 -> R.string.omnijaws_dew_point_dry
                dewPoint < 61 -> R.string.omnijaws_dew_point_comfortable
                dewPoint < 70 -> R.string.omnijaws_dew_point_slightly_humid
                else -> R.string.omnijaws_dew_point_humid
            }
        } else {
            when {
                dewPoint < 10 -> R.string.omnijaws_dew_point_dry
                dewPoint < 16 -> R.string.omnijaws_dew_point_comfortable
                dewPoint < 21 -> R.string.omnijaws_dew_point_slightly_humid
                else -> R.string.omnijaws_dew_point_humid
            }
        }
    }
    val fraction = remember(dewPoint, isFahrenheit) {
        if (isFahrenheit) ((dewPoint - 32f) / 47f).coerceIn(0f, 1f)   // 32..79 F
        else ((dewPoint - 0f) / 26f).coerceIn(0f, 1f)                 // 0..26 C
    }
    val darkTheme = isDarkSurfaceTheme()
    val primaryArgb = MaterialTheme.colorScheme.primary.toArgb()
    val gradient = remember(darkTheme, primaryArgb) {
        val base = if (darkTheme) {
            listOf(Color(0xFFFFB74D), Color(0xFF81C784), Color(0xFF4FC3F7))
        } else {
            listOf(Color(0xFFD84315), Color(0xFF2E7D32), Color(0xFF0277BD))
        }
        base.map { it.harmonizedWith(primaryArgb) }
    }

    DetailCard(
        icon = Icons.Outlined.WaterDrop,
        title = stringResource(R.string.omnijaws_detail_dew_point),
        modifier = modifier
    ) {
        Text(
            text = "${dewPoint.roundToInt()}$tempUnits",
            style = MaterialTheme.typography.headlineLargeEmphasized.withTabularNums(),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = stringResource(levelRes),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(10.dp))
        Spacer(modifier = Modifier.weight(1f))
        ScaleBar(
            fraction = fraction,
            gradient = gradient,
            modifier = Modifier.fillMaxWidth().height(12.dp)
        )
    }
}
