package io.clawroot.app;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import io.clawroot.app.term.TerminalSession;

/**
 * Keeps the VNC desktop alive.
 *
 * <p>A plain {@code exec} would be killed by proot's kill-on-exit as soon as the launcher command
 * returns. The desktop therefore runs in a persistent PTY session ({@code vncserver -fg}) that
 * stays connected while the app process lives.</p>
 */
public final class DesktopManager {

    public interface Callback {
        void done(boolean ok, String message);
    }

    // Written from the WebSocket reader thread and from main-thread callbacks, so
    // plain HashMaps here lost updates and could corrupt the table.
    private static final Map<String, TerminalSession> SESSIONS =
            new ConcurrentHashMap<String, TerminalSession>();
    private static final Map<String, Boolean> STARTED = new ConcurrentHashMap<String, Boolean>();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private DesktopManager() {
    }

    public static synchronized boolean isRunning(String name) {
        TerminalSession session = SESSIONS.get(name);
        return session != null && session.isConnected() && Boolean.TRUE.equals(STARTED.get(name));
    }

    public static synchronized void start(final Context ctx, final String name, final Callback callback) {
        if (isRunning(name)) {
            callback.done(true, "VNC 已在运行：127.0.0.1:5901");
            return;
        }
        TerminalSession old = SESSIONS.get(name);
        if (old != null) {
            if (old.isConnected() && !Boolean.TRUE.equals(STARTED.get(name))) {
                callback.done(false, "VNC 正在启动，请稍候…");
                return;
            }
            old.stop();
            SESSIONS.remove(name);
            STARTED.remove(name);
        }
        final TerminalSession[] holder = new TerminalSession[1];
        final boolean[] reported = {false};
        TerminalSession session = new TerminalSession(name, Bootstrap.port(ctx),
                Bootstrap.token(ctx), 100, 30, new TerminalSession.Listener() {
            @Override
            public void onState(boolean connected, String detail) {
                TerminalLog.log(ctx, "desktop state: " + connected + " " + detail);
                if (connected && !Boolean.TRUE.equals(STARTED.get(name))) {
                    holder[0].sendText("command -v vncserver >/dev/null 2>&1 || { echo __CLAWROOT_VNC_FAILED__; exec sleep 2147483647; }; "
                            + "rm -f /tmp/.X1-lock /tmp/.X11-unix/X1; "
                            // Fail closed. Falling back to -SecurityTypes None with
                            // -localhost no exposed an unauthenticated root X session
                            // to the whole network whenever vncpasswd was missing.
                            + "if [ ! -f /root/.vnc/passwd ]; then echo __CLAWROOT_VNC_FAILED__; exec sleep 2147483647; fi; "
                            + "vncserver :1 -geometry 1280x720 -depth 24 -localhost yes -SecurityTypes VncAuth "
                            + "|| { echo __CLAWROOT_VNC_FAILED__; exec sleep 2147483647; }; "
                            + "echo __VNC_STARTED__; exec sleep 2147483647\r");
                }
            }

            @Override
            public void onData(byte[] data) {
                String text = new String(data, java.nio.charset.StandardCharsets.UTF_8);
                TerminalLog.log(ctx, "desktop out: " + text.replace('\n', ' ').replace('\r', ' '));
                if (text.contains("__VNC_STARTED__") && !reported[0]) {
                    reported[0] = true;
                    STARTED.put(name, Boolean.TRUE);
                    MAIN.post(new Runnable() {
                        @Override
                        public void run() {
                            callback.done(true, "VNC 已启动：127.0.0.1:5901\n请保持应用运行；退出应用会结束桌面。");
                        }
                    });
                }
                boolean failure = text.contains("__CLAWROOT_VNC_FAILED__")
                        || text.contains("command not found")
                        || text.toLowerCase().contains("vncserver: not found");
                if (failure && !reported[0]) {
                    reported[0] = true;
                    MAIN.postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            callback.done(false, "VNC 启动失败：请先运行“安装可视化桌面”，并查看终端日志。");
                        }
                    }, 300);
                }
            }

            @Override
            public void onLog(String line) {
                TerminalLog.log(ctx, line);
            }
        });
        holder[0] = session;
        SESSIONS.put(name, session);
        STARTED.put(name, Boolean.FALSE);
        holder[0].start();
        MAIN.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (!Boolean.TRUE.equals(STARTED.get(name)) && !reported[0]) {
                    reported[0] = true;
                    callback.done(false, "VNC 启动超时，请查看终端日志或先运行“安装可视化桌面”。");
                }
            }
        }, 15000);
    }

    public static synchronized void stop(final Context ctx, final String name, final Callback callback) {
        TerminalSession session = SESSIONS.get(name);
        if (session != null) {
            try {
                session.sendText("\u0003");
                session.sendText("vncserver -kill :1 2>/dev/null\r");
            } catch (Exception ignored) {
            }
            final TerminalSession toStop = session;
            MAIN.postDelayed(new Runnable() {
                @Override
                public void run() {
                    toStop.stop();
                    SESSIONS.remove(name);
                    STARTED.remove(name);
                    callback.done(true, "VNC 已停止");
                }
            }, 1200);
        } else {
            callback.done(true, "VNC 未运行");
        }
    }
}
