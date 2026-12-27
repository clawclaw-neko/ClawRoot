package io.clawroot.app;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Append-only log for the terminal screen, kept next to the engine log for field diagnosis. */
public final class TerminalLog {

    private static final String FILE_NAME = "terminal.log";
    private static final int MAX_BYTES = 128 * 1024;

    private TerminalLog() {
    }

    public static void log(Context ctx, String line) {
        if (ctx == null) {
            return;
        }
        try {
            File dir = new File(ctx.getFilesDir(), "logs");
            if (!dir.isDirectory()) {
                dir.mkdirs();
            }
            File file = new File(dir, FILE_NAME);
            if (file.isFile() && file.length() > MAX_BYTES) {
                File old = new File(dir, FILE_NAME + ".1");
                if (old.exists()) {
                    old.delete();
                }
                file.renameTo(old);
            }
            String stamp = new SimpleDateFormat("MM-dd HH:mm:ss", Locale.US).format(new Date());
            String entry = stamp + "  " + line + "\n";
            append(file, entry);
            File[] media = ctx.getExternalMediaDirs();
            if (media != null && media.length > 0 && media[0] != null) {
                File mediaDir = new File(media[0], "logs");
                if (!mediaDir.isDirectory()) {
                    mediaDir.mkdirs();
                }
                append(new File(mediaDir, FILE_NAME), entry);
            }
        } catch (Exception ignored) {
        }
    }

    private static void append(File file, String entry) {
        try {
            File parent = file.getParentFile();
            if (parent != null && !parent.isDirectory()) {
                parent.mkdirs();
            }
            FileOutputStream out = new FileOutputStream(file, true);
            try {
                out.write(entry.getBytes("UTF-8"));
            } finally {
                out.close();
            }
        } catch (Exception ignored) {
        }
    }

    public static String read(Context ctx, int maxBytes) {
        File file = new File(new File(ctx.getFilesDir(), "logs"), FILE_NAME);
        if (!file.isFile()) {
            return "";
        }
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
            return "读取终端日志失败: " + e.getMessage();
        }
    }
}
