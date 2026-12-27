package io.clawroot.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.os.Build;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Installs the native runtime shipped inside the APK and describes the environment the engine
 * and proot must run with.
 *
 * <p>The proot build shipped here is the Termux proot: it locates its loader through the
 * {@code PROOT_LOADER} environment variable and otherwise falls back to a compiled-in Termux
 * path ({@code /data/data/com.termux/files/usr/libexec/proot/loader}). Inside this app that path
 * is another application's private storage, so execve() of it fails with EACCES and every
 * container start dies with {@code proot error: execve("/usr/bin/env"): Permission denied}.
 * Shipping the loader ourselves and pointing {@code PROOT_LOADER} at it removes that dependency.</p>
 */
public final class Bootstrap {

    private static final String TAG = "clawroot-bootstrap";

    /** Files copied from assets into the private bin directory, in order. */
    public static final String[] BINARIES = {
            "bin/clawroot", "bin/proot", "bin/xz", "bin/loader", "bin/loader32"
    };
    public static final String[] LIBRARIES = {
            "lib/libtalloc.so.2", "lib/libandroid-shmem.so", "lib/liblzma.so.5"
    };

    /** Fallback loader locations that may exist on a Termux equipped device. */
    private static final String[] TERMUX_LOADERS = {
            "/data/data/com.termux/files/usr/libexec/proot/loader",
            "/data/user/0/com.termux/files/usr/libexec/proot/loader"
    };

    private Bootstrap() {
    }

    public static File filesDir(Context ctx) {
        return ctx.getFilesDir();
    }

    public static File binDir(Context ctx) {
        return new File(filesDir(ctx), "bin");
    }

    public static File libDir(Context ctx) {
        return new File(filesDir(ctx), "lib");
    }

    public static File homeDir(Context ctx) {
        return new File(filesDir(ctx), "home");
    }

    public static File tmpDir(Context ctx) {
        return new File(filesDir(ctx), "tmp");
    }

    public static File logsDir(Context ctx) {
        return new File(filesDir(ctx), "logs");
    }

    public static File engineBinary(Context ctx) {
        return new File(binDir(ctx), "clawroot");
    }

    public static File prootBinary(Context ctx) {
        return new File(binDir(ctx), "proot");
    }

    public static File loaderBinary(Context ctx) {
        return new File(binDir(ctx), "loader");
    }

    public static File logFile(Context ctx) {
        return new File(logsDir(ctx), "engine.log");
    }

    public static String token(Context ctx) {
        SharedPreferences sp = prefs(ctx);
        String value = sp.getString("token", "");
        if (value.isEmpty()) {
            byte[] raw = new byte[24];
            new java.security.SecureRandom().nextBytes(raw);
            StringBuilder sb = new StringBuilder();
            for (byte b : raw) {
                sb.append(String.format("%02x", b));
            }
            value = sb.toString();
            sp.edit().putString("token", value).apply();
        }
        return value;
    }

