/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */
@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package org.omnirom.omnijaws.widget

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.android.axion.compose.expressive.ExpressiveMorphButton
import com.android.axion.compose.preferences.ClickablePreference
import com.android.axion.compose.preferences.ListPreference
import com.android.axion.compose.preferences.PreferenceGroup
import com.android.axion.compose.scaffold.AxionScaffold
import org.omnirom.omnijaws.R

@Composable
fun WeatherAppWidgetConfigureScreen(
    state: WidgetConfigureUiState,
    onColorThemeChanged: (String) -> Unit,
    onBgTransparencyChanged: (String) -> Unit,
    onIconThemeChanged: (String) -> Unit,
    onOpenWeatherSettings: () -> Unit,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
) {
    val layoutDirection = LocalLayoutDirection.current

    AxionScaffold(
        title = stringResource(R.string.omnijaws_weather_widget),
        onBackClick = onCancel,
        containerColor = MaterialTheme.colorScheme.surface,
    ) { padding ->
        val colorValues = stringArrayResource(R.array.color_theme_values)
        val colorEntries = stringArrayResource(R.array.color_theme_entries)
        val bgValues = stringArrayResource(R.array.bg_transparency_values)
        val bgEntries = stringArrayResource(R.array.bg_transparency_entries)
        val iconValues = stringArrayResource(R.array.widget_icon_theme_values)
        val iconEntries = stringArrayResource(R.array.widget_icon_theme_entries)

        val colorOptions = remember(colorValues, colorEntries) { colorValues.zip(colorEntries) }
        val bgOptions = remember(bgValues, bgEntries) { bgValues.zip(bgEntries) }
        val iconOptions = remember(iconValues, iconEntries) { iconValues.zip(iconEntries) }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = padding.calculateStartPadding(layoutDirection) + 16.dp,
                end = padding.calculateEndPadding(layoutDirection) + 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                PreferenceGroup(title = stringResource(R.string.omnijaws_category_appearance)) {
                    item {
                        ListPreference(
                            title = stringResource(R.string.omnijaws_color_theme_title),
                            summary = labelFor(colorOptions, state.colorTheme),
                            options = colorOptions,
                            value = state.colorTheme,
                            onValueChange = onColorThemeChanged,
                        )
                    }
                    item {
                        ListPreference(
                            title = stringResource(R.string.omnijaws_bg_transparency_title),
                            summary = labelFor(bgOptions, state.bgTransparency),
                            options = bgOptions,
                            value = state.bgTransparency,
                            onValueChange = onBgTransparencyChanged,
                        )
                    }
                    if (state.showIconTheme) {
                        item {
                            ListPreference(
                                title = stringResource(R.string.omnijaws_icon_theme_title),
                                summary = labelFor(iconOptions, state.iconTheme),
                                options = iconOptions,
                                value = state.iconTheme,
                                onValueChange = onIconThemeChanged,
                            )
                        }
                    }
                }
            }

            item {
                PreferenceGroup {
                    item {
                        ClickablePreference(
                            title = stringResource(R.string.omnijaws_weather_config_title),
                            icon = Icons.Outlined.Tune,
                            onClick = onOpenWeatherSettings,
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = onCancel,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text(
                            text = stringResource(android.R.string.cancel),
                            style = MaterialTheme.typography.labelLargeEmphasized,
                        )
                    }
                    ExpressiveMorphButton(
                        onClick = onConfirm,
                        selected = true,
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                    ) {
                        Text(stringResource(android.R.string.ok))
                    }
                }
            }
        }
    }
}

private fun labelFor(options: List<Pair<String, String>>, value: String): String? =
    options.firstOrNull { it.first == value }?.second
