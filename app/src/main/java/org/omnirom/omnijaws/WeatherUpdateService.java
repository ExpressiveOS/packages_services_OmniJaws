/*
 *  Copyright (C) 2017 The OmniROM Project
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

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.location.LocationRequest;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.OperationCanceledException;
import android.util.Log;

import androidx.preference.PreferenceManager;

import org.omnirom.omnijaws.widget.WeatherAppWidgetProvider;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

// we dont need an explicit wakelock JobScheduler takes care of that
public class WeatherUpdateService extends JobService {
    private static final String TAG = "WeatherUpdateService";
    private static final boolean DEBUG = false;
    private static final String ACTION_BROADCAST = "org.omnirom.omnijaws.WEATHER_UPDATE";
    private static final String ACTION_ERROR = "org.omnirom.omnijaws.WEATHER_ERROR";
    private static final String PERMISSION_READ_WEATHER = "org.omnirom.omnijaws.READ_WEATHER";

    private static final String EXTRA_ERROR = "error";

    private static final int EXTRA_ERROR_LOCATION = 1;
    private static final int EXTRA_ERROR_DISABLED = 2;

    private static final float LOCATION_ACCURACY_THRESHOLD_METERS = 50000;
    private static final long OUTDATED_LOCATION_THRESHOLD_MILLIS = 60L * 60L * 1000L; // 60 minutes
    private static final long FUSED_TIMEOUT_MS = 10L * 1000L;
    private static final long NETWORK_TIMEOUT_MS = 10L * 1000L;
    private static final long LOCATION_TOTAL_BUDGET_MS = 20L * 1000L;
    private static final int RETRY_DELAY_MS = 5000;
    private static final int RETRY_MAX_NUM = 5;

    private static final String PREF_KEY_DATA_SOURCE = "weather_data_source";
    private static final String SOURCE_CURRENT = "current";
    private static final String SOURCE_CUSTOM_PREFIX = "custom:";

    public static final int PERIODIC_UPDATE_JOB_ID = 0;
    public static final int ONCE_UPDATE_JOB_ID = 1;

    private HandlerThread mHandlerThread;
    private Handler mHandler;
    private volatile CancellationSignal mLocationCancellationSignal;
    private volatile int mActiveJobId = -1;
    private final ConcurrentHashMap<Integer, AtomicBoolean> mCancelledJobs =
            new ConcurrentHashMap<>();
    private static final DateTimeFormatter DAY_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.US);

    @Override
    public boolean onStopJob(JobParameters params) {
        final int jobId = params.getJobId();
        final int stopReason = params.getStopReason();
        if (DEBUG) Log.d(TAG, "onStopJob " + jobId + " reason=" + stopReason);

        AtomicBoolean cancelled = mCancelledJobs.get(jobId);
        if (cancelled != null) {
            cancelled.set(true);
        }
        if (mActiveJobId == jobId) {
            cancelActiveIo();
        }
        if (!Config.isEnabled(this)) {
            return false;
        }
        if (stopReason == JobParameters.STOP_REASON_CANCELLED_BY_APP
                || stopReason == JobParameters.STOP_REASON_TIMEOUT
                || stopReason == JobParameters.STOP_REASON_TIMEOUT_ABANDONED) {
            return false;
        }
        // Periodic jobs naturally run on their next scheduled interval without backoff churn.
        return jobId != PERIODIC_UPDATE_JOB_ID;
    }

    @Override
    public void onNetworkChanged(JobParameters params) {
        if (DEBUG) Log.d(TAG, "onNetworkChanged " + params.getJobId());
    }

    @Override
    public boolean onStartJob(JobParameters params) {
        final int jobId = params.getJobId();
        if (DEBUG) Log.d(TAG, "onStartJob " + jobId);
        final AtomicBoolean cancelled = new AtomicBoolean(false);
        AtomicBoolean previous = mCancelledJobs.put(jobId, cancelled);
        if (previous != null) {
            previous.set(true);
        }
        return updateWeatherFromAlarm(params, cancelled);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        if (DEBUG) Log.d(TAG, "onCreate");
        mHandlerThread = new HandlerThread("WeatherService Thread");
        mHandlerThread.start();
        mHandler = new Handler(mHandlerThread.getLooper());
    }

    @Override
    public void onDestroy() {
        if (DEBUG) Log.d(TAG, "onDestroy");
        for (AtomicBoolean flag : mCancelledJobs.values()) {
            flag.set(true);
        }
        mCancelledJobs.clear();
        cancelActiveIo();
        if (mHandler != null) {
            mHandler.removeCallbacksAndMessages(null);
        }
        if (mHandlerThread != null) {
            mHandlerThread.quitSafely();
        }
        super.onDestroy();
    }

    private void cancelActiveIo() {
        CancellationSignal signal = mLocationCancellationSignal;
        if (signal != null) {
            signal.cancel();
        }
        HandlerThread thread = mHandlerThread;
        if (thread != null) {
            thread.interrupt();
            NetworkUtils.abortConnectionsForThread(thread);
        }
    }

    private boolean updateWeatherFromAlarm(JobParameters params, AtomicBoolean cancelled) {
        Config.setUpdateError(this, false);

        if (!Config.isEnabled(this)) {
            Log.w(TAG, "Service started, but not enabled ... stopping");
            mCancelledJobs.remove(params.getJobId(), cancelled);
            Intent errorIntent = new Intent(ACTION_ERROR);
            errorIntent.putExtra(EXTRA_ERROR, EXTRA_ERROR_DISABLED);
            sendBroadcast(errorIntent, PERMISSION_READ_WEATHER);
            return false;
        }

        Config.clearLastUpdateTime(this);

        Log.d(TAG, "updateWeather");
        updateWeather(params, cancelled);
        return true;
    }

    private static SharedPreferences prefs(Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context);
    }

    private static String currentLocationSource(Context context) {
        return Config.isCustomLocation(context)
                ? SOURCE_CUSTOM_PREFIX + Config.getLocationId(context)
                : SOURCE_CURRENT;
    }

    private static String currentSource(Context context) {
        String provider = prefs(context).getString(Config.PREF_KEY_PROVIDER, "1");
        return "provider=" + provider + ";" + currentLocationSource(context);
    }

    public static boolean isCachedDataForOtherSource(Context context) {
        String stored = prefs(context).getString(PREF_KEY_DATA_SOURCE, null);
        if (stored == null) return false;
        if (!stored.startsWith("provider=")) {
            return !stored.equals(currentLocationSource(context));
        }
        return !stored.equals(currentSource(context));
    }

    public static void ensureDataSourceRecorded(Context context) {
        SharedPreferences prefs = prefs(context);
        String stored = prefs.getString(PREF_KEY_DATA_SOURCE, null);
        if (stored == null) {
            prefs.edit().putString(PREF_KEY_DATA_SOURCE, currentSource(context)).apply();
        } else if (!stored.startsWith("provider=")) {
            String provider = prefs.getString(Config.PREF_KEY_PROVIDER, "1");
            prefs.edit().putString(PREF_KEY_DATA_SOURCE,
                    "provider=" + provider + ";" + stored).apply();
        }
    }

    private boolean doCheckLocationEnabled() {
        LocationManager lm = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        if (lm == null) {
            return false;
        }
        return lm.isLocationEnabled();
    }

    private boolean hasValidatedNetwork() {
        ConnectivityManager cm = getSystemService(ConnectivityManager.class);
        if (cm == null) {
            return false;
        }
        Network active = cm.getActiveNetwork();
        if (active == null) {
            return false;
        }
        NetworkCapabilities caps = cm.getNetworkCapabilities(active);
        return caps != null
                && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
    }

    @SuppressLint("MissingPermission")
    private Location getCurrentLocation(AtomicBoolean cancelled) {
        if (cancelled.get() || Thread.currentThread().isInterrupted()) {
            return null;
        }
        LocationManager lm = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        if (lm == null || !doCheckLocationEnabled()) {
            Log.w(TAG, "location services are OFF on the device");
            return null;
        }

        Location location = getBestLastKnownLocation(lm);
        Log.d(TAG, "getCurrentLocation: best last known = " + describe(location));

        // Use a recent, accurate last-known fix as-is (weather doesn't change
        // meaningfully over an hour / a short distance). Only pay for a coarse/network
        // fresh fix when we have nothing usable.
        boolean needsUpdate = location == null;
        if (location != null) {
            if (location.getAccuracy() > LOCATION_ACCURACY_THRESHOLD_METERS) {
                Log.w(TAG, "Ignoring inaccurate last known location");
                needsUpdate = true;
            } else {
                long delta = System.currentTimeMillis() - location.getTime();
                if (delta > OUTDATED_LOCATION_THRESHOLD_MILLIS) {
                    String formattedTime = DAY_FORMATTER.format(
                            Instant.ofEpochMilli(location.getTime()).atZone(ZoneId.systemDefault()));
                    Log.w(TAG, "Last known location is too old (" + formattedTime + ")");
                    needsUpdate = true;
                }
            }
        }

        Log.d(TAG, "getCurrentLocation: needsFreshFix = " + needsUpdate);

        if (needsUpdate && !cancelled.get() && !Thread.currentThread().isInterrupted()) {
            Location fresh = requestFreshLocation(lm, cancelled);
            if (fresh != null) {
                location = fresh;
            } else if (!cancelled.get()) {
                Log.w(TAG, "Could not obtain a fresh location"
                        + (location != null ? ", falling back to last known" : ""));
                // location stays as the (possibly stale) last known, or null.
            }
        }

        Log.d(TAG, "getCurrentLocation: returning " + describe(location));
        return location;
    }

    private static String describe(Location l) {
        if (l == null) return "null";
        return l.getProvider() + " (" + l.getLatitude() + "," + l.getLongitude()
                + ") acc=" + l.getAccuracy() + "m age="
                + ((System.currentTimeMillis() - l.getTime()) / 1000) + "s";
    }

    @SuppressLint("MissingPermission")
    private Location getBestLastKnownLocation(LocationManager lm) {
        Location best = null;
        List<String> providers = lm.getProviders(true);
        for (String provider : providers) {
            try {
                Location l = lm.getLastKnownLocation(provider);
                if (l == null) {
                    continue;
                }
                if (l.getAccuracy() > LOCATION_ACCURACY_THRESHOLD_METERS) {
                    continue;
                }
                if (best == null || l.getTime() > best.getTime()) {
                    best = l;
                }
            } catch (SecurityException | IllegalArgumentException e) {
                // provider not usable, skip
            }
        }
        return best;
    }

    private Location requestFreshLocation(LocationManager lm, AtomicBoolean cancelled) {
        final long deadline = System.currentTimeMillis() + LOCATION_TOTAL_BUDGET_MS;
        // Never invoke cold GNSS/GPS for city-level background weather polls.
        final String[] candidates = {
                LocationManager.FUSED_PROVIDER,
                LocationManager.NETWORK_PROVIDER
        };
        final long[] timeouts = { FUSED_TIMEOUT_MS, NETWORK_TIMEOUT_MS };

        boolean triedAny = false;
        for (int i = 0; i < candidates.length; i++) {
            if (cancelled.get() || Thread.currentThread().isInterrupted()) {
                return null;
            }
            String provider = candidates[i];
            if (!isProviderUsable(lm, provider)) {
                Log.d(TAG, "Provider '" + provider + "' not available or disabled, skipping");
                continue;
            }
            long remaining = deadline - System.currentTimeMillis();
            if (remaining <= 0) {
                Log.w(TAG, "Location budget used up before trying '" + provider + "'");
                break;
            }
            triedAny = true;
            Location fix = requestCurrentLocationBlocking(
                    lm, provider, Math.min(timeouts[i], remaining), cancelled);
            if (fix != null && fix.getAccuracy() <= LOCATION_ACCURACY_THRESHOLD_METERS) {
                return fix;
            }
        }

        if (!triedAny) {
            Log.e(TAG, "No usable low-power location provider (fused/network). Check that the ROM "
                    + "binds a network location provider (config_locationProviderPackageNames).");
        }
        return null;
    }

    private static boolean isProviderUsable(LocationManager lm, String provider) {
        try {
            return lm.hasProvider(provider) && lm.isProviderEnabled(provider);
        } catch (IllegalArgumentException | SecurityException e) {
            return false;
        }
    }

    @SuppressLint("MissingPermission")
    private Location requestCurrentLocationBlocking(
            LocationManager lm, String provider, long timeoutMs, AtomicBoolean cancelled) {
        Log.d(TAG, "Requesting fresh location from '" + provider + "' (timeout " + timeoutMs + " ms)");

        final CountDownLatch latch = new CountDownLatch(1);
        final Location[] result = new Location[1];
        final CancellationSignal cancel = new CancellationSignal();
        cancel.setOnCancelListener(latch::countDown);
        mLocationCancellationSignal = cancel;

        if (cancelled.get() || Thread.currentThread().isInterrupted()) {
            mLocationCancellationSignal = null;
            return null;
        }

        final LocationRequest request = new LocationRequest.Builder(0)
                .setQuality(LocationRequest.QUALITY_LOW_POWER)
                .setDurationMillis(Math.max(1L, timeoutMs))
                .build();

        try {
            lm.getCurrentLocation(provider, request, cancel, getMainExecutor(), location -> {
                if (DEBUG) Log.d(TAG, "getCurrentLocation callback: " + describe(location));
                result[0] = location;
                latch.countDown();
            });
        } catch (SecurityException | IllegalArgumentException | OperationCanceledException e) {
            Log.e(TAG, "getCurrentLocation failed for '" + provider + "'", e);
            mLocationCancellationSignal = null;
            return null;
        }

        try {
            if (!latch.await(timeoutMs, TimeUnit.MILLISECONDS)) {
                Log.w(TAG, "Timed out after " + timeoutMs + " ms waiting for a fix from '"
                        + provider + "'");
                cancel.cancel();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            cancel.cancel();
        } finally {
            mLocationCancellationSignal = null;
        }
        if (result[0] == null && !cancelled.get()) {
            Log.w(TAG, "No fix from '" + provider + "'");
        }
        return result[0];
    }

    public static void scheduleUpdatePeriodic(Context context) {
        cancelUpdatePeriodic(context);
        if (!Config.isEnabled(context)) {
            return;
        }

        if (DEBUG) Log.d(TAG, "scheduleUpdatePeriodic");
        final long interval = TimeUnit.HOURS.toMillis(Config.getUpdateInterval(context));
        final long due = System.currentTimeMillis() + interval;

        if (DEBUG) Log.d(TAG, "Scheduling next update at " + new Date(due));

        ComponentName component = new ComponentName(context, WeatherUpdateService.class);
        JobInfo job = new JobInfo.Builder(PERIODIC_UPDATE_JOB_ID, component)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(interval)
                .build();
        JobScheduler jobScheduler = (JobScheduler) context.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (jobScheduler != null) {
            jobScheduler.schedule(job);
        }
    }

    public static void scheduleUpdateNow(Context context) {
        if (!Config.isEnabled(context)) {
            return;
        }
        if (DEBUG) Log.d(TAG, "scheduleUpdateNow");

        ComponentName component = new ComponentName(context, WeatherUpdateService.class);
        JobScheduler jobScheduler = (JobScheduler) context.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (jobScheduler == null) {
            return;
        }

        JobInfo expedited = new JobInfo.Builder(ONCE_UPDATE_JOB_ID, component)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setExpedited(true)
                .build();

        int result = jobScheduler.schedule(expedited);
        if (result != JobScheduler.RESULT_SUCCESS) {
            if (DEBUG) Log.d(TAG, "expedited schedule failed, using normal job");
            JobInfo normal = new JobInfo.Builder(ONCE_UPDATE_JOB_ID, component)
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .build();
            jobScheduler.schedule(normal);
        }
    }

    private static void cancelUpdate(Context context) {
        if (DEBUG) Log.d(TAG, "cancelUpdate");
        JobScheduler jobScheduler = (JobScheduler) context.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (jobScheduler != null) {
            jobScheduler.cancel(PERIODIC_UPDATE_JOB_ID);
        }
    }

    public static void cancelUpdatePeriodic(Context context) {
        cancelUpdate(context);
    }

    public static void cancelAllUpdate(Context context) {
        JobScheduler jobScheduler = (JobScheduler) context.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (jobScheduler != null) {
            jobScheduler.cancelAll();
        }
    }

    public static void disabledCall(Context context) {
        Intent errorIntent = new Intent(ACTION_ERROR);
        errorIntent.putExtra(EXTRA_ERROR, EXTRA_ERROR_DISABLED);
        context.sendBroadcast(errorIntent, PERMISSION_READ_WEATHER);
    }

    public static void notifyWeatherChanged(Context context) {
        if (!Config.isEnabled(context)) {
            return;
        }
        Intent updateIntent = new Intent(ACTION_BROADCAST);
        context.sendBroadcast(updateIntent, PERMISSION_READ_WEATHER);
    }

    private void updateWeather(final JobParameters params, final AtomicBoolean cancelled) {
        final int jobId = params != null ? params.getJobId() : -1;
        mHandler.post(new Runnable() {
            @Override
            public void run() {
                // Clear any stale interrupt flag left by a previously stopped job on this HandlerThread.
                Thread.interrupted();
                mActiveJobId = jobId;

                final Context ctx = WeatherUpdateService.this;
                final String source = currentSource(ctx);
                WeatherInfo w = null;
                boolean locationError = false;
                try {
                    if (cancelled.get()) {
                        return;
                    }
                    if (!Config.isEnabled(ctx)) {
                        cancelled.set(true);
                        if (params != null) {
                            jobFinished(params, false);
                        }
                        return;
                    }

                    if (!hasValidatedNetwork()) {
                        Log.w(TAG, "No validated network available; skipping location and weather fetch");
                        return;
                    }

                    final boolean isCustomLocation = Config.isCustomLocation(ctx);
                    final boolean metric = Config.isMetric(ctx);
                    Location resolvedLocation = null;
                    String customLocationId = null;

                    // Resolve location ONCE before entering the HTTP retry loop.
                    if (!isCustomLocation) {
                        if (!checkPermissions()) {
                            Log.w(TAG, "no location permission granted (FINE="
                                    + (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED)
                                    + " COARSE="
                                    + (checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED)
                                    + ")");
                            locationError = true;
                        } else {
                            resolvedLocation = getCurrentLocation(cancelled);
                            if (cancelled.get() || Thread.currentThread().isInterrupted()) {
                                return;
                            }
                            if (resolvedLocation == null) {
                                Log.w(TAG, "no location available (background location granted="
                                        + (checkSelfPermission(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                                                == PackageManager.PERMISSION_GRANTED) + ")");
                                locationError = true;
                            }
                        }
                    } else {
                        customLocationId = Config.getLocationId(ctx);
                        if (customLocationId == null) {
                            Log.w(TAG, "no valid custom location");
                            locationError = true;
                        }
                    }

                    if (locationError || cancelled.get() || Thread.currentThread().isInterrupted()) {
                        return;
                    }

                    AbstractWeatherProvider provider = Config.getProvider(ctx);
                    int i = 0;
                    // retry max RETRY_MAX_NUM times
                    while (i < RETRY_MAX_NUM
                            && !cancelled.get()
                            && !Thread.currentThread().isInterrupted()) {
                        if (!isCustomLocation) {
                            w = provider.getLocationWeather(resolvedLocation, metric);
                        } else {
                            w = provider.getCustomWeather(customLocationId, metric);
                        }
                        if (cancelled.get() || Thread.currentThread().isInterrupted()) {
                            break;
                        }
                        if (w != null) {
                            Config.setWeatherData(ctx, w);
                            prefs(ctx).edit().putString(PREF_KEY_DATA_SOURCE, source).apply();
                            WeatherContentProvider.updateCachedWeatherInfo(ctx);
                            WeatherAppWidgetProvider.updateAllWidgets(ctx);
                            break;
                        } else {
                            if (!provider.shouldRetry() || i + 1 >= RETRY_MAX_NUM) {
                                break;
                            } else {
                                Log.w(TAG, "retry count =" + i);
                                try {
                                    Thread.sleep(RETRY_DELAY_MS);
                                } catch (InterruptedException e) {
                                    Thread.currentThread().interrupt();
                                    break;
                                }
                            }
                        }
                        i++;
                    }
                } finally {
                    mActiveJobId = -1;
                    if (jobId != -1) {
                        mCancelledJobs.remove(jobId, cancelled);
                    }
                    // Clear interrupt flag before returning to HandlerThread Looper.
                    Thread.interrupted();

                    if (!cancelled.get()) {
                        if (w == null) {
                            Config.setUpdateError(ctx, true);
                            if (isCachedDataForOtherSource(ctx)) {
                                Log.d(TAG, "clearing weather data of previous provider/location");
                                Config.clearWeatherData(ctx);
                                prefs(ctx).edit().remove(PREF_KEY_DATA_SOURCE).apply();
                            }
                            WeatherContentProvider.updateCachedWeatherInfo(ctx);
                            WeatherAppWidgetProvider.updateAllWidgets(ctx);
                            if (locationError) {
                                Intent errorIntent = new Intent(ACTION_ERROR);
                                errorIntent.putExtra(EXTRA_ERROR, EXTRA_ERROR_LOCATION);
                                sendBroadcast(errorIntent, PERMISSION_READ_WEATHER);
                            }
                        }
                        // send broadcast that something has changed
                        Intent updateIntent = new Intent(ACTION_BROADCAST);
                        sendBroadcast(updateIntent, PERMISSION_READ_WEATHER);
                        if (params != null) {
                            jobFinished(params, false);
                        }
                    }
                }
            }
        });
    }

    private boolean checkPermissions() {
        return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }
}
