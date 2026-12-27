package io.clawroot.app;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

/** Checks GitHub releases for a newer ClawRoot build. */
public final class Updater {

    public static final String REPO = "Cyrene-Castorice114/ClawRoot";
    public static final String API = "https://api.github.com/repos/" + REPO + "/releases/latest";
    public static final String RELEASES_PAGE = "https://github.com/" + REPO + "/releases";

    public static final class Release {
        public final String tag;
        public final String name;
        public final String body;
        public final String url;
        public final String published;

        Release(String tag, String name, String body, String url, String published) {
            this.tag = tag;
            this.name = name;
            this.body = body;
            this.url = url;
            this.published = published;
        }
    }

    public interface Callback {
        void done(Release release, boolean newer, String error);
    }

    private Updater() {
    }

    public static void check(final String currentVersion, final Callback callback) {
        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(new Runnable() {
            @Override
            public void run() {
                Release release = null;
                String error = null;
                HttpURLConnection conn = null;
                try {
                    conn = (HttpURLConnection) new URL(API).openConnection();
                    conn.setConnectTimeout(8000);
                    conn.setReadTimeout(12000);
                    conn.setRequestProperty("Accept", "application/vnd.github+json");
                    conn.setRequestProperty("User-Agent", "clawroot/" + currentVersion);
                    int code = conn.getResponseCode();
                    if (code == 404) {
                        throw new IllegalStateException("仓库还没有发布版本");
                    }
                    if (code == 403) {
                        throw new IllegalStateException("GitHub 接口限流，请稍后再试");
                    }
                    if (code != 200) {
                        throw new IllegalStateException("HTTP " + code);
                    }
                    BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) {
                        sb.append(line);
                    }
                    reader.close();
                    JSONObject json = new JSONObject(sb.toString());
                    release = new Release(
                            json.optString("tag_name"),
                            json.optString("name"),
                            json.optString("body"),
                            json.optString("html_url", RELEASES_PAGE),
                            json.optString("published_at"));
                } catch (Exception e) {
                    error = e.getMessage() == null ? e.toString() : e.getMessage();
                } finally {
                    if (conn != null) {
                        conn.disconnect();
                    }
                }
                final Release result = release;
                final String err = error;
                final boolean newer = result != null && compare(strip(result.tag), strip(currentVersion)) > 0;
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        callback.done(result, newer, err);
                    }
                });
            }
        }, "clawroot-update").start();
    }

    static String strip(String tag) {
        if (tag == null) {
            return "";
        }
        return tag.toLowerCase().replaceFirst("^v", "").trim();
    }

    static int compare(String a, String b) {
        String[] pa = a.split("[.-]");
        String[] pb = b.split("[.-]");
        int n = Math.max(pa.length, pb.length);
        for (int i = 0; i < n; i++) {
            int x = i < pa.length ? parseNum(pa[i]) : 0;
            int y = i < pb.length ? parseNum(pb[i]) : 0;
            if (x != y) {
                return x > y ? 1 : -1;
            }
        }
        return 0;
    }

    private static int parseNum(String s) {
        try {
            return Integer.parseInt(s.replaceAll("[^0-9]", ""));
        } catch (Exception e) {
            return 0;
        }
    }
}
