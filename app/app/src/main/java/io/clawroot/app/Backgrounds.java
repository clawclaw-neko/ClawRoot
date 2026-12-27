package io.clawroot.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Home screen backdrop.
 *
 * <p>There is no bundled wallpaper: the home screen ships with a plain dark
 * gradient. A wallpaper can be picked from the gallery or pulled from one of the
 * wallpaper APIs, and it lives in the app's private files directory.</p>
 */
public final class Backgrounds {

    public static final String[] API_PRESETS = {
            "https://www.loliapi.com/acg/pe",
            "https://api.btstu.cn/sjbz/api.php?format=images",
            "https://www.loliapi.com/bg/pe",
            "https://api.lolicon.app/setu/v2?r18=0&size=regular",
    };

    private static final String FILE_NAME = "bg_custom.jpg";
    private static final Object LOCK = new Object();
    private static Bitmap cached;

    public interface Callback {
        void done(boolean ok, String message);
    }

    private static File custom(Context ctx) {
        return new File(ctx.getFilesDir(), FILE_NAME);
    }

    public static boolean hasCustom(Context ctx) {
        File file = custom(ctx);
        return file.isFile() && file.length() > 1024;
    }

    /** Decoded wallpaper, or null when the default gradient should be shown. */
    public static Bitmap get(Context ctx) {
        if (!hasCustom(ctx)) {
            return null;
        }
        synchronized (LOCK) {
            if (cached != null) {
                return cached;
            }
            try {
                BitmapFactory.Options options = new BitmapFactory.Options();
                options.inPreferredConfig = Bitmap.Config.RGB_565;
                cached = BitmapFactory.decodeFile(custom(ctx).getAbsolutePath(), options);
            } catch (OutOfMemoryError e) {
                cached = null;
            }
            return cached;
        }
    }

    public static void clear(Context ctx) {
        synchronized (LOCK) {
            cached = null;
        }
        custom(ctx).delete();
    }

