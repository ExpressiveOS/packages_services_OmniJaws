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
import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.DeviceThermostat
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.axion.compose.expressive.ExpressiveMorphButton
import com.android.axion.compose.expressive.ExpressiveMorphContainer
import com.android.axion.compose.expressive.ExpressiveMorphLoadingIndicator
import com.android.axion.compose.expressive.ExpressiveShapePreset
import com.android.axion.compose.expressive.ExpressiveSnackbarHost
import com.android.axion.compose.expressive.ExpressiveWavyCircularProgress
import com.android.axion.compose.expressive.ExpressiveWavyLinearProgress
import com.android.axion.compose.expressive.rememberExpressiveHaptics
import com.android.axion.compose.expressive.rememberExpressiveReducedMotion
import com.android.axion.compose.preferences.PreferenceTokens
import com.android.axion.compose.theme.withTabularNums
import com.android.internal.util.android.OmniJawsClient
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import org.omnirom.omnijaws.R
import org.omnirom.omnijaws.ui.components.DailyForecastCard
import org.omnirom.omnijaws.ui.components.DetailCardsGrid
import org.omnirom.omnijaws.ui.components.HourlyForecastCard
import org.omnirom.omnijaws.ui.components.rememberDrawablePainter

@Composable
fun WeatherDashboardScreen(
    uiState: WeatherUiState,
    onRefresh: () -> Unit,
    onSettingsClick: () -> Unit,
    onLocationClick: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    iconPack: String,
    iconTheme: Int,
    getConditionIcon: (Int) -> Drawable?,
    onDismissRefreshError: () -> Unit = {},
) {
    val context = LocalContext.current
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(uiState.refreshError, uiState.refreshErrorNonce) {
        val errorCode = uiState.refreshError ?: return@LaunchedEffect
        val cachedWeather = uiState.weatherInfo ?: return@LaunchedEffect
        val lastUpdated = cachedWeather.getLastUpdateTime().orEmpty()
        val message = when {
            errorCode == OmniJawsClient.EXTRA_ERROR_LOCATION ->
                context.getString(R.string.omnijaws_error_location)
            errorCode == OmniJawsClient.EXTRA_ERROR_DISABLED ->
                context.getString(R.string.omnijaws_error_disabled)
            lastUpdated.isNotBlank() ->
                context.getString(R.string.omnijaws_refresh_failed_with_time, lastUpdated)
            else ->
                context.getString(R.string.omnijaws_refresh_failed)
        }
        val retryLabel = context.getString(R.string.omnijaws_retry_action)
        snackbarHostState.currentSnackbarData?.dismiss()
        val result = snackbarHostState.showSnackbar(
            message = message,
            actionLabel = retryLabel,
            withDismissAction = true,
            duration = SnackbarDuration.Long,
        )
        onDismissRefreshError()
        if (result == SnackbarResult.ActionPerformed) {
            onRefresh()
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            DrawerContent(
                city = uiState.weatherInfo?.city ?: "",
                onSettingsClick = {
                    scope.launch { drawerState.close() }
                    onSettingsClick()
                },
                onLocationClick = {
                    scope.launch { drawerState.close() }
                    onLocationClick()
                },
            )
        },
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Column(modifier = Modifier.fillMaxSize()) {
                    TopBar(
                        city = uiState.weatherInfo?.city ?: "",
                        isRefreshing = uiState.isLoading,
                        onMenuClick = { scope.launch { drawerState.open() } },
                        onRefreshClick = onRefresh,
                        onSettingsClick = onSettingsClick,
                        modifier = Modifier.windowInsetsPadding(
                            WindowInsets.statusBars.union(
                                WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)
                            )
                        ),
                    )

                    val weatherInfo = uiState.weatherInfo
                    when {
                        weatherInfo != null -> {
                            RefreshIndicator(
                                visible = uiState.isLoading,
                                modifier = Modifier.windowInsetsPadding(
                                    WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)
                                ),
                            )
                            WeatherContent(
                                weather = weatherInfo,
                                isLoading = uiState.isLoading,
                                iconPack = iconPack,
                                iconTheme = iconTheme,
                                getConditionIcon = getConditionIcon,
                                onRefresh = onRefresh,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        uiState.isLoading -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .navigationBarsPadding(),
                                contentAlignment = Alignment.Center,
                            ) {
                                ExpressiveMorphLoadingIndicator(
                                    size = 56.dp,
                                    contained = true,
                                )
                            }
                        }
                        else -> {
                            ErrorState(
                                error = uiState.error,
                                locationIssue = uiState.locationIssue,
                                apiKeyMissing = uiState.apiKeyMissing,
                                onRefresh = onRefresh,
                                onSettingsClick = onSettingsClick,
                                onOpenLocationSettings = onOpenLocationSettings,
                                onRequestLocationPermission = onRequestLocationPermission,
                                onPickLocation = onLocationClick,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                            )
                        }
                    }
                }

                ExpressiveSnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .windowInsetsPadding(
                            WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)
                        )
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun RefreshIndicator(
    visible: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!visible) return
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp),
    ) {
        ExpressiveWavyLinearProgress(
            progress = null,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun ErrorState(
    error: Int?,
    locationIssue: LocationIssue,
    apiKeyMissing: Boolean,
    onRefresh: () -> Unit,
    onSettingsClick: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onPickLocation: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isLocationError = error == OmniJawsClient.EXTRA_ERROR_LOCATION
    val locationFix = if (isLocationError) locationIssue else LocationIssue.NONE
    val showApiKeyError = apiKeyMissing && !isLocationError &&
        error != OmniJawsClient.EXTRA_ERROR_DISABLED

    val titleRes = if (showApiKeyError) R.string.omnijaws_error_api_key_missing else when (locationFix) {
        LocationIssue.SERVICES_DISABLED -> R.string.omnijaws_error_location_services_off
        LocationIssue.PERMISSION_MISSING -> R.string.omnijaws_error_location_permission
        LocationIssue.CUSTOM_LOCATION_MISSING -> R.string.omnijaws_error_custom_location_missing
        LocationIssue.NONE -> when (error) {
            OmniJawsClient.EXTRA_ERROR_NETWORK -> R.string.omnijaws_error_network
            OmniJawsClient.EXTRA_ERROR_LOCATION -> R.string.omnijaws_error_location
            OmniJawsClient.EXTRA_ERROR_DISABLED -> R.string.omnijaws_error_disabled
            else -> R.string.omnijaws_service_unknown
        }
    }

    val subtitleRes = if (showApiKeyError) R.string.omnijaws_error_api_key_missing_summary else when (locationFix) {
        LocationIssue.SERVICES_DISABLED -> R.string.omnijaws_error_location_services_off_summary
        LocationIssue.PERMISSION_MISSING -> R.string.omnijaws_error_location_permission_summary
        LocationIssue.CUSTOM_LOCATION_MISSING -> R.string.omnijaws_error_custom_location_missing_summary
        LocationIssue.NONE -> R.string.omnijaws_dashboard_error_subtitle
    }

    Box(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 32.dp, vertical = 24.dp),
        ) {
            ExpressiveMorphContainer(
                active = false,
                inactivePreset = ExpressiveShapePreset.COOKIE_9,
                activePreset = ExpressiveShapePreset.SOFT_BURST,
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(72.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Cloud,
                    contentDescription = null,
                    modifier = Modifier.size(34.dp),
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(titleRes),
                style = MaterialTheme.typography.titleLargeEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(subtitleRes),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(24.dp))

            when (locationFix) {
                LocationIssue.SERVICES_DISABLED -> {
                    PrimaryActionButton(
                        icon = Icons.Outlined.LocationOn,
                        labelRes = R.string.omnijaws_action_open_location_settings,
                        onClick = onOpenLocationSettings,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
                LocationIssue.PERMISSION_MISSING -> {
                    PrimaryActionButton(
                        icon = Icons.Outlined.MyLocation,
                        labelRes = R.string.omnijaws_action_grant_location_permission,
                        onClick = onRequestLocationPermission,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
                LocationIssue.CUSTOM_LOCATION_MISSING -> {
                    PrimaryActionButton(
                        icon = Icons.Outlined.LocationOn,
                        labelRes = R.string.omnijaws_action_choose_location,
                        onClick = onPickLocation,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
                LocationIssue.NONE -> Unit
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ExpressiveMorphButton(
                    onClick = onRefresh,
                    selected = false,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    leadingIcon = {
                        Icon(
                            Icons.Outlined.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                ) {
                    Text(stringResource(R.string.omnijaws_update_title))
                }

                ExpressiveMorphButton(
                    onClick = onSettingsClick,
                    selected = false,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    leadingIcon = {
                        Icon(
                            Icons.Outlined.Settings,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                ) {
                    Text(stringResource(R.string.omnijaws_settings_title))
                }
            }

            if (isLocationError && locationFix != LocationIssue.CUSTOM_LOCATION_MISSING) {
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(onClick = onPickLocation) {
                    Text(stringResource(R.string.omnijaws_action_pick_location))
                }
            }
        }
    }
}

@Composable
private fun PrimaryActionButton(
    icon: ImageVector,
    @StringRes labelRes: Int,
    onClick: () -> Unit,
) {
    ExpressiveMorphButton(
        onClick = onClick,
        selected = true,
        leadingIcon = {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        },
    ) {
        Text(stringResource(labelRes))
    }
}

@Composable
private fun DrawerContent(
    city: String,
    onSettingsClick: () -> Unit,
    onLocationClick: () -> Unit,
) {
    ModalDrawerSheet(
        drawerContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        windowInsets = WindowInsets.safeDrawing.only(
            WindowInsetsSides.Top + WindowInsetsSides.Bottom + WindowInsetsSides.Start
        ),
    ) {
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = stringResource(R.string.omnijaws_activity_title),
            style = MaterialTheme.typography.headlineSmallEmphasized,
            modifier = Modifier.padding(horizontal = 28.dp, vertical = 16.dp),
        )
        if (city.isNotEmpty()) {
            Text(
                text = city,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 28.dp, vertical = 4.dp),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 28.dp),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
        )
        Spacer(modifier = Modifier.height(8.dp))

        NavigationDrawerItem(
            icon = { Icon(Icons.Outlined.MyLocation, contentDescription = null) },
            label = { Text(stringResource(R.string.omnijaws_weather_custom_location_title)) },
            selected = false,
            onClick = onLocationClick,
            modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
        )
        NavigationDrawerItem(
            icon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
            label = { Text(stringResource(R.string.omnijaws_settings_title)) },
            selected = false,
            onClick = onSettingsClick,
            modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
        )
    }
}

@Composable
private fun WeatherContent(
    weather: OmniJawsClient.WeatherInfo,
    isLoading: Boolean,
    iconPack: String,
    iconTheme: Int,
    getConditionIcon: (Int) -> Drawable?,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val providerName = providerDisplayName(weather.provider)
    val layoutDirection = LocalLayoutDirection.current
    val navPadding = WindowInsets.navigationBars.asPaddingValues()
    val cutoutPadding = WindowInsets.displayCutout.asPaddingValues()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp + cutoutPadding.calculateStartPadding(layoutDirection),
            end = 16.dp + cutoutPadding.calculateEndPadding(layoutDirection),
            top = 8.dp,
            bottom = 24.dp + navPadding.calculateBottomPadding(),
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            WeatherSummaryHeroCard(
                weather = weather,
                isLoading = isLoading,
                iconPack = iconPack,
                iconTheme = iconTheme,
                getConditionIcon = getConditionIcon,
                onRefresh = onRefresh,
            )
        }

        if (!weather.hourlyForecasts.isNullOrEmpty()) {
            item {
                HourlyForecastCard(
                    hourlyForecasts = weather.hourlyForecasts,
                    tempUnits = weather.tempUnits ?: "",
                    iconPack = iconPack,
                    iconTheme = iconTheme,
                    getConditionIcon = getConditionIcon,
                )
            }
        }

        if (!weather.forecasts.isNullOrEmpty()) {
            item {
                DailyForecastCard(
                    forecasts = weather.forecasts,
                    currentTemp = weather.temp,
                    iconPack = iconPack,
                    iconTheme = iconTheme,
                    getConditionIcon = getConditionIcon,
                )
            }
        }

        item {
            DetailCardsGrid(weather = weather)
        }

        if (providerName.isNotBlank()) {
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(
                        R.string.omnijaws_dashboard_provider_attribution,
                        providerName,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun providerDisplayName(providerId: String?): String = when (providerId) {
    "0" -> stringResource(R.string.omnijaws_provider_openweathermap)
    "1" -> stringResource(R.string.omnijaws_provider_metnorway)
    "2" -> stringResource(R.string.omnijaws_provider_pirate_weather)
    "3" -> stringResource(R.string.omnijaws_provider_openmeteo)
    "4" -> stringResource(R.string.omnijaws_provider_visualcrossing)
    else -> providerId ?: ""
}

@Composable
private fun TopBar(
    city: String,
    isRefreshing: Boolean,
    onMenuClick: () -> Unit,
    onRefreshClick: () -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberExpressiveHaptics()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilledTonalIconButton(
            onClick = {
                haptics.performStepTick()
                onMenuClick()
            },
            shape = IconButtonDefaults.smallRoundShape,
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
        ) {
            Icon(
                imageVector = Icons.Outlined.Menu,
                contentDescription = stringResource(R.string.omnijaws_menu_title),
            )
        }

        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (city.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LocationOn,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = city,
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        FilledTonalIconButton(
            onClick = {
                haptics.performConfirm()
                onRefreshClick()
            },
            enabled = !isRefreshing,
            shape = IconButtonDefaults.smallRoundShape,
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
        ) {
            if (isRefreshing) {
                ExpressiveWavyCircularProgress(
                    size = 20.dp,
                    strokeWidth = 2.5.dp,
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = stringResource(R.string.omnijaws_update_title),
                )
            }
        }

        FilledTonalIconButton(
            onClick = {
                haptics.performStepTick()
                onSettingsClick()
            },
            shape = IconButtonDefaults.smallRoundShape,
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
        ) {
            Icon(
                imageVector = Icons.Outlined.Settings,
                contentDescription = stringResource(R.string.omnijaws_settings_title),
            )
        }
    }
}

@Composable
private fun WeatherSummaryHeroCard(
    weather: OmniJawsClient.WeatherInfo,
    isLoading: Boolean,
    iconPack: String,
    iconTheme: Int,
    getConditionIcon: (Int) -> Drawable?,
    onRefresh: () -> Unit,
) {
    val reducedMotion = rememberExpressiveReducedMotion()
    val icon = remember(weather.conditionCode, iconPack, iconTheme) {
        if (weather.conditionCode < 0) null else getConditionIcon(weather.conditionCode)
    }
    val today = remember(weather.forecasts) { weather.forecasts?.firstValidToday() }

    val enterScale = remember { Animatable(if (reducedMotion) 1f else 0.72f) }
    val enterAlpha = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val spatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val effectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

    LaunchedEffect(weather.conditionCode, reducedMotion) {
        if (reducedMotion) {
            enterScale.snapTo(1f)
            enterAlpha.snapTo(1f)
        } else {
            enterScale.snapTo(0.72f)
            enterAlpha.snapTo(0f)
            launch { enterScale.animateTo(1f, spatialSpec) }
            launch { enterAlpha.animateTo(1f, effectsSpec) }
        }
    }

    val heroBrush = Brush.linearGradient(
        colors = listOf(
            MaterialTheme.colorScheme.surfaceContainerLow,
            MaterialTheme.colorScheme.surfaceContainer,
        ),
    )

    val refreshActionLabel = stringResource(R.string.omnijaws_refresh_weather_action)
    val refreshContentDescription = remember(weather.condition, refreshActionLabel) {
        val cond = weather.condition?.takeIf { it.isNotBlank() }
        if (cond != null) "$cond, $refreshActionLabel" else refreshActionLabel
    }

    val fontScale = LocalDensity.current.fontScale
    val stackHero = fontScale >= 1.5f

    val heroBadge: @Composable (Boolean) -> Unit = { compact ->
        val badgeSize = if (compact) 80.dp else 116.dp
        val loaderSize = if (compact) 40.dp else 56.dp
        val iconSize = if (compact) 52.dp else 76.dp
        val fallbackSize = if (compact) 36.dp else 52.dp
        ExpressiveMorphContainer(
            active = !isLoading,
            inactivePreset = ExpressiveShapePreset.SQUIRCLE,
            activePreset = ExpressiveShapePreset.COOKIE_9,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            onClick = onRefresh,
            role = Role.Button,
            modifier = Modifier
                .size(badgeSize)
                .semantics(mergeDescendants = true) {
                    contentDescription = refreshContentDescription
                }
                .graphicsLayer {
                    scaleX = enterScale.value
                    scaleY = enterScale.value
                    alpha = enterAlpha.value
                },
        ) {
            when {
                isLoading -> {
                    ExpressiveMorphLoadingIndicator(
                        size = loaderSize,
                        contained = false,
                    )
                }
                icon != null -> {
                    Image(
                        painter = rememberDrawablePainter(icon),
                        contentDescription = null,
                        modifier = Modifier.size(iconSize),
                    )
                }
                else -> {
                    Icon(
                        imageVector = Icons.Outlined.Cloud,
                        contentDescription = null,
                        modifier = Modifier.size(fallbackSize),
                    )
                }
            }
        }
    }

    val heroTempContent: @Composable (Modifier) -> Unit = { colModifier ->
        Column(modifier = colModifier) {
            Text(
                text = "${weather.temp ?: "--"}${weather.tempUnits ?: ""}",
                style = (if (stackHero) {
                    MaterialTheme.typography.displaySmallEmphasized
                } else {
                    MaterialTheme.typography.displayLargeEmphasized
                }).withTabularNums(),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = weather.condition ?: "",
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (today != null) {
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.ArrowDownward,
                            contentDescription = stringResource(R.string.omnijaws_temperature_low),
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "${today.low}°",
                            style = MaterialTheme.typography.bodyMediumEmphasized.withTabularNums(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.ArrowUpward,
                            contentDescription = stringResource(R.string.omnijaws_temperature_high),
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.error,
                        )
                        Text(
                            text = "${today.high}°",
                            style = MaterialTheme.typography.bodyMediumEmphasized.withTabularNums(),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(PreferenceTokens.CornerRadiusOuter))
            .background(heroBrush)
            .padding(22.dp),
    ) {
        if (stackHero) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                heroBadge(true)
                heroTempContent(Modifier.fillMaxWidth())
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                heroTempContent(Modifier.weight(1f))
                Spacer(modifier = Modifier.width(16.dp))
                heroBadge(false)
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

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

private fun List<OmniJawsClient.DayForecast>.firstValidToday(): OmniJawsClient.DayForecast? {
    val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    val candidate = firstOrNull { it.date == todayKey } ?: firstOrNull()
    if (candidate == null) return null
    if (candidate.date.isNullOrBlank() || candidate.date.equals("NaN", ignoreCase = true)) return null
    val low = candidate.low?.toFloatOrNull()
    val high = candidate.high?.toFloatOrNull()
    if (low == null || high == null || !low.isFinite() || !high.isFinite()) return null
    return candidate
}
