package io.clawroot.app;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Thin HTTP client for the engine's local API. All callbacks are delivered on the main thread.
 */
public final class Api {

    private static final String TAG = "clawroot-api";

    public interface Callback {
        void onResult(JSONObject result, String error);
    }

    private final String base;
    private final String token;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService pool = Executors.newFixedThreadPool(3);

    public Api(int port, String token) {
        this.base = "http://127.0.0.1:" + port;
        this.token = token;
    }

    public String token() {
        return token;
    }

    public int port() {
        return Integer.parseInt(base.substring(base.lastIndexOf(':') + 1));
    }

    public void get(String path, Callback callback) {
        request("GET", path, null, callback);
    }

    public void post(String path, JSONObject body, Callback callback) {
        request("POST", path, body, callback);
    }

    public void delete(String path, Callback callback) {
        request("DELETE", path, null, callback);
    }

    /** POST with a longer read timeout for long-running container operations. */
    public void postLong(String path, JSONObject body, Callback callback) {
        request("POST", path, body, 900000, callback);
    }

    public void request(final String method, final String path, final JSONObject body, final Callback callback) {
        request(method, path, body, 20000, callback);
    }

    public void request(final String method, final String path, final JSONObject body,
                        final int readTimeoutMs, final Callback callback) {
        pool.execute(new Runnable() {
            @Override
            public void run() {
                JSONObject result = null;
                String error = null;
                try {
                    result = callSync(method, path, body, readTimeoutMs);
                } catch (Exception e) {
                    error = e.getMessage() == null ? e.toString() : e.getMessage();
                }
                final JSONObject finalResult = result;
                final String finalError = error;
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        if (callback != null) {
                            callback.onResult(finalResult, finalError);
                        }
                    }
                });
            }
        });
    }

    public JSONObject callSync(String method, String path, JSONObject body) throws IOException {
        return callSync(method, path, body, 20000);
    }

    public JSONObject callSync(String method, String path, JSONObject body, int readTimeoutMs) throws IOException {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(base + path).openConnection();
            conn.setRequestMethod(method);
            conn.setConnectTimeout(4000);
            conn.setReadTimeout(readTimeoutMs);
            conn.setRequestProperty("Accept", "application/json");
            if (token != null && !token.isEmpty()) {
                conn.setRequestProperty("X-ClawRoot-Token", token);
            }
            if (body != null) {
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);
                conn.setFixedLengthStreamingMode(payload.length);
                OutputStream out = conn.getOutputStream();
                try {
                    out.write(payload);
                } finally {
                    out.close();
                }
            }
            int code = conn.getResponseCode();
            InputStream stream = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
            String text = readText(stream);
            StringBuilder message = new StringBuilder();
            if (code >= 400) {
                String detail = "";
                try {
                    JSONObject parsed = new JSONObject(text);
                    detail = parsed.optString("error", "");
                } catch (Exception ignored) {
                }
                if (code == 401) {
                    throw new IOException("令牌无效，请重启应用");
                }
                throw new IOException(detail.isEmpty() ? "HTTP " + code : detail);
            }
            if (text == null || text.trim().isEmpty()) {
                return new JSONObject();
            }
            try {
                return new JSONObject(text);
            } catch (Exception e) {
                throw new IOException("响应不是有效 JSON: " + text.substring(0, Math.min(120, text.length())));
            }
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private static String readText(InputStream stream) throws IOException {
        if (stream == null) {
            return "";
        }
        BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) {
            sb.append(line).append('\n');
        }
        reader.close();
        return sb.toString();
    }

    public void shutdown() {
        pool.shutdownNow();
    }

    public static byte[] bytesOf(InputStream stream) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] chunk = new byte[8192];
        int n;
        while ((n = stream.read(chunk)) > 0) {
            buffer.write(chunk, 0, n);
        }
        return buffer.toByteArray();
    }
}
