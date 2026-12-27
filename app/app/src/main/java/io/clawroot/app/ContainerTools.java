package io.clawroot.app;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Locale;

/** Maintenance helpers that operate directly on a container's files on disk. */
public final class ContainerTools {

    private static final String TAG = "clawroot-tools";

    private ContainerTools() {
    }

    public static String rootfs(JSONObject container) {
        return container == null ? "" : container.optString("rootfs", "");
    }

    public static String humanSize(long bytes) {
        if (bytes <= 0) {
            return "0 B";
        }
        String[] units = {"B", "KiB", "MiB", "GiB", "TiB"};
        double value = bytes;
        int index = 0;
        while (value >= 1024 && index < units.length - 1) {
            value /= 1024;
            index++;
        }
        return String.format(Locale.US, value < 10 && index > 0 ? "%.1f %s" : "%.0f %s",
                value, units[index]);
    }

    public static void copy(Context ctx, String label, String text) {
        try {
            ClipboardManager manager = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
            manager.setPrimaryClip(ClipData.newPlainText(label, text));
        } catch (Exception ignored) {
        }
    }

    /**
     * Restores execute bits recorded in the container manifest.
     *
     * <p>Images extracted on shared storage or through tools that drop permission bits leave
     * {@code /usr/bin/env} and friends non-executable; proot then fails with "Permission denied".
     * This pass only ever adds the bits the manifest already recorded, so it cannot break the
     * integrity baseline (which compares against the same manifest).</p>
     */
    public static String fixExecPermissions(JSONObject container) {
        StringBuilder report = new StringBuilder();
        String rootfsPath = rootfs(container);
        if (rootfsPath.isEmpty()) {
            return "容器没有记录 rootfs 路径";
        }
        File rootfs = new File(rootfsPath);
        if (!rootfs.isDirectory()) {
            return "rootfs 不存在: " + rootfsPath;
        }
        File manifest = new File(rootfs.getParentFile(), "manifest.json");
        if (!manifest.isFile()) {
            return "缺少 manifest.json，请先在“更多”中运行一次“补全文件”";
        }
        long scanned = 0;
        long fixed = 0;
        long missing = 0;
        try {
            String json = readFile(manifest);
            JSONObject object = new JSONObject(json);
            JSONArray entries = object.optJSONArray("entries");
            if (entries == null) {
                return "manifest.json 中没有文件列表";
            }
            for (int i = 0; i < entries.length(); i++) {
                JSONObject entry = entries.optJSONObject(i);
                if (entry == null) {
                    continue;
                }
                String type = entry.optString("t", "f");
                if ("l".equals(type)) {
                    continue;
                }
                int mode = entry.optInt("m", 0);
                if ((mode & 0111) == 0) {
                    continue;
                }
                String path = entry.optString("p", "");
                if (path.isEmpty() || path.contains("..")) {
                    continue;
                }
                File file = new File(rootfs, path);
                scanned++;
                if (!file.exists()) {
                    missing++;
                    continue;
                }
                if (!file.canExecute()) {
                    boolean ok = file.setExecutable(true, false);
                    if (ok) {
                        fixed++;
                    }
                }
            }
        } catch (Exception e) {
            return "读取 manifest 失败: " + e.getMessage();
        }
        report.append("检查可执行项 ").append(scanned).append(" 个\n");
        report.append("已恢复执行权限 ").append(fixed).append(" 个\n");
        if (missing > 0) {
            report.append("缺失文件 ").append(missing).append(" 个（可运行“补全文件”）\n");
        }
        if (fixed == 0 && missing == 0) {
            report.append("权限正常，无需修复\n");
        }
        return report.toString();
    }

    private static String readFile(File file) throws IOException {
        FileInputStream in = new FileInputStream(file);
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[128 * 1024];
            int n;
            while ((n = in.read(buffer)) > 0) {
                out.write(buffer, 0, n);
            }
            return new String(out.toByteArray(), "UTF-8");
        } finally {
            in.close();
        }
    }

    /** Quick check that a container's in-guest programs still carry execute permission. */
    public static boolean executableOk(JSONObject container) {
        String rootfsPath = rootfs(container);
        if (rootfsPath.isEmpty()) {
            return false;
        }
        File root = new File(rootfsPath);
        if (!root.isDirectory()) {
            return false;
        }
        String[] probes = {"usr/bin/env", "bin/sh", "bin/bash", "usr/bin/bash"};
        boolean sawFile = false;
        for (String probe : probes) {
            File file = new File(root, probe);
            if (!file.exists()) {
                continue;
            }
            sawFile = true;
            if (!file.canExecute()) {
                return false;
            }
        }
        // Nothing probed means this is not a usable rootfs (wrong path, partial
        // extraction). Returning true here made the caller skip the exec-bit repair
        // and left the user with "Permission denied" on login.
        return sawFile;
    }

    /** True when a path sits on Android's shared storage, which is mounted noexec. */
    public static boolean isSharedStorage(String path) {
        return path != null && (path.startsWith("/sdcard") || path.startsWith("/storage/")
                || path.startsWith("/mnt/media_rw") || path.startsWith("/mnt/expand"));
    }

    public static boolean hasWriteAccess(File file) {
        return file != null && file.isDirectory() && file.canWrite();
    }

    public static void appendLog(Context ctx, String line) {
        Log.i(TAG, line);
        EngineService.writeLog(ctx, line);
    }
}