    /** Copies a picked image into the app and replaces the wallpaper. */
    public static void importFromUri(final Context ctx, final Uri uri, final Callback callback) {
        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(new Runnable() {
            @Override
            public void run() {
                final boolean[] ok = {false};
                final String[] msg = {""};
                try {
                    InputStream in = ctx.getContentResolver().openInputStream(uri);
                    if (in == null) {
                        throw new IllegalStateException("无法读取所选图片");
                    }
                    File temp = new File(ctx.getFilesDir(), FILE_NAME + ".tmp");
                    FileOutputStream out = new FileOutputStream(temp);
                    try {
                        byte[] buffer = new byte[64 * 1024];
                        int n;
                        while ((n = in.read(buffer)) > 0) {
                            out.write(buffer, 0, n);
                        }
                    } finally {
                        out.close();
                        in.close();
                    }
                    commit(ctx, temp);
                    ok[0] = true;
                    msg[0] = "背景已更新";
                } catch (Exception e) {
                    msg[0] = e.getMessage() == null ? e.toString() : e.getMessage();
                }
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        callback.done(ok[0], msg[0]);
                    }
                });
            }
        }, "clawroot-bg-import").start();
    }

    /** Downloads a random wallpaper from the given API. */
    public static void refreshFromApi(final Context ctx, final String apiUrl, final Callback callback) {
        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(new Runnable() {
            @Override
            public void run() {
                final boolean[] ok = {false};
                final String[] msg = {""};
                HttpURLConnection conn = null;
                try {
                    conn = (HttpURLConnection) new URL(apiUrl).openConnection();
                    conn.setConnectTimeout(8000);
                    conn.setReadTimeout(15000);
                    conn.setInstanceFollowRedirects(true);
                    conn.setRequestProperty("User-Agent", "clawroot/2.3 (android)");
                    conn.setRequestProperty("Accept", "image/*,application/json,*/*");
                    int code = conn.getResponseCode();
                    if (code != 200) {
                        throw new IllegalStateException("HTTP " + code);
                    }
                    String type = conn.getContentType() == null ? "" : conn.getContentType().toLowerCase();
                    InputStream in = conn.getInputStream();
                    byte[] data = readAll(in, 32 * 1024 * 1024);
                    in.close();
                    if (type.contains("json")) {
                        String url = extractImageUrl(new String(data, "UTF-8"));
                        if (url == null) {
                            throw new IllegalStateException("接口未返回图片地址");
                        }
                        conn.disconnect();
                        conn = (HttpURLConnection) new URL(url).openConnection();
                        conn.setConnectTimeout(8000);
                        conn.setReadTimeout(20000);
                        conn.setRequestProperty("User-Agent", "clawroot/2.3 (android)");
                        if (conn.getResponseCode() != 200) {
                            throw new IllegalStateException("图片下载失败 HTTP " + conn.getResponseCode());
                        }
                        in = conn.getInputStream();
                        data = readAll(in, 32 * 1024 * 1024);
                        in.close();
                    }
                    File temp = new File(ctx.getFilesDir(), FILE_NAME + ".tmp");
                    FileOutputStream out = new FileOutputStream(temp);
                    try {
                        out.write(data);
                    } finally {
                        out.close();
                    }
                    commit(ctx, temp);
                    ok[0] = true;
                    msg[0] = "背景已更新";
                } catch (Exception e) {
                    msg[0] = e.getMessage() == null ? e.toString() : e.getMessage();
                } finally {
                    if (conn != null) {
                        conn.disconnect();
                    }
                }
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        callback.done(ok[0], msg[0]);
                    }
                });
            }
        }, "clawroot-bg-api").start();
    }

    private static void commit(Context ctx, File temp) {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(temp.getAbsolutePath(), bounds);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            temp.delete();
            throw new IllegalStateException("图片无法解析");
        }
        File target = custom(ctx);
        if (!temp.renameTo(target)) {
            target.delete();
            if (!temp.renameTo(target)) {
                temp.delete();
                throw new IllegalStateException("无法保存背景");
            }
        }
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inPreferredConfig = Bitmap.Config.RGB_565;
        options.inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight);
        Bitmap bitmap = BitmapFactory.decodeFile(target.getAbsolutePath(), options);
        if (bitmap == null) {
            throw new IllegalStateException("图片解码失败");
        }
        // Re-encode the sampled bitmap so the stored file stays small and the
        // next launch does not decode a 10 MP image into memory.
        try {
            FileOutputStream out = new FileOutputStream(target);
            try {
                bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out);
            } finally {
                out.close();
            }
        } catch (Exception ignored) {
        }
        synchronized (LOCK) {
            cached = bitmap;
        }
    }

    private static byte[] readAll(InputStream in, int limit) throws Exception {
        java.io.ByteArrayOutputStream buffer = new java.io.ByteArrayOutputStream();
        byte[] chunk = new byte[64 * 1024];
        int n;
        int total = 0;
        while ((n = in.read(chunk)) > 0) {
            total += n;
            if (total > limit) {
                throw new IllegalStateException("图片过大");
            }
            buffer.write(chunk, 0, n);
        }
        return buffer.toByteArray();
    }

    /** Pulls the first image URL out of a JSON API response. */
    private static String extractImageUrl(String json) {
        String[] keys = {"\"original\"", "\"url\"", "\"imgurl\"", "\"image\"", "\"img\""};
        for (String key : keys) {
            int idx = json.indexOf(key);
            while (idx > 0) {
                int colon = json.indexOf(':', idx + key.length());
                if (colon < 0) {
                    break;
                }
                int q1 = json.indexOf('"', colon + 1);
                if (q1 < 0) {
                    break;
                }
                int q2 = json.indexOf('"', q1 + 1);
                if (q2 < 0) {
                    break;
                }
                String value = json.substring(q1 + 1, q2).replace("\\/", "/");
                if (value.startsWith("http")) {
                    return value;
                }
                idx = json.indexOf(key, q2);
            }
        }
        return null;
    }

    private static int sampleSize(int width, int height) {
        int sample = 1;
        while (width / (sample * 2) >= 1440 && height / (sample * 2) >= 2560) {
            sample *= 2;
        }
        return sample;
    }

    /** Base64 helper kept for API symmetry with the web client. */
    public static String encode(byte[] data) {
        return Base64.encodeToString(data, Base64.NO_WRAP);
    }
}
