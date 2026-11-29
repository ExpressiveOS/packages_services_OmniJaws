/*
 *  Copyright (C) 2015 The OmniROM Project
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 2 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 *
 */
package org.omnirom.omnijaws;

import android.content.Context;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.text.TextUtils;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

public abstract class AbstractWeatherProvider {
    private static final String TAG = "AbstractWeatherProvider";
    private static final boolean DEBUG = false;
    protected Context mContext;
    private static final DateTimeFormatter DAY_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US);
    private static final String URL_LOCALITY =
            "https://secure.geonames.org/extendedFindNearbyJSON?lat=%f&lng=%f&lang=%s&username=omnijaws";
    protected static final String PART_COORDINATES =
            "lat=%f&lon=%f";

    public AbstractWeatherProvider(Context context) {
        mContext = context;
    }

    protected String retrieve(String url) {
        return NetworkUtils.downloadUrlMemoryAsString(url);
    }

    public abstract WeatherInfo getCustomWeather(String id, boolean metric);

    public abstract WeatherInfo getLocationWeather(Location location, boolean metric);

    public abstract boolean shouldRetry();

    protected void log(String tag, String msg) {
        if (DEBUG) Log.d("WeatherService:" + tag, msg);
    }

    protected static double[] parseCoordinates(String coordinate) {
        if (TextUtils.isEmpty(coordinate)) {
            return null;
        }
        int latStart = coordinate.indexOf("lat=");
        int lonStart = coordinate.indexOf("lon=");
        if (latStart == -1 || lonStart == -1) {
            return null;
        }
        latStart += 4;
        int latEnd = coordinate.indexOf('&', latStart);
        if (latEnd == -1) {
            latEnd = coordinate.length();
        }
        lonStart += 4;
        int lonEnd = coordinate.indexOf('&', lonStart);
        if (lonEnd == -1) {
            lonEnd = coordinate.length();
        }
        if (latStart >= latEnd || lonStart >= lonEnd) {
            return null;
        }
        try {
            double latitude = Double.parseDouble(coordinate.substring(latStart, latEnd));
            double longitude = Double.parseDouble(coordinate.substring(lonStart, lonEnd));
            if (!Double.isFinite(latitude) || !Double.isFinite(longitude)) {
                return null;
            }
            return new double[] { latitude, longitude };
        } catch (NumberFormatException e) {
            Log.w(TAG, "Malformed coordinate string: " + coordinate, e);
            return null;
        }
    }

    private String getCoordinatesLocalityWithGoogle(double latitude, double longitude) {
        Geocoder geocoder = new Geocoder(mContext.getApplicationContext(), Locale.getDefault());
        try {
            List<Address> listAddresses = geocoder.getFromLocation(latitude, longitude, 1);
            if (listAddresses != null && !listAddresses.isEmpty()) {
                Address a = listAddresses.get(0);
                return TextUtils.isEmpty(a.getLocality()) ? a.getAdminArea() : a.getLocality();
            }
        } catch (IOException | IllegalArgumentException e) {
            Log.w(TAG, "Geocoder lookup failed", e);
        }
        return null;
    }

    protected String getCoordinatesLocality(String coordinate) {
        double[] coords = parseCoordinates(coordinate);
        if (coords == null) {
            Log.w(TAG, "Invalid coordinate string for locality lookup: " + coordinate);
            return null;
        }
        final double latitude = coords[0];
        final double longitude = coords[1];

        String cityGoogle = getCoordinatesLocalityWithGoogle(latitude, longitude);
        if (!TextUtils.isEmpty(cityGoogle)) {
            return cityGoogle;
        }
        Log.d(TAG, "getCoordinatesLocality " + latitude + " " + longitude);

        String lang = Locale.getDefault().getLanguage().replaceFirst("_", "-");
        String url = String.format(Locale.US, URL_LOCALITY, latitude, longitude, lang);
        String response = retrieve(url);
        if (response == null) {
            return null;
        }
        log(TAG, "URL = " + url + " returning a response of " + response);

        try {
            JSONObject jsonResults = new JSONObject(response);
            if (jsonResults.has("address")) {
                JSONObject address = jsonResults.getJSONObject("address");
                String city = address.optString("placename", "");
                String area = address.optString("adminName2", "");
                if (!TextUtils.isEmpty(city)) {
                    return city;
                }
                if (!TextUtils.isEmpty(area)) {
                    return area;
                }
            } else if (jsonResults.has("geonames")) {
                JSONArray jsonResultsArray = jsonResults.getJSONArray("geonames");
                int count = jsonResultsArray.length();

                for (int i = count - 1; i >= 0; i--) {
                    JSONObject geoname = jsonResultsArray.getJSONObject(i);
                    String fcode = geoname.optString("fcode", "");
                    String name = geoname.optString("name", "");
                    if (TextUtils.isEmpty(name)) {
                        continue;
                    }
                    if (fcode.equals("ADM3")) {
                        return name;
                    }
                    if (fcode.equals("ADM2")) {
                        return name;
                    }
                    if (fcode.equals("ADM1")) {
                        return name;
                    }
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "Received malformed location data (coordinate=" + coordinate + ")", e);
        }
        return null;
    }

    protected String getWeatherDataLocality(String coordinates) {
        String city;
        if (Config.isCustomLocation(mContext)) {
            city = Config.getLocationName(mContext);
            if (TextUtils.isEmpty(city)) {
                city = getCoordinatesLocality(coordinates);
            }
        } else {
            city = getCoordinatesLocality(coordinates);
        }
        if (TextUtils.isEmpty(city)) {
            city = mContext.getResources().getString(R.string.omnijaws_city_unknown);
        }
        log(TAG, "getWeatherDataLocality = " + city);
        return city;
    }

    protected String getDay(int i) {
        return LocalDate.now().plusDays(i).format(DAY_FORMATTER);
    }
}
