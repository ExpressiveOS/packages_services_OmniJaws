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
@file:OptIn(
    ExperimentalLayoutApi::class,
    ExperimentalMaterial3ExpressiveApi::class,
)

package org.omnirom.omnijaws.ui

import android.graphics.drawable.Drawable
import android.text.style.URLSpan
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.DeviceThermostat
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.LocationOff
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.core.text.HtmlCompat
import com.android.axion.compose.expressive.ExpressiveEmptyState
import com.android.axion.compose.expressive.ExpressiveMorphButton
import com.android.axion.compose.expressive.ExpressiveMorphContainer
import com.android.axion.compose.expressive.ExpressiveMorphLoadingIndicator
import com.android.axion.compose.expressive.ExpressiveSegmentOption
import com.android.axion.compose.expressive.ExpressiveSegmentedButtonRow
import com.android.axion.compose.expressive.ExpressiveShapePreset
import com.android.axion.compose.expressive.ExpressiveWavyCircularProgress
import com.android.axion.compose.expressive.rememberExpressiveHaptics
import com.android.axion.compose.expressive.rememberExpressiveReducedMotion
import com.android.axion.compose.preferences.BasePreference
import com.android.axion.compose.preferences.ClickablePreference
import com.android.axion.compose.preferences.ExpressiveShapes
import com.android.axion.compose.preferences.ListPreference
import com.android.axion.compose.preferences.LocalPreferencePosition
import com.android.axion.compose.preferences.MainSwitchPreference
import com.android.axion.compose.preferences.PreferenceGroup
import com.android.axion.compose.preferences.PreferenceTokens
import com.android.axion.compose.preferences.SwitchPreference
import com.android.axion.compose.preferences.dialogWidth
import com.android.axion.compose.preferences.preferencePosition
import com.android.axion.compose.preferences.preferenceShape
import com.android.axion.compose.scaffold.AxionScaffold
import com.android.axion.compose.theme.EmphasizedTabularStyle
import com.android.axion.compose.theme.withTabularNums
import com.android.internal.util.android.OmniJawsClient
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.omnirom.omnijaws.R
import org.omnirom.omnijaws.icon.IconProvider
import org.omnirom.omnijaws.ui.components.rememberDrawablePainter

