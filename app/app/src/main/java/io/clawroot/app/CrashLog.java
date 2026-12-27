package io.clawroot.app;

import android.content.Context;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Persists uncaught exceptions so a crash that happened on a phone can be read later.
 *
 * <p>The app writes the trace to its internal files directory and, when available, to its
 * app-specific external directory (visible over MTP as
 * {@code Android/data/io.clawroot.app/files/crash.log}) without requiring any storage permission.</p>
 */
public final class CrashLog {

    private static final String TAG = "clawroot-crash";
    private static final String FILE_NAME = "crash.log";
    private static final int MAX_BYTES = 256 * 1024;

    private CrashLog() {
    }

    public static void install(Context context) {
        final Context app = context.getApplicationContext();
        final Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            @Override
            public void uncaughtException(Thread thread, Throwable throwable) {
                try {
                    write(app, thread, throwable);
                } catch (Throwable ignored) {
                }
                if (previous != null) {
                    previous.uncaughtException(thread, throwable);
                }
            }
        });
    }

    /** Records a caught exception without terminating the process. */
    public static void record(Context ctx, Throwable throwable) {
        try {
            write(ctx.getApplicationContext(), Thread.currentThread(), throwable);
        } catch (Throwable ignored) {
        }
    }

    private static void write(Context ctx, Thread thread, Throwable throwable) {
        String timestamp = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date());
        StringBuilder body = new StringBuilder();
        body.append("==== ").append(timestamp).append(" ====\n");
        body.append("thread: ").append(thread == null ? "?" : thread.getName()).append('\n');
        body.append(Log.getStackTraceString(throwable)).append('\n');
        Log.e(TAG, body.toString());
        append(new File(ctx.getFilesDir(), FILE_NAME), body.toString());
        File external = ctx.getExternalFilesDir(null);
        if (external != null) {
            append(new File(external, FILE_NAME), body.toString());
        }
        File[] media = ctx.getExternalMediaDirs();
        if (media != null && media.length > 0 && media[0] != null) {
            append(new File(media[0], FILE_NAME), body.toString());
        }
    }

    private static void append(File file, String text) {
        try {
            File parent = file.getParentFile();
            if (parent != null && !parent.isDirectory()) {
                parent.mkdirs();
            }
            if (file.isFile() && file.length() > MAX_BYTES) {
                File old = new File(file.getParentFile(), FILE_NAME + ".1");
                if (old.exists()) {
                    old.delete();
                }
                file.renameTo(old);
            }
            FileOutputStream out = new FileOutputStream(file, true);
            try {
                out.write(text.getBytes("UTF-8"));
            } finally {
                out.close();
            }
        } catch (IOException ignored) {
        }
    }

    public static String read(Context ctx, int maxBytes) {
        File file = new File(ctx.getFilesDir(), FILE_NAME);
        File rotated = new File(ctx.getFilesDir(), FILE_NAME + ".1");
        if (!file.isFile() && !rotated.isFile()) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        // The rotated file holds the older half of the log; include it, otherwise the
        // crash that triggered the rotation disappeared from the sheet.
        if (rotated.isFile()) {
            out.append(readTail(rotated, Math.max(4096, maxBytes / 2)));
        }
        if (file.isFile()) {
            out.append(readTail(file, maxBytes));
        }
        return out.toString();
    }

    private static String readTail(File file, int maxBytes) {
        try {
            java.io.RandomAccessFile raf = new java.io.RandomAccessFile(file, "r");
            try {
                long length = raf.length();
                long start = Math.max(0, length - maxBytes);
                raf.seek(start);
                byte[] data = new byte[(int) (length - start)];
                raf.readFully(data);
                return new String(data, "UTF-8");
            } finally {
                raf.close();
            }
        } catch (Exception e) {
            return "读取崩溃日志失败: " + e.getMessage();
        }
    }

    public static boolean hasCrash(Context ctx) {
        File file = new File(ctx.getFilesDir(), FILE_NAME);
        if (file.isFile() && file.length() > 0) {
            return true;
        }
        File rotated = new File(ctx.getFilesDir(), FILE_NAME + ".1");
        return rotated.isFile() && rotated.length() > 0;
    }

    public static void clear(Context ctx) {
        new File(ctx.getFilesDir(), FILE_NAME).delete();
        new File(ctx.getFilesDir(), FILE_NAME + ".1").delete();
        File external = ctx.getExternalFilesDir(null);
        if (external != null) {
            new File(external, FILE_NAME).delete();
            new File(external, FILE_NAME + ".1").delete();
        }
    }
}
