package io.clawroot.app.term;

import java.net.URI;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * Owns one PTY session: WebSocket lifecycle, resize, keepalive, reconnect and input framing.
 *
 * <p>Input is sent as the JSON frame the engine expects ({@code {"t":"data","data":...}}).
 * A resize frame is sent every two seconds; the browser client does the same and it keeps the
 * engine's session loop alive as well as re-syncing the PTY window size.</p>
 */
public final class TerminalSession {

    public interface Listener {
        void onState(boolean connected, String detail);

        void onData(byte[] data);

        void onLog(String line);
    }

    private static final int KEEPALIVE_MS = 2000;

    private final String name;
    private final int port;
    private final String token;
    private final Listener listener;

    private volatile int cols;
    private volatile int rows;
    private volatile boolean stopped;
    private volatile boolean connected;

    private ScheduledExecutorService scheduler;
    private ScheduledFuture<?> keepalive;
    private WsClient client;
    private int attempts;
    private long bytesIn;
    private long bytesOut;

    public TerminalSession(String name, int port, String token, int cols, int rows, Listener listener) {
        this.name = name;
        this.port = port;
        this.token = token;
        this.cols = Math.max(2, cols);
        this.rows = Math.max(2, rows);
        this.listener = listener;
    }

    public void start() {
        stopped = false;
        scheduler = Executors.newScheduledThreadPool(2);
        connect();
    }

    public void stop() {
        stopped = true;
        cancelKeepalive();
        WsClient old = client;
        client = null;
        if (old != null) {
            old.close();
        }
        if (scheduler != null) {
            scheduler.shutdownNow();
            scheduler = null;
        }
    }

    public boolean isConnected() {
        return connected && client != null && client.isOpen();
    }

    public long bytesIn() {
        return bytesIn;
    }

    public long bytesOut() {
        return bytesOut;
    }

    public int attempts() {
        return attempts;
    }

    public void resize(int newCols, int newRows) {
        cols = Math.max(2, newCols);
        rows = Math.max(2, newRows);
        if (isConnected()) {
            sendJson("{\"t\":\"resize\",\"cols\":" + cols + ",\"rows\":" + rows + "}");
        }
    }

    public void sendText(String text) {
        if (text == null || text.isEmpty()) {
            return;
        }
        sendJson("{\"t\":\"data\",\"data\":" + quote(text) + "}");
    }

    public void sendBytes(byte[] data) {
        if (data != null) {
            sendText(new String(data, java.nio.charset.StandardCharsets.UTF_8));
        }
    }

    private void sendJson(String json) {
        WsClient c = client;
        if (c == null || !c.isOpen()) {
            log("send dropped (not connected): " + WsClient.preview(json.getBytes()));
            return;
        }
        bytesOut += json.length();
        c.sendText(json);
    }

    private void connect() {
        if (stopped) {
            return;
        }
        String query = "name=" + urlEncode(name) + "&cols=" + cols + "&rows=" + rows
                + "&token=" + urlEncode(token);
        final URI uri;
        try {
            uri = new URI("ws://127.0.0.1:" + port + "/ws/terminal?" + query);
        } catch (Exception e) {
            listener.onState(false, "地址无效: " + e.getMessage());
            return;
        }
        log("connect #" + (attempts + 1) + " " + name + " " + cols + "x" + rows);
        final WsClient[] holder = new WsClient[1];
        WsClient next = new WsClient(uri, new WsClient.Listener() {
            @Override
            public void onOpen() {
                if (client != holder[0]) {
                    holder[0].close();
                    return;
                }
                connected = true;
                attempts = 0;
                listener.onState(true, "已连接 " + cols + "x" + rows);
                log("session open");
                sendJson("{\"t\":\"resize\",\"cols\":" + cols + ",\"rows\":" + rows + "}");
                startKeepalive();
            }

            @Override
            public void onData(byte[] data, boolean binary) {
                if (client != holder[0]) {
                    return;
                }
                bytesIn += data.length;
                listener.onData(data);
            }

            @Override
            public void onClosed(String reason) {
                if (client != holder[0]) {
                    return;
                }
                connected = false;
                cancelKeepalive();
                listener.onState(false, "断开: " + reason);
                log("session closed: " + reason);
                if (!stopped) {
                    scheduleReconnect();
                }
            }

            @Override
            public void onLog(String line) {
                log(line);
            }
        });
        holder[0] = next;
        client = next;
        next.connect();
    }

    private void startKeepalive() {
        cancelKeepalive();
        if (scheduler == null || scheduler.isShutdown()) {
            return;
        }
        keepalive = scheduler.scheduleAtFixedRate(new Runnable() {
            @Override
            public void run() {
                if (isConnected()) {
                    sendJson("{\"t\":\"resize\",\"cols\":" + cols + ",\"rows\":" + rows + "}");
                }
            }
        }, KEEPALIVE_MS, KEEPALIVE_MS, TimeUnit.MILLISECONDS);
    }

    private void cancelKeepalive() {
        if (keepalive != null) {
            keepalive.cancel(false);
            keepalive = null;
        }
    }

    private void scheduleReconnect() {
        if (scheduler == null || scheduler.isShutdown() || stopped) {
            return;
        }
        attempts++;
        long delay = Math.min(1000L * attempts, 8000L);
        log("reconnect in " + delay + "ms (#" + attempts + ")");
        listener.onState(false, "断开，" + (delay / 1000) + " 秒后重连…");
        scheduler.schedule(new Runnable() {
            @Override
            public void run() {
                if (!stopped) {
                    connect();
                }
            }
        }, delay, TimeUnit.MILLISECONDS);
    }

    private void log(String line) {
        listener.onLog(line);
    }

    private static String urlEncode(String value) {
        try {
            return java.net.URLEncoder.encode(value == null ? "" : value, "UTF-8");
        } catch (Exception e) {
            return "";
        }
    }

    private static String quote(String text) {
        StringBuilder sb = new StringBuilder(text.length() + 8);
        sb.append('"');
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '"':
                    sb.append("\\\"");
                    break;
                case '\\':
                    sb.append("\\\\");
                    break;
                case '\n':
                    sb.append("\\n");
                    break;
                case '\r':
                    sb.append("\\r");
                    break;
                case '\t':
                    sb.append("\\t");
                    break;
                case '\b':
                    sb.append("\\b");
                    break;
                case '\f':
                    sb.append("\\f");
                    break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                    break;
            }
        }
        sb.append('"');
        return sb.toString();
    }
}