@Composable
fun WeatherSettingsScreen(
    state: SettingsUiState,
    onBack: () -> Unit,
    onEnableChanged: (Boolean) -> Unit,
    onProviderChanged: (String) -> Unit,
    onUnitsChanged: (String) -> Unit,
    onIntervalChanged: (String) -> Unit,
    onForceUpdate: () -> Unit,
    onCustomLocationChanged: (Boolean) -> Unit,
    onLocationPickerClick: () -> Unit,
    onCustomLocationSelected: (name: String, lat: Double, lon: Double) -> Unit = { _, _, _ -> },
    onIconPackChanged: (String) -> Unit,
    onIconThemeChanged: (String) -> Unit,
    onOwmKeyChanged: (String) -> Unit,
    onPirateWeatherKeyChanged: (String) -> Unit,
    onVisualCrossingKeyChanged: (String) -> Unit,
    onRequestLocationPermission: () -> Unit,
    onRequestBackgroundLocationPermission: () -> Unit,
    getConditionIcon: (Int) -> Drawable? = { null },
) {
    val reducedMotion = rememberExpressiveReducedMotion()
    var showCustomLocationDialog by rememberSaveable { mutableStateOf(false) }

    if (showCustomLocationDialog) {
        CustomLocationPickerDialog(
            currentLocationName = state.locationName,
            onLocationSelected = { name, lat, lon ->
                showCustomLocationDialog = false
                onCustomLocationSelected(name, lat, lon)
            },
            onOpenFullScreenPicker = {
                showCustomLocationDialog = false
                onLocationPickerClick()
            },
            onDismiss = { showCustomLocationDialog = false },
        )
    }

    AxionScaffold(
        title = stringResource(R.string.omnijaws_weather_config_title),
        onBackClick = onBack,
        collapsedByDefault = false,
        containerColor = MaterialTheme.colorScheme.surface,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            MainSwitchPreference(
                title = stringResource(R.string.omnijaws_enable_title),
                checked = state.enabled,
                onCheckedChange = onEnableChanged,
            )

            val settingsBody: @Composable () -> Unit = {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    LiveWeatherHeroPreviewCard(
                        weather = state.weatherInfo,
                        isUpdating = state.isUpdating,
                        providerId = state.provider,
                        iconPack = state.iconPack,
                        iconTheme = state.iconTheme,
                        getConditionIcon = getConditionIcon,
                        onForceUpdate = onForceUpdate,
                    )

                    PreferenceGroup(title = stringResource(R.string.omnijaws_category_general)) {
                        item {
                            ListPreference(
                                title = stringResource(R.string.omnijaws_provider_title),
                                summary = providerLabel(state.provider),
                                icon = Icons.Outlined.Cloud,
                                options = listOf(
                                    "0" to stringResource(R.string.omnijaws_provider_openweathermap),
                                    "1" to stringResource(R.string.omnijaws_provider_metnorway),
                                    "2" to stringResource(R.string.omnijaws_provider_pirate_weather),
                                    "3" to stringResource(R.string.omnijaws_provider_openmeteo),
                                    "4" to stringResource(R.string.omnijaws_provider_visualcrossing),
                                ),
                                value = state.provider,
                                onValueChange = onProviderChanged,
                            )
                        }
                        item {
                            SegmentedUnitsPreference(
                                selectedUnits = state.units,
                                onUnitsChanged = onUnitsChanged,
                            )
                        }
                        item {
                            ListPreference(
                                title = stringResource(R.string.omnijaws_update_interval_title),
                                summary = intervalLabel(state.updateInterval),
                                icon = Icons.Outlined.Schedule,
                                options = listOf(
                                    "1" to stringResource(R.string.omnijaws_interval_1_hour),
                                    "2" to stringResource(R.string.omnijaws_interval_2_hour),
                                    "4" to stringResource(R.string.omnijaws_interval_4_hour),
                                    "6" to stringResource(R.string.omnijaws_interval_6_hour),
                                    "12" to stringResource(R.string.omnijaws_interval_12_hour),
                                ),
                                value = state.updateInterval,
                                onValueChange = onIntervalChanged,
                            )
                        }
                        item {
                            LastUpdatePreference(
                                lastUpdateTime = state.lastUpdateTime,
                                isUpdating = state.isUpdating,
                                onForceUpdate = onForceUpdate,
                            )
                        }
                    }

                    PreferenceGroup(title = stringResource(R.string.omnijaws_weather_custom_location_title)) {
                        item {
                            SwitchPreference(
                                title = stringResource(R.string.omnijaws_custom_location_title),
                                summary = stringResource(R.string.omnijaws_custom_location_summary),
                                checked = state.customLocation,
                                onCheckedChange = onCustomLocationChanged,
                                icon = Icons.Outlined.MyLocation,
                            )
                        }
                        if (state.customLocation) {
                            item {
                                ClickablePreference(
                                    title = stringResource(R.string.omnijaws_weather_custom_location_title),
                                    summary = state.locationName.ifEmpty {
                                        stringResource(R.string.omnijaws_weather_custom_location_missing)
                                    },
                                    icon = Icons.Outlined.LocationOn,
                                    onClick = { showCustomLocationDialog = true },
                                )
                            }
                        }
                        if (!state.customLocation && !state.hasLocationPermission) {
                            item {
                                ClickablePreference(
                                    title = stringResource(R.string.omnijaws_grant_location_permission_title),
                                    summary = stringResource(R.string.omnijaws_grant_location_permission_summary),
                                    icon = Icons.Outlined.Security,
                                    onClick = onRequestLocationPermission,
                                )
                            }
                        }
                        if (!state.customLocation && state.hasLocationPermission &&
                            !state.hasBackgroundLocationPermission
                        ) {
                            item {
                                ClickablePreference(
                                    title = stringResource(R.string.omnijaws_grant_background_location_title),
                                    summary = stringResource(R.string.omnijaws_grant_background_location_summary),
                                    icon = Icons.Outlined.Security,
                                    onClick = onRequestBackgroundLocationPermission,
                                )
                            }
                        }
                    }

                    if (state.iconPacks.isNotEmpty()) {
                        PreferenceGroup(title = stringResource(R.string.omnijaws_category_appearance)) {
                            item {
                                ListPreference(
                                    title = stringResource(R.string.omnijaws_weather_icon_pack_title),
                                    summary = state.iconPacks.firstOrNull { it.value == state.iconPack }?.label,
                                    icon = Icons.Outlined.Palette,
                                    options = state.iconPacks.map { it.value to it.label },
                                    value = state.iconPack,
                                    onValueChange = onIconPackChanged,
                                )
                            }
                            if (state.iconPackSupportsTheming) {
                                item {
                                    ListPreference(
                                        title = stringResource(R.string.omnijaws_icon_theme_title),
                                        summary = iconThemeLabel(state.iconTheme),
                                        options = listOf(
                                            IconProvider.ICON_THEME_SYSTEM.toString() to
                                                stringResource(R.string.omnijaws_theme_system),
                                            IconProvider.ICON_THEME_LIGHT.toString() to
                                                stringResource(R.string.omnijaws_theme_light),
                                            IconProvider.ICON_THEME_DARK.toString() to
                                                stringResource(R.string.omnijaws_theme_dark),
                                        ),
                                        value = state.iconTheme,
                                        onValueChange = onIconThemeChanged,
                                    )
                                }
                            }
                        }
                    }

                    // API section is only relevant for providers that require an API key.
                    if (state.provider == "0" || state.provider == "2" || state.provider == "4") {
                        PreferenceGroup(title = stringResource(R.string.omnijaws_category_api)) {
                            if (state.provider == "0") {
                                item {
                                    EditTextPreference(
                                        title = stringResource(R.string.omnijaws_owm_key),
                                        value = state.owmKey,
                                        emptyText = stringResource(R.string.omnijaws_provider_disabled),
                                        onValueChange = onOwmKeyChanged,
                                    )
                                }
                            }
                            if (state.provider == "2") {
                                item {
                                    EditTextPreference(
                                        title = stringResource(R.string.omnijaws_pirate_weather_key),
                                        value = state.pirateWeatherKey,
                                        emptyText = stringResource(R.string.omnijaws_provider_disabled),
                                        onValueChange = onPirateWeatherKeyChanged,
                                    )
                                }
                            }
                            if (state.provider == "4") {
                                item {
                                    EditTextPreference(
                                        title = stringResource(R.string.omnijaws_visual_crossing_key),
                                        value = state.visualCrossingKey,
                                        emptyText = stringResource(R.string.omnijaws_provider_disabled),
                                        onValueChange = onVisualCrossingKeyChanged,
                                    )
                                }
                            }
                            item {
                                PlainNotePreference(text = stringResource(R.string.omnijaws_api_key_note))
                            }
                            item {
                                HtmlNotePreference(html = stringResource(R.string.omnijaws_api_links_note))
                            }
                        }
                    }
                }
            }

            if (reducedMotion) {
                if (state.enabled) {
                    settingsBody()
                }
            } else {
                AnimatedVisibility(
                    visible = state.enabled,
                    enter = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()) +
                        expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()),
                    exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) +
                        shrinkVertically(MaterialTheme.motionScheme.fastSpatialSpec()),
                ) {
                    settingsBody()
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun LiveWeatherHeroPreviewCard(
    weather: OmniJawsClient.WeatherInfo?,
    isUpdating: Boolean,
    providerId: String,
    iconPack: String,
    iconTheme: String,
    getConditionIcon: (Int) -> Drawable?,
    onForceUpdate: () -> Unit,
) {
    val conditionDrawable = remember(weather?.conditionCode, iconPack, iconTheme) {
        val code = weather?.conditionCode ?: -1
        if (code < 0) null else getConditionIcon(code)
    }

    val cardBrush = Brush.linearGradient(
        colors = listOf(
            MaterialTheme.colorScheme.surfaceContainerLow,
            MaterialTheme.colorScheme.surfaceContainer,
        ),
    )

    val refreshActionLabel = stringResource(R.string.omnijaws_refresh_weather_action)
    val refreshDescription = remember(weather?.condition, refreshActionLabel) {
        val cond = weather?.condition?.takeIf { it.isNotBlank() }
        if (cond != null) "$cond, $refreshActionLabel" else refreshActionLabel
    }

    val stackAction = LocalDensity.current.fontScale >= 1.4f

    val updateButton: @Composable (Modifier) -> Unit = { btnModifier ->
        ExpressiveMorphButton(
            onClick = onForceUpdate,
            enabled = !isUpdating,
            selected = false,
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            modifier = btnModifier,
            leadingIcon = {
                if (isUpdating) {
                    ExpressiveWavyCircularProgress(
                        size = 18.dp,
                        strokeWidth = 2.5.dp,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
            },
        ) {
            Text(
                text = stringResource(R.string.omnijaws_update_title),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(PreferenceTokens.CornerRadiusOuter))
            .background(cardBrush)
            .padding(20.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ExpressiveMorphContainer(
                active = !isUpdating && weather != null,
                inactivePreset = ExpressiveShapePreset.SQUIRCLE,
                activePreset = ExpressiveShapePreset.COOKIE_9,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                onClick = onForceUpdate,
                role = Role.Button,
                modifier = Modifier
                    .size(if (stackAction) 64.dp else 72.dp)
                    .semantics(mergeDescendants = true) {
                        contentDescription = refreshDescription
                    },
            ) {
                when {
                    isUpdating -> {
                        ExpressiveMorphLoadingIndicator(
                            size = 42.dp,
                            contained = false,
                        )
                    }
                    conditionDrawable != null -> {
                        Image(
                            painter = rememberDrawablePainter(conditionDrawable),
                            contentDescription = null,
                            modifier = Modifier.size(44.dp),
                        )
                    }
                    else -> {
                        Icon(
                            imageVector = Icons.Outlined.Cloud,
                            contentDescription = null,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                if (weather != null) {
                    Text(
                        text = "${weather.temp ?: "--"}${weather.tempUnits ?: ""}",
                        style = (if (stackAction) {
                            MaterialTheme.typography.headlineLargeEmphasized
                        } else {
                            MaterialTheme.typography.displaySmallEmphasized
                        }).withTabularNums(),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = listOfNotNull(
                            weather.city?.takeIf { it.isNotBlank() },
                            weather.condition?.takeIf { it.isNotBlank() },
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = if (stackAction) 2 else 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    Text(
                        text = stringResource(
                            if (isUpdating) R.string.omnijaws_service_progress
                            else R.string.omnijaws_service_unknown,
                        ),
                        style = MaterialTheme.typography.titleLargeEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = providerLabel(providerId),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (!stackAction) {
                updateButton(Modifier)
            }
        }

        if (stackAction) {
            Spacer(modifier = Modifier.height(12.dp))
            updateButton(Modifier.fillMaxWidth())
        }

        if (weather != null) {
            Spacer(modifier = Modifier.height(16.dp))
            val actualTempInt = remember(weather.temp) {
                weather.temp?.trim()?.toFloatOrNull()?.roundToInt()
            }
            val feelsLikeInt = if (!weather.feelsLike.isNaN()) weather.feelsLike.roundToInt() else null
            val showFeelsLikeChip = feelsLikeInt != null &&
                (actualTempInt == null || feelsLikeInt != actualTempInt)

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (showFeelsLikeChip && feelsLikeInt != null) {
                    WeatherMetricChip(
                        icon = Icons.Outlined.DeviceThermostat,
                        text = stringResource(
                            R.string.omnijaws_feels_like_chip,
                            "$feelsLikeInt${weather.tempUnits ?: ""}",
                        ),
                    )
                } else if (!weather.pressure.isNaN()) {
                    WeatherMetricChip(
                        icon = Icons.Outlined.Compress,
                        text = "${weather.pressure.roundToInt()} ${stringResource(R.string.omnijaws_unit_hpa)}",
                    )
                }
                if (!weather.windSpeed.isNullOrBlank()) {
                    WeatherMetricChip(
                        icon = Icons.Outlined.Air,
                        text = "${weather.windSpeed} ${weather.windUnits ?: ""}".trim(),
                    )
                }
                if (!weather.humidity.isNullOrBlank()) {
                    WeatherMetricChip(
                        icon = Icons.Outlined.WaterDrop,
                        text = weather.humidity,
                    )
                }
            }
        }
    }
}

@Composable
internal fun WeatherMetricChip(
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(15.dp),
        )
        Text(
            text = text,
            style = EmphasizedTabularStyle(MaterialTheme.typography.labelMediumEmphasized),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SegmentedUnitsPreference(
    selectedUnits: String,
    onUnitsChanged: (String) -> Unit,
) {
    val shape = preferenceShape(LocalPreferencePosition.current)
    val options = listOf(
        ExpressiveSegmentOption(
            value = "0",
            label = stringResource(R.string.omnijaws_unit_metric),
            icon = Icons.Outlined.DeviceThermostat,
        ),
        ExpressiveSegmentOption(
            value = "1",
            label = stringResource(R.string.omnijaws_unit_imperial),
            icon = Icons.Outlined.DeviceThermostat,
        ),
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(
                horizontal = PreferenceTokens.PaddingHorizontal,
                vertical = PreferenceTokens.PaddingVertical,
            ),
    ) {
        Text(
            text = stringResource(R.string.omnijaws_units_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(10.dp))
        ExpressiveSegmentedButtonRow(
            options = options,
            selectedValue = selectedUnits,
            onValueSelected = onUnitsChanged,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun LastUpdatePreference(
    lastUpdateTime: String,
    isUpdating: Boolean,
    onForceUpdate: () -> Unit,
) {
    val haptics = rememberExpressiveHaptics()
    BasePreference(
        title = stringResource(R.string.omnijaws_last_update_time),
        summary = when {
            isUpdating -> stringResource(R.string.omnijaws_service_progress)
            lastUpdateTime.isEmpty() -> stringResource(R.string.omnijaws_weather_last_update_never)
            else -> lastUpdateTime
        },
        icon = Icons.Outlined.Update,
        modifier = Modifier.clickable(enabled = !isUpdating) {
            haptics.performConfirm()
            onForceUpdate()
        },
        widget = if (isUpdating) {
            {
                ExpressiveWavyCircularProgress(
                    size = 24.dp,
                    strokeWidth = 3.dp,
                )
            }
        } else {
            null
        },
    )
}

@Composable
private fun CustomLocationPickerDialog(
    currentLocationName: String,
    onLocationSelected: (name: String, lat: Double, lon: Double) -> Unit,
    onOpenFullScreenPicker: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var query by rememberSaveable { mutableStateOf(currentLocationName) }
    var searchStatus by rememberSaveable { mutableStateOf(LocationSearchStatus.IDLE) }
    val results = remember { mutableStateListOf<GeoLocationItem>() }
    val scope = rememberCoroutineScope()
    var searchJob by remember { mutableStateOf<Job?>(null) }
    val focusRequester = remember { FocusRequester() }
    val haptics = rememberExpressiveHaptics()

    fun triggerSearch(targetQuery: String, immediate: Boolean = false) {
        searchJob?.cancel()
        if (targetQuery.isBlank()) {
            results.clear()
            searchStatus = LocationSearchStatus.IDLE
            return
        }
        searchStatus = LocationSearchStatus.SEARCHING
        searchJob = scope.launch {
            if (!immediate) {
                delay(450)
            }
            when (val outcome = searchGeoNamesLocations(context, targetQuery, maxResults = 5)) {
                is GeoSearchResult.Success -> {
                    results.clear()
                    results.addAll(outcome.items)
                    searchStatus = if (outcome.items.isEmpty()) {
                        LocationSearchStatus.EMPTY
                    } else {
                        LocationSearchStatus.RESULTS
                    }
                }
                GeoSearchResult.Offline -> {
                    results.clear()
                    searchStatus = LocationSearchStatus.OFFLINE
                }
                GeoSearchResult.Error -> {
                    results.clear()
                    searchStatus = LocationSearchStatus.ERROR
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        if (query.isNotBlank() && results.isEmpty() &&
            (searchStatus == LocationSearchStatus.IDLE ||
                searchStatus == LocationSearchStatus.SEARCHING ||
                searchStatus == LocationSearchStatus.RESULTS)
        ) {
            triggerSearch(query, immediate = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = ExpressiveShapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.width(dialogWidth()),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.omnijaws_location_browse_activity_title),
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = {
                        haptics.performStepTick()
                        onOpenFullScreenPicker()
                    },
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.OpenInFull,
                        contentDescription = stringResource(R.string.omnijaws_open_full_picker),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(24.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (query.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.omnijaws_location_city_name),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            BasicTextField(
                                value = query,
                                onValueChange = { next ->
                                    query = next
                                    triggerSearch(next, immediate = false)
                                },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = { triggerSearch(query, immediate = true) },
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(focusRequester),
                            )
                        }
                        if (searchStatus == LocationSearchStatus.SEARCHING) {
                            Box(
                                modifier = Modifier.size(48.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                ExpressiveWavyCircularProgress(
                                    size = 18.dp,
                                    strokeWidth = 2.5.dp,
                                )
                            }
                        } else if (query.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    haptics.performStepTick()
                                    query = ""
                                    results.clear()
                                    searchJob?.cancel()
                                    searchStatus = LocationSearchStatus.IDLE
                                },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.omnijaws_clear_search),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }

                when (searchStatus) {
                    LocationSearchStatus.SEARCHING -> {
                        if (results.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                ExpressiveMorphLoadingIndicator(
                                    size = 44.dp,
                                    contained = true,
                                )
                            }
                        } else {
                            DialogLocationResultsList(
                                results = results,
                                onSelect = { loc ->
                                    haptics.performConfirm()
                                    onLocationSelected(loc.city, loc.lat, loc.lon)
                                },
                            )
                        }
                    }

                    LocationSearchStatus.RESULTS -> {
                        DialogLocationResultsList(
                            results = results,
                            onSelect = { loc ->
                                haptics.performConfirm()
                                onLocationSelected(loc.city, loc.lat, loc.lon)
                            },
                        )
                    }

                    LocationSearchStatus.EMPTY -> {
                        ExpressiveEmptyState(
                            icon = Icons.Outlined.LocationOff,
                            title = stringResource(R.string.omnijaws_location_no_results),
                            description = stringResource(R.string.omnijaws_location_no_results_summary),
                        )
                    }

                    LocationSearchStatus.OFFLINE -> {
                        ExpressiveEmptyState(
                            icon = Icons.Outlined.CloudOff,
                            title = stringResource(R.string.omnijaws_location_offline),
                            description = stringResource(R.string.omnijaws_location_offline_summary),
                            actionLabel = stringResource(R.string.omnijaws_retry_action),
                            onAction = { triggerSearch(query, immediate = true) },
                            isError = true,
                        )
                    }

                    LocationSearchStatus.ERROR -> {
                        ExpressiveEmptyState(
                            icon = Icons.Outlined.CloudOff,
                            title = stringResource(R.string.omnijaws_location_search_error),
                            description = stringResource(R.string.omnijaws_location_search_error_summary),
                            actionLabel = stringResource(R.string.omnijaws_retry_action),
                            onAction = { triggerSearch(query, immediate = true) },
                            isError = true,
                        )
                    }

                    LocationSearchStatus.IDLE -> Unit
                }
            }
        },
        confirmButton = {
            ExpressiveMorphButton(
                onClick = {
                    if (query.isNotBlank()) {
                        triggerSearch(query, immediate = true)
                    } else {
                        onOpenFullScreenPicker()
                    }
                },
                selected = true,
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            ) {
                Text(
                    text = stringResource(R.string.omnijaws_action_search),
                    style = MaterialTheme.typography.labelLargeEmphasized,
                )
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                shape = CircleShape,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
                Text(stringResource(android.R.string.cancel))
            }
        },
    )
}

@Composable
private fun DialogLocationResultsList(
    results: List<GeoLocationItem>,
    onSelect: (GeoLocationItem) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 260.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(PreferenceTokens.ItemSpacing),
    ) {
        results.forEachIndexed { index, loc ->
            val itemShape = preferenceShape(
                preferencePosition(index = index, count = results.size),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(itemShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .clickable(role = Role.Button) { onSelect(loc) }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Outlined.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = loc.city,
                        style = MaterialTheme.typography.bodyLargeEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = loc.cityExt,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun providerLabel(value: String): String = when (value) {
    "0" -> stringResource(R.string.omnijaws_provider_openweathermap)
    "1" -> stringResource(R.string.omnijaws_provider_metnorway)
    "2" -> stringResource(R.string.omnijaws_provider_pirate_weather)
    "3" -> stringResource(R.string.omnijaws_provider_openmeteo)
    "4" -> stringResource(R.string.omnijaws_provider_visualcrossing)
    else -> value
}

@Composable
private fun intervalLabel(value: String): String = when (value) {
    "1" -> stringResource(R.string.omnijaws_interval_1_hour)
    "2" -> stringResource(R.string.omnijaws_interval_2_hour)
    "4" -> stringResource(R.string.omnijaws_interval_4_hour)
    "6" -> stringResource(R.string.omnijaws_interval_6_hour)
    "12" -> stringResource(R.string.omnijaws_interval_12_hour)
    else -> value
}

@Composable
private fun iconThemeLabel(value: String): String = when (value) {
    IconProvider.ICON_THEME_SYSTEM.toString() -> stringResource(R.string.omnijaws_theme_system)
    IconProvider.ICON_THEME_LIGHT.toString() -> stringResource(R.string.omnijaws_theme_light)
    IconProvider.ICON_THEME_DARK.toString() -> stringResource(R.string.omnijaws_theme_dark)
    else -> value
}

@Composable
private fun EditTextPreference(
    title: String,
    value: String,
    emptyText: String,
    onValueChange: (String) -> Unit,
) {
    var showDialog by rememberSaveable { mutableStateOf(false) }
    var textValue by rememberSaveable(value) { mutableStateOf(value) }

    ClickablePreference(
        title = title,
        summary = value.ifEmpty { emptyText },
        icon = Icons.Outlined.Key,
        onClick = { showDialog = true },
    )

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            shape = ExpressiveShapes.extraLarge,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.width(dialogWidth()),
            properties = DialogProperties(usePlatformDefaultWidth = false),
            title = {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                )
            },
            text = {
                OutlinedTextField(
                    value = textValue,
                    onValueChange = { textValue = it },
                    singleLine = true,
                    shape = ExpressiveShapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                ExpressiveMorphButton(
                    onClick = {
                        onValueChange(textValue.trim())
                        showDialog = false
                    },
                    selected = true,
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                ) {
                    Text(stringResource(android.R.string.ok))
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        textValue = value
                        showDialog = false
                    },
                    shape = CircleShape,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun PlainNotePreference(text: String) {
    val shape = preferenceShape(LocalPreferencePosition.current)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun HtmlNotePreference(html: String) {
    val shape = preferenceShape(LocalPreferencePosition.current)
    val linkColor = MaterialTheme.colorScheme.primary

    val annotated = remember(html, linkColor) {
        val spanned = HtmlCompat.fromHtml(html, HtmlCompat.FROM_HTML_MODE_LEGACY)
        val linkStyles = TextLinkStyles(
            style = SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline),
        )
        buildAnnotatedString {
            append(spanned.toString())
            for (span in spanned.getSpans(0, spanned.length, URLSpan::class.java)) {
                val start = spanned.getSpanStart(span)
                val end = spanned.getSpanEnd(span)
                if (start in 0 until end && end <= length) {
                    addLink(LinkAnnotation.Url(span.url, linkStyles), start, end)
                }
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text(
            text = annotated,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
