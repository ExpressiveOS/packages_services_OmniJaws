/*
 *  Copyright (C) 2018 The OmniROM Project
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

import android.util.Log;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

public class NetworkUtils {
    private static final boolean DEBUG = false;
    private static final String TAG = "WeatherService::NetworkUtils";

    private static final int HTTP_READ_TIMEOUT = 15000;
    private static final int HTTP_CONNECTION_TIMEOUT = 15000;
    private static final int IO_BUFFER_SIZE = 8192;
    private static final int MAX_RESPONSE_BYTES = 2 * 1024 * 1024; // 2 MiB

    private static final ConcurrentHashMap<Thread, HttpURLConnection> sActiveConnections =
            new ConcurrentHashMap<>();

    private static final ExecutorService sAbortExecutor = new ThreadPoolExecutor(
            0, 2, 5L, TimeUnit.SECONDS, new LinkedBlockingQueue<>(), r -> {
                Thread t = new Thread(r, "OmniJaws-NetAbort");
                t.setDaemon(true);
                return t;
            });

    public static void abortConnectionsForThread(Thread thread) {
        if (thread == null) {
            return;
        }
        final HttpURLConnection conn = sActiveConnections.remove(thread);
        if (conn != null) {
            sAbortExecutor.execute(() -> safeDisconnect(conn));
        }
    }

    private static void safeDisconnect(HttpURLConnection conn) {
        if (conn == null) {
            return;
        }
        try {
            InputStream err = conn.getErrorStream();
            if (err != null) {
                err.close();
            }
        } catch (IOException ignored) {
        }
        try {
            conn.disconnect();
        } catch (Exception ignored) {
        }
    }

    public static HttpURLConnection setupHttpRequest(String urlStr) {
        final Thread currentThread = Thread.currentThread();
        if (currentThread.isInterrupted()) {
            return null;
        }
        HttpURLConnection urlConnection = null;
        try {
            URL url = new URL(urlStr);
            urlConnection = (HttpURLConnection) url.openConnection();
            urlConnection.setConnectTimeout(HTTP_CONNECTION_TIMEOUT);
            urlConnection.setReadTimeout(HTTP_READ_TIMEOUT);
            urlConnection.setRequestMethod("GET");
            urlConnection.setDoInput(true);
            urlConnection.addRequestProperty("User-Agent", "OmniJawsApp/1.0");
            sActiveConnections.put(currentThread, urlConnection);
            if (currentThread.isInterrupted()) {
                sActiveConnections.remove(currentThread, urlConnection);
                safeDisconnect(urlConnection);
                return null;
            }
            urlConnection.connect();
            int code = urlConnection.getResponseCode();
            if (code != HttpURLConnection.HTTP_OK) {
                Log.w(TAG, "response:" + code);
                sActiveConnections.remove(currentThread, urlConnection);
                safeDisconnect(urlConnection);
                return null;
            }
            return urlConnection;
        } catch (Exception e) {
            if (!currentThread.isInterrupted()) {
                Log.e(TAG, "Failed to connect to server", e);
            }
            if (urlConnection != null) {
                sActiveConnections.remove(currentThread, urlConnection);
                safeDisconnect(urlConnection);
            }
            return null;
        }
    }

    public static String downloadUrlMemoryAsString(String url) {
        if (DEBUG) Log.d(TAG, "download: " + url);
        final Thread currentThread = Thread.currentThread();
        if (currentThread.isInterrupted()) {
            return null;
        }

        HttpURLConnection urlConnection = null;
        try {
            urlConnection = setupHttpRequest(url);
            if (urlConnection == null) {
                return null;
            }

            try (InputStream is = new BufferedInputStream(
                    urlConnection.getInputStream(), IO_BUFFER_SIZE);
                 ByteArrayOutputStream byteArray = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[IO_BUFFER_SIZE];
                int bytesRead;
                int totalBytes = 0;

                while ((bytesRead = is.read(buffer)) != -1) {
                    if (currentThread.isInterrupted()) {
                        return null;
                    }
                    totalBytes += bytesRead;
                    if (totalBytes > MAX_RESPONSE_BYTES) {
                        Log.w(TAG, "Response exceeded max size (" + MAX_RESPONSE_BYTES + " bytes)");
                        return null;
                    }
                    byteArray.write(buffer, 0, bytesRead);
                }

                return new String(byteArray.toByteArray(), StandardCharsets.UTF_8);
            }
        } catch (Exception e) {
            if (!currentThread.isInterrupted()) {
                Log.e(TAG, "Download failed", e);
            }
            return null;
        } finally {
            if (urlConnection != null) {
                sActiveConnections.remove(currentThread, urlConnection);
                safeDisconnect(urlConnection);
            }
        }
    }
}
