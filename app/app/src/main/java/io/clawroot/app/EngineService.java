package io.clawroot.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Keeps the Go engine ({@code clawroot serve}) alive in a foreground service.
 *
 * <p>Two constraints shape this class:</p>
 * <ul>
 *   <li>minSdk is 24, so {@code Process.isAlive()}, {@code Process.destroyForcibly()}
 *       and {@code ProcessBuilder.Redirect} (all API 26) must not be used. On API 24/25
 *       they fail at the call site, which used to abort the engine start entirely.</li>
 *   <li>{@link #isRunning()} is polled from the UI thread every 15s, so it must never
 *       block behind asset extraction or the proot self-check.</li>
 * </ul>
 */
public class EngineService extends Service {

    private static final String TAG = "clawroot-engine";
    private static final String CHANNEL_ID = "clawroot-engine";
    private static final int NOTIFICATION_ID = 1;

    public static final String ACTION_RESTART = "io.clawroot.app.action.RESTART";
    public static final String ACTION_STOP = "io.clawroot.app.action.STOP";
    public static final String EXTRA_TOKEN = "token";

    private static Process engine;
    private static final Object LOCK = new Object();
    private static final List<StateListener> LISTENERS = new ArrayList<StateListener>();
    private static volatile String lastError = "";

    /** True once a stop was requested, so the watchdog can tell a crash from a stop. */
    private static boolean stopRequested;
    /** Guards against two concurrent start attempts from repeated start intents. */
    private static boolean starting;

    public interface StateListener {
        void onEngineState(boolean running, String message);
    }

    /** {@code Process.isAlive()} is API 26; this app supports API 24. */
    private static boolean isAlive(Process process) {
        if (process == null) {
            return false;
        }
        try {
            process.exitValue();
            return false;
        } catch (IllegalThreadStateException stillRunning) {
            return true;
        }
    }

    public static boolean isRunning() {
        Process process;
        synchronized (LOCK) {
            process = engine;
        }
        return isAlive(process);
    }

    public static String lastError() {
        return lastError;
    }

    public static void addListener(StateListener listener) {
        synchronized (LISTENERS) {
            if (!LISTENERS.contains(listener)) {
                LISTENERS.add(listener);
            }
        }
    }

    public static void removeListener(StateListener listener) {
        synchronized (LISTENERS) {
            LISTENERS.remove(listener);
        }
    }

    private static void notifyState(boolean running, String message) {
        List<StateListener> copy;
        synchronized (LISTENERS) {
            copy = new ArrayList<StateListener>(LISTENERS);
        }
        for (StateListener listener : copy) {
            try {
                listener.onEngineState(running, message);
            } catch (RuntimeException e) {
                Log.w(TAG, "listener failed", e);
            }
        }
    }

    /**
     * Stops the engine without blocking the caller. {@code Process.waitFor()} used to run
     * while holding {@link #LOCK} from {@code onDestroy()}, i.e. on the main thread.
     */
    public static void stopEngine() {
        Process process;
        synchronized (LOCK) {
            process = engine;
            engine = null;
            stopRequested = true;
        }
        if (process != null) {
            process.destroy();
            reap(process);
        }
        notifyState(false, "引擎已停止");
    }

    private static void reap(final Process process) {
        Thread reaper = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    process.waitFor();
                } catch (InterruptedException ignored) {
                }
            }
        }, "clawroot-engine-reap");
        reaper.setDaemon(true);
        reaper.start();
    }

    @Override
    public void onCreate() {
        super.onCreate();
        try {
            createChannel();
        } catch (Throwable t) {
            Log.w(TAG, "notification channel failed", t);
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        try {
            startForeground(NOTIFICATION_ID, buildNotification("容器引擎已启动"));
        } catch (Throwable t) {
            Log.w(TAG, "startForeground failed", t);
            writeLog(this, "startForeground failed: " + t);
            try {
                startForeground(NOTIFICATION_ID, buildFallbackNotification());
            } catch (Throwable ignored) {
            }
        }
        String action = intent == null ? null : intent.getAction();
        if (ACTION_STOP.equals(action)) {
            stopEngine();
            stopForeground(true);
            stopSelf();
            return START_NOT_STICKY;
        }
        final Context ctx = getApplicationContext();
        final boolean restart = ACTION_RESTART.equals(action);
        final String token = intent == null ? null : intent.getStringExtra(EXTRA_TOKEN);
        Thread thread = new Thread(new Runnable() {
            @Override
            public void run() {
                if (restart) {
                    stopEngine();
                }
                try {
                    startEngine(ctx, token);
                } catch (Throwable e) {
                    lastError = String.valueOf(e);
                    writeLog(ctx, "engine start failed: " + e);
                    notifyState(false, "引擎启动失败: " + e.getMessage());
                    updateNotification("引擎启动失败");
                }
            }
        }, "clawroot-engine-start");
        thread.setDaemon(true);
        thread.start();
        return START_STICKY;
    }

    private void startEngine(Context ctx, String token) throws Exception {
        synchronized (LOCK) {
            if (isAlive(engine)) {
                notifyState(true, "引擎已在运行");
                return;
            }
            if (starting) {
                return;
            }
            starting = true;
            stopRequested = false;
        }
        try {
            doStartEngine(ctx, token);
        } finally {
            synchronized (LOCK) {
                starting = false;
            }
        }
    }

    private void doStartEngine(Context ctx, String token) throws Exception {
        // Deliberately outside LOCK: this copies ~50 MB of assets on first launch and
        // waits up to 6s for the proot self-check.
        Bootstrap.ensure(ctx);
        Bootstrap.ProotCheck check = Bootstrap.checkProot(ctx);
        writeLog(ctx, "proot check: " + check.ok + " - " + check.detail);
        if (!check.ok) {
            lastError = "proot 自检失败: " + check.detail;
            writeLog(ctx, lastError);
            notifyState(false, lastError);
            updateNotification("proot 自检失败");
            return;
        }

        File log = Bootstrap.logFile(ctx);
        rotate(log);

        List<String> cmd = new ArrayList<String>();
        cmd.add(Bootstrap.engineBinary(ctx).getAbsolutePath());
        cmd.add("serve");
        cmd.add("--port");
        cmd.add(String.valueOf(Bootstrap.port(ctx)));
        cmd.add("--token");
        cmd.add(token == null || token.isEmpty() ? Bootstrap.token(ctx) : token);

        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.directory(ctx.getFilesDir());
        pb.redirectErrorStream(true);
        // ProcessBuilder.Redirect is API 26; pump the merged stream by hand instead.
        Map<String, String> env = pb.environment();
        env.clear();
        env.putAll(Bootstrap.environment(ctx));

        Process process = pb.start();
        synchronized (LOCK) {
            if (stopRequested) {
                // A stop landed while we were starting; do not publish this process.
                process.destroy();
                return;
            }
            engine = process;
        }
        lastError = "";
        pumpOutput(process, log);
        Log.i(TAG, "engine started");
        notifyState(true, "引擎已启动");
        updateNotification("容器引擎正在运行");
        watch(process);
    }

    /** Copies the engine's merged stdout/stderr into the log file. */
    private static void pumpOutput(final Process process, final File log) {
        Thread pump = new Thread(new Runnable() {
            @Override
            public void run() {
                FileOutputStream out = null;
                try {
                    out = new FileOutputStream(log, true);
                    InputStream in = process.getInputStream();
                    byte[] buf = new byte[8 * 1024];
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        out.write(buf, 0, n);
                        out.flush();
                    }
                } catch (Exception e) {
                    Log.w(TAG, "engine log pump failed", e);
                } finally {
                    if (out != null) {
                        try {
                            out.close();
                        } catch (IOException ignored) {
                        }
                    }
                }
            }
        }, "clawroot-engine-log");
        pump.setDaemon(true);
        pump.start();
    }

    private void watch(final Process process) {
        final Context ctx = getApplicationContext();
        Thread watchdog = new Thread(new Runnable() {
            @Override
            public void run() {
                int code;
                try {
                    code = process.waitFor();
                } catch (InterruptedException e) {
                    return;
                }
                boolean intentional;
                synchronized (LOCK) {
                    intentional = stopRequested;
                    if (engine == process) {
                        engine = null;
                    }
                }
                if (intentional) {
                    return;
                }
                lastError = "引擎进程退出，code=" + code;
                writeLog(ctx, lastError);
                notifyState(false, lastError);
                updateNotification("引擎已退出，点击重试");
                // Without the engine this service has nothing to keep alive, and a
                // stale "running" notification would mislead the user. Drop both and
                // let the UI offer an explicit restart.
                stopForeground(true);
                stopSelf();
            }
        }, "clawroot-engine-watch");
        watchdog.setDaemon(true);
        watchdog.start();
    }

    private static void rotate(File log) {
        try {
            if (log.isFile() && log.length() > 2L * 1024 * 1024) {
                File old = new File(log.getParentFile(), "engine.log.1");
                if (old.exists()) {
                    old.delete();
                }
                log.renameTo(old);
            }
        } catch (Exception ignored) {
        }
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
                getString(R.string.channel_name), NotificationManager.IMPORTANCE_LOW);
        channel.setDescription(getString(R.string.channel_desc));
        channel.setShowBadge(false);
        nm.createNotificationChannel(channel);
    }

    private Notification buildNotification(String text) {
        Intent open = new Intent(this, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        PendingIntent pending = PendingIntent.getActivity(this, 0, open, flags);

        Notification.Builder builder;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder = new Notification.Builder(this, CHANNEL_ID);
        } else {
            builder = new Notification.Builder(this);
        }
        return builder
                .setContentTitle(getString(R.string.notif_title))
                .setContentText(text)
                .setSmallIcon(R.drawable.ic_stat_clawroot)
                .setContentIntent(pending)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .build();
    }

    private Notification buildFallbackNotification() {
        Intent open = new Intent(this, MainActivity.class);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        Notification.Builder builder;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder = new Notification.Builder(this, CHANNEL_ID);
        } else {
            builder = new Notification.Builder(this);
        }
        return builder
                .setContentTitle(getString(R.string.notif_title))
                .setContentText("容器引擎正在运行")
                .setSmallIcon(android.R.drawable.stat_sys_download)
                .setContentIntent(PendingIntent.getActivity(this, 0, open, flags))
                .setOngoing(true)
                .build();
    }

    private void updateNotification(String text) {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            nm.notify(NOTIFICATION_ID, buildNotification(text));
        } catch (Exception ignored) {
        }
    }

    static void writeLog(Context ctx, String line) {
        try {
            File log = Bootstrap.logFile(ctx);
            File parent = log.getParentFile();
            if (parent != null && !parent.isDirectory()) {
                parent.mkdirs();
            }
            FileOutputStream out = new FileOutputStream(log, true);
            try {
                out.write((line + "\n").getBytes("UTF-8"));
            } finally {
                out.close();
            }
        } catch (Exception ignored) {
        }
    }

    @Override
    public void onDestroy() {
        stopEngine();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