    public static int port(Context ctx) {
        return prefs(ctx).getInt("port", 8760);
    }

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences("clawroot", Context.MODE_PRIVATE);
    }

    /** Copy assets again after every APK update, and repair permissions on every start. */
    public static void ensure(Context ctx) throws IOException {
        mkdirs(binDir(ctx));
        mkdirs(libDir(ctx));
        mkdirs(homeDir(ctx));
        mkdirs(logsDir(ctx));
        mkdirs(tmpDir(ctx));
        mkdirs(new File(homeDir(ctx), "tmp"));

        long version = assetVersion(ctx);
        long installed = prefs(ctx).getLong("assetsVersion", -1L);
        boolean copy = version != installed;
        for (String name : BINARIES) {
            File dest = new File(filesDir(ctx), name);
            if (copy || !dest.isFile() || dest.length() == 0) {
                copyAsset(ctx, name, dest);
            }
            makeExecutable(dest, 0755);
        }
        for (String name : LIBRARIES) {
            File dest = new File(filesDir(ctx), name);
            if (copy || !dest.isFile() || dest.length() == 0) {
                copyAsset(ctx, name, dest);
            }
            makeReadable(dest, 0644);
        }
        if (!loaderBinary(ctx).isFile()) {
            ensureLoaderFallback(ctx);
        }
        prefs(ctx).edit().putLong("assetsVersion", version).apply();
    }

    private static long assetVersion(Context ctx) {
        try {
            PackageInfo info = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0);
            return info.lastUpdateTime > 0 ? info.lastUpdateTime : info.versionCode;
        } catch (Exception e) {
            return 1L;
        }
    }

    private static void ensureLoaderFallback(Context ctx) {
        for (String candidate : TERMUX_LOADERS) {
            File source = new File(candidate);
            if (!source.isFile()) {
                continue;
            }
            try {
                copyFile(source, loaderBinary(ctx));
                makeExecutable(loaderBinary(ctx), 0755);
                Log.i(TAG, "using fallback loader " + candidate);
                return;
            } catch (Exception ignored) {
            }
        }
        Log.w(TAG, "no proot loader available");
    }

    private static void copyFile(File source, File dest) throws IOException {
        InputStream in = new java.io.FileInputStream(source);
        try {
            OutputStream out = new FileOutputStream(dest);
            try {
                byte[] buf = new byte[64 * 1024];
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                }
            } finally {
                out.close();
            }
        } finally {
            in.close();
        }
    }

    private static void mkdirs(File dir) throws IOException {
        if (!dir.isDirectory() && !dir.mkdirs()) {
            throw new IOException("cannot create " + dir);
        }
    }

    public static void makeExecutable(File file, int mode) {
        if (file.exists()) {
            file.setReadable(true, false);
            file.setWritable(true, true);
            file.setExecutable(true, false);
        }
    }

    public static void makeReadable(File file, int mode) {
        if (file.exists()) {
            file.setReadable(true, false);
            file.setWritable(true, true);
            file.setExecutable(false, false);
        }
    }

    private static void copyAsset(Context ctx, String name, File dest) throws IOException {
        InputStream in;
        try {
            in = ctx.getAssets().open(name);
        } catch (IOException e) {
            throw new IOException("missing asset " + name, e);
        }
        OutputStream out = new FileOutputStream(dest);
        byte[] buf = new byte[256 * 1024];
        int n;
        try {
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
        } finally {
            try {
                in.close();
            } catch (IOException ignored) {
            }
            try {
                out.close();
            } catch (IOException ignored) {
            }
        }
    }

    /** The complete environment for the engine process (and every proot it spawns). */
    public static Map<String, String> environment(Context ctx) {
        File files = filesDir(ctx);
        File bin = binDir(ctx);
        File home = homeDir(ctx);
        File tmp = tmpDir(ctx);

        Map<String, String> env = new LinkedHashMap<String, String>();
        String path = bin.getAbsolutePath() + ":/system/bin:/system/xbin:/vendor/bin";
        env.put("PATH", path);
        env.put("HOME", files.getAbsolutePath());
        env.put("CLAWROOT_HOME", home.getAbsolutePath());
        env.put("TMPDIR", tmp.getAbsolutePath());
        env.put("TMP", tmp.getAbsolutePath());
        env.put("TEMP", tmp.getAbsolutePath());
        env.put("PROOT_TMP_DIR", new File(home, "tmp").getAbsolutePath());
        env.put("PROOT_NO_SECCOMP", "1");
        env.put("PROOT_LOADER", loaderBinary(ctx).getAbsolutePath());
        File loader32 = new File(bin, "loader32");
        if (loader32.isFile()) {
            env.put("PROOT_LOADER_32", loader32.getAbsolutePath());
        }
        env.put("CLAWROOT_XZ", new File(bin, "xz").getAbsolutePath());
        env.put("CLAWROOT_PROOT", prootBinary(ctx).getAbsolutePath());
        env.put("LD_LIBRARY_PATH", libDir(ctx).getAbsolutePath());
        env.put("CLAWROOT_LANG", language());

        String root = System.getenv("ANDROID_ROOT");
        if (root == null) {
            root = "/system";
        }
        env.put("ANDROID_ROOT", root);
        String data = System.getenv("ANDROID_DATA");
        if (data == null) {
            data = "/data";
        }
        env.put("ANDROID_DATA", data);
        String storage = System.getenv("EXTERNAL_STORAGE");
        if (storage == null) {
            storage = "/sdcard";
        }
        env.put("EXTERNAL_STORAGE", storage);
        return env;
    }

    public static String language() {
        String code = Locale.getDefault().getLanguage();
        if (code == null || code.isEmpty()) {
            return "en";
        }
        String country = Locale.getDefault().getCountry();
        return country == null || country.isEmpty() ? code : code + "-" + country;
    }

    /** Result of a small proot smoke test. */
    public static final class ProotCheck {
        public final boolean ok;
        public final String detail;

        ProotCheck(boolean ok, String detail) {
            this.ok = ok;
            this.detail = detail;
        }
    }

    /**
     * Runs {@code proot --version} with the same environment the engine uses. This catches the
     * classic failure modes early: a missing binary, a binary that cannot be executed inside the
     * app sandbox, and a missing loader.
     */
    public static ProotCheck checkProot(Context ctx) {
        File proot = prootBinary(ctx);
        if (!proot.isFile()) {
            return new ProotCheck(false, "proot 缺失");
        }
        if (!proot.canExecute()) {
            makeExecutable(proot, 0755);
        }
        try {
            ProcessBuilder pb = new ProcessBuilder(proot.getAbsolutePath(), "--version");
            pb.directory(filesDir(ctx));
            pb.redirectErrorStream(true);
            Map<String, String> env = pb.environment();
            env.clear();
            env.putAll(environment(ctx));
            env.remove("LD_PRELOAD");
            final Process process = pb.start();
            // Drain stdout on a helper thread. Reading it inline before waiting
            // blocks forever on exactly the hang this check exists to catch, so the
            // 6s timeout below could never fire.
            final java.io.ByteArrayOutputStream buffer = new java.io.ByteArrayOutputStream();
            Thread drain = new Thread(new Runnable() {
                @Override
                public void run() {
                    byte[] chunk = new byte[4096];
                    try {
                        InputStream in = process.getInputStream();
                        int n;
                        while ((n = in.read(chunk)) > 0) {
                            synchronized (buffer) {
                                if (buffer.size() < 8192) {
                                    buffer.write(chunk, 0, n);
                                }
                            }
                        }
                    } catch (Exception ignored) {
                    }
                }
            }, "clawroot-check");
            drain.setDaemon(true);
            drain.start();
            if (!waitFor(process, 6000)) {
                // destroyForcibly() is API 26; destroy() is enough here.
                process.destroy();
                return new ProotCheck(false, "proot --version 超时");
            }
            try {
                drain.join(500);
            } catch (InterruptedException ignored) {
            }
            String text;
            synchronized (buffer) {
                text = new String(buffer.toByteArray(), "UTF-8").trim();
            }
            int code = process.exitValue();
            if (code != 0) {
                return new ProotCheck(false, "exit " + code + ": " + text);
            }
            return new ProotCheck(true, text.isEmpty() ? "proot 可用" : text);
        } catch (Exception e) {
            return new ProotCheck(false, String.valueOf(e.getMessage()));
        }
    }

    /** Process.waitFor(timeout) is API 26+, while the app supports API 24. */
    private static boolean waitFor(Process process, long timeoutMs) throws InterruptedException {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            try {
                process.exitValue();
                return true;
            } catch (IllegalThreadStateException e) {
                Thread.sleep(40);
            }
        }
        return false;
    }

    private static byte[] readAll(InputStream in, int limit) throws IOException {
        java.io.ByteArrayOutputStream buffer = new java.io.ByteArrayOutputStream();
        byte[] chunk = new byte[4096];
        int n;
        while ((n = in.read(chunk)) > 0) {
            buffer.write(chunk, 0, n);
            if (buffer.size() >= limit) {
                break;
            }
        }
        return buffer.toByteArray();
    }

    public static String tailLog(Context ctx, int maxLines) {
        File log = logFile(ctx);
        if (!log.isFile()) {
            return "";
        }
        try {
            java.io.RandomAccessFile raf = new java.io.RandomAccessFile(log, "r");
            try {
                long length = raf.length();
                long start = Math.max(0, length - 64 * 1024);
                raf.seek(start);
                byte[] data = new byte[(int) (length - start)];
                raf.readFully(data);
                String text = new String(data, "UTF-8");
                String[] lines = text.split("\n");
                int from = Math.max(0, lines.length - maxLines);
                StringBuilder sb = new StringBuilder();
                for (int i = from; i < lines.length; i++) {
                    sb.append(lines[i]).append('\n');
                }
                return sb.toString();
            } finally {
                raf.close();
            }
        } catch (Exception e) {
            return "读取日志失败: " + e.getMessage();
        }
    }

    public static boolean supportsForeground() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.O;
    }
}
