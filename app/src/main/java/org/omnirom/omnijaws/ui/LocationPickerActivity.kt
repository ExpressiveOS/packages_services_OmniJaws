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

package org.omnirom.omnijaws.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.TextUtils
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.android.axion.compose.expressive.ExpressiveMorphContainer
import com.android.axion.compose.expressive.ExpressiveMorphLoadingIndicator
import com.android.axion.compose.expressive.ExpressiveShapePreset
import com.android.axion.compose.expressive.ExpressiveWavyCircularProgress
import com.android.axion.compose.expressive.rememberExpressiveHaptics
import com.android.axion.compose.preferences.ClickablePreference
import com.android.axion.compose.preferences.PreferenceGroup
import com.android.axion.compose.scaffold.AxionScaffold
import com.android.axion.compose.theme.AxionTheme
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.omnirom.omnijaws.NetworkUtils
import org.omnirom.omnijaws.R

class LocationPickerActivity : ComponentActivity() {

    companion object {
        const val DATA_LOCATION_NAME = "location_name"
        const val DATA_LOCATION_LAT = "location_lat"
        const val DATA_LOCATION_LON = "location_lon"
        internal const val URL_PLACES =
            "https://secure.geonames.org/searchJSON?name_startsWith=%s&lang=%s&username=omnijaws&maxRows=20"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AxionTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.surface,
                ) {
                    LocationPickerScreen(
                        onBack = { finish() },
                        onLocationSelected = { name, lat, lon ->
                            val intent = Intent().apply {
                                putExtra(DATA_LOCATION_NAME, name)
                                putExtra(DATA_LOCATION_LAT, lat)
                                putExtra(DATA_LOCATION_LON, lon)
                            }
                            setResult(Activity.RESULT_OK, intent)
                            finish()
                        },
                    )
                }
            }
        }
    }
}

internal data class GeoLocationItem(
    val city: String,
    val cityExt: String,
    val lat: Double,
    val lon: Double,
)

@Composable
private fun LocationPickerScreen(
    onBack: () -> Unit,
    onLocationSelected: (name: String, lat: Double, lon: Double) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    val results = remember { mutableStateListOf<GeoLocationItem>() }
    val scope = rememberCoroutineScope()
    var searchJob by remember { mutableStateOf<Job?>(null) }
    val focusRequester = remember { FocusRequester() }
    val haptics = rememberExpressiveHaptics()

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    AxionScaffold(
        title = stringResource(R.string.omnijaws_location_browse_activity_title),
        onBackClick = onBack,
        containerColor = MaterialTheme.colorScheme.surface,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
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
                            onValueChange = { newQuery ->
                                query = newQuery
                                searchJob?.cancel()
                                if (newQuery.isBlank()) {
                                    results.clear()
                                    isSearching = false
                                } else {
                                    isSearching = true
                                    searchJob = scope.launch {
                                        delay(450)
                                        val found = searchGeoNamesLocations(newQuery)
                                        results.clear()
                                        results.addAll(found)
                                        isSearching = false
                                    }
                                }
                            },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester),
                        )
                    }
                    if (isSearching) {
                        ExpressiveWavyCircularProgress(
                            size = 20.dp,
                            strokeWidth = 2.5.dp,
                        )
                    } else if (query.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                haptics.performStepTick()
                                query = ""
                                results.clear()
                                searchJob?.cancel()
                                isSearching = false
                            },
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            if (isSearching && results.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    ExpressiveMorphLoadingIndicator(
                        size = 48.dp,
                        contained = true,
                    )
                }
            } else if (results.isNotEmpty()) {
                PreferenceGroup(title = stringResource(R.string.omnijaws_weather_custom_location_title)) {
                    results.forEach { location ->
                        item {
                            ClickablePreference(
                                title = location.city,
                                summary = location.cityExt,
                                icon = Icons.Outlined.LocationOn,
                                onClick = {
                                    haptics.performConfirm()
                                    onLocationSelected(location.city, location.lat, location.lon)
                                },
                            )
                        }
                    }
                }
            } else if (query.isBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        ExpressiveMorphContainer(
                            active = false,
                            inactivePreset = ExpressiveShapePreset.COOKIE_9,
                            activePreset = ExpressiveShapePreset.SOFT_BURST,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(64.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LocationOn,
                                contentDescription = null,
                                modifier = Modifier.size(30.dp),
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = stringResource(R.string.omnijaws_location_query_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

internal suspend fun searchGeoNamesLocations(
    input: String,
    maxResults: Int = 6,
): List<GeoLocationItem> = withContext(Dispatchers.IO) {
    val results = mutableListOf<GeoLocationItem>()
    try {
        val lang = Locale.getDefault().language.replaceFirst("_", "-")
        val url = String.format(
            LocationPickerActivity.URL_PLACES,
            Uri.encode(input.trim()),
            lang,
        )
        val response = NetworkUtils.downloadUrlMemoryAsString(url) ?: return@withContext results
        val jsonResults = JSONObject(response).getJSONArray("geonames")
        val seen = mutableSetOf<String>()

        for (i in 0 until jsonResults.length()) {
            val result = jsonResults.getJSONObject(i)
            val population = if (result.has("population")) result.getInt("population") else 0
            if (population == 0) continue

            val city = result.getString("name")
            val country = result.getString("countryName")
            val countryId = result.getString("countryId")
            val adminName = if (result.has("adminName1")) result.getString("adminName1") else ""
            val cityExt = (if (TextUtils.isEmpty(adminName)) "" else "$adminName, ") + country
            val lat = result.getDouble("lat")
            val lon = result.getDouble("lng")
            val id = "$city,$countryId"

            if (id !in seen) {
                seen.add(id)
                results.add(GeoLocationItem(city, cityExt, lat, lon))
                if (results.size >= maxResults) break
            }
        }
    } catch (e: Exception) {
        Log.e("LocationPicker", "Search failed for: $input", e)
    }
    results
}
