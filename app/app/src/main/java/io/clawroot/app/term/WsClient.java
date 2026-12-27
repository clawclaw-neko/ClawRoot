package io.clawroot.app.term;

import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Rewritten RFC 6455 client with a dedicated writer and reader thread.
 *
 * <p>Every frame, every send and every socket error is reported through {@link Listener#onLog}
 * so a field failure is diagnosable from the log file. Frames are assembled across
 * fragmentation, text and binary payloads are both delivered, ping frames are answered and a
 * protocol-level ping is sent periodically.</p>
 */
public final class WsClient implements Closeable {

    public interface Listener {
        void onOpen();

        void onData(byte[] data, boolean binary);

        void onClosed(String reason);

        void onLog(String line);
    }

    private static final String GUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11";

    private final URI uri;
    private final Listener listener;
    private final LinkedBlockingQueue<Frame> outgoing = new LinkedBlockingQueue<Frame>();
    private final AtomicBoolean closeNotified = new AtomicBoolean(false);
    private final AtomicBoolean closed = new AtomicBoolean(false);

    private volatile boolean open;
    private Socket socket;
    private InputStream input;
    private OutputStream output;
    private Thread reader;
    private Thread writer;
    private Thread pinger;
    private Thread connector;

    private static final class Frame {
        final int opcode;
        final byte[] payload;

        Frame(int opcode, byte[] payload) {
            this.opcode = opcode;
            this.payload = payload == null ? new byte[0] : payload;
        }
    }

    public WsClient(URI uri, Listener listener) {
        this.uri = uri;
        this.listener = listener;
    }

    public boolean isOpen() {
        return open && !closed.get();
    }

    public void connect() {
        connector = new Thread(new Runnable() {
            @Override
            public void run() {
                handshake();
            }
        }, "clawroot-ws-connect");
        connector.setDaemon(true);
        connector.start();
    }

    private void log(String line) {
        if (listener != null) {
            listener.onLog(line);
        }
    }

    private void handshake() {
        try {
            boolean tls = "wss".equalsIgnoreCase(uri.getScheme());
            String host = uri.getHost();
            int port = uri.getPort() > 0 ? uri.getPort() : (tls ? 443 : 80);
            String path = uri.getRawPath() == null || uri.getRawPath().isEmpty() ? "/" : uri.getRawPath();
            if (uri.getRawQuery() != null) {
                path += "?" + uri.getRawQuery();
            }
            log("ws connect " + host + ":" + port + path.replaceAll("token=[^&]*", "token=***"));

            byte[] nonce = new byte[16];
            new SecureRandom().nextBytes(nonce);
            String key = Base64.getEncoder().encodeToString(nonce);

            Socket s = new Socket();
            s.setTcpNoDelay(true);
            s.setKeepAlive(true);
            s.connect(new InetSocketAddress(host, port), 8000);
            socket = s;
            input = s.getInputStream();
            output = s.getOutputStream();

            String request = "GET " + path + " HTTP/1.1\r\n"
                    + "Host: " + host + ":" + port + "\r\n"
                    + "Upgrade: websocket\r\n"
                    + "Connection: Upgrade\r\n"
                    + "Sec-WebSocket-Key: " + key + "\r\n"
                    + "Sec-WebSocket-Version: 13\r\n"
                    + "Origin: http://127.0.0.1:" + port + "\r\n"
                    + "\r\n";
            output.write(request.getBytes(StandardCharsets.ISO_8859_1));
            output.flush();

            String status = readLine(input);
            log("ws status " + status);
            if (status == null || !status.contains("101")) {
                throw new IOException("upgrade rejected: " + status);
            }
            String accept = null;
            String header;
            while ((header = readLine(input)) != null && !header.isEmpty()) {
                int colon = header.indexOf(':');
                if (colon > 0 && "Sec-WebSocket-Accept".equalsIgnoreCase(header.substring(0, colon).trim())) {
                    accept = header.substring(colon + 1).trim();
                }
            }
            String expected = Base64.getEncoder().encodeToString(
                    MessageDigest.getInstance("SHA-1").digest((key + GUID).getBytes(StandardCharsets.ISO_8859_1)));
            if (accept == null || !accept.equals(expected)) {
                throw new IOException("handshake mismatch");
            }

            open = true;
            log("ws open");
            listener.onOpen();

            writer = new Thread(new Runnable() {
                @Override
                public void run() {
                    writeLoop();
                }
            }, "clawroot-ws-writer");
            writer.setDaemon(true);
            writer.start();

            pinger = new Thread(new Runnable() {
                @Override
                public void run() {
                    pingLoop();
                }
            }, "clawroot-ws-ping");
            pinger.setDaemon(true);
            pinger.start();

            reader = new Thread(new Runnable() {
                @Override
                public void run() {
                    readLoop();
                }
            }, "clawroot-ws-reader");
            reader.setDaemon(true);
            reader.start();
        } catch (Exception e) {
            log("ws handshake failed: " + e);
            notifyClosed(e.toString());
            closeQuietly();
        }
    }

    private void writeLoop() {
        try {
            while (!closed.get()) {
                Frame frame = outgoing.poll(2, TimeUnit.SECONDS);
                if (frame == null) {
                    continue;
                }
                writeFrame(frame.opcode, frame.payload);
            }
        } catch (InterruptedException ignored) {
        } catch (Exception e) {
            log("ws write failed: " + e);
            notifyClosed("write: " + e.getMessage());
            closeQuietly();
        }
    }

    private void pingLoop() {
        try {
            while (!closed.get()) {
                Thread.sleep(20000);
                if (open && !closed.get()) {
                    enqueue(0x9, new byte[0]);
                }
            }
        } catch (InterruptedException ignored) {
        }
    }

    private void readLoop() {
        String reason = "peer closed";
        try {
            ByteArrayOutputStream fragment = new ByteArrayOutputStream();
            int fragmentOpcode = -1;
            while (!closed.get()) {
                int b0 = readByte();
                int b1 = readByte();
                boolean fin = (b0 & 0x80) != 0;
                int opcode = b0 & 0x0F;
                boolean masked = (b1 & 0x80) != 0;
                long length = b1 & 0x7F;
                if (length == 126) {
                    length = ((long) readByte() << 8) | readByte();
                } else if (length == 127) {
                    length = 0;
                    for (int i = 0; i < 8; i++) {
                        length = (length << 8) | readByte();
                    }
                }
                byte[] mask = null;
                if (masked) {
                    mask = new byte[4];
                    readFully(mask);
                }
                if (length > 16L * 1024 * 1024) {
                    throw new IOException("frame too large: " + length);
                }
                byte[] payload = new byte[0];
                if (length > 0) {
                    payload = new byte[(int) length];
                    readFully(payload);
                }
                if (mask != null) {
                    for (int i = 0; i < payload.length; i++) {
                        payload[i] ^= mask[i & 3];
                    }
                }
                log("ws recv op=" + opcode + " fin=" + fin + " len=" + payload.length
                        + " " + preview(payload));
                switch (opcode) {
                    case 0x0:
                        fragment.write(payload);
                        if (fin) {
                            byte[] whole = fragment.toByteArray();
                            fragment.reset();
                            if (fragmentOpcode == 0x1 || fragmentOpcode == 0x2) {
                                listener.onData(whole, fragmentOpcode == 0x2);
                            }
                            fragmentOpcode = -1;
                        }
                        break;
                    case 0x1:
                    case 0x2:
                        if (fin) {
                            listener.onData(payload, opcode == 0x2);
                        } else {
                            fragment.reset();
                            fragment.write(payload);
                            fragmentOpcode = opcode;
                        }
                        break;
                    case 0x8:
                        reason = "close frame len=" + payload.length;
                        return;
                    case 0x9:
                        enqueue(0xA, payload);
                        break;
                    case 0xA:
                        break;
                    default:
                        log("ws unknown opcode " + opcode);
                        break;
                }
            }
        } catch (Exception e) {
            reason = e.getMessage() == null ? e.toString() : e.getMessage();
        } finally {
            open = false;
            log("ws read loop end: " + reason);
            notifyClosed(reason);
            closeQuietly();
        }
    }

    private int readByte() throws IOException {
        int value = input.read();
        if (value < 0) {
            throw new EOFException("socket closed");
        }
        return value;
    }

    private void readFully(byte[] buffer) throws IOException {
        int offset = 0;
        while (offset < buffer.length) {
            int n = input.read(buffer, offset, buffer.length - offset);
            if (n < 0) {
                throw new EOFException("socket closed");
            }
            offset += n;
        }
    }

    private void writeFrame(int opcode, byte[] payload) throws IOException {
        synchronized (this) {
            if (output == null) {
                throw new IOException("not connected");
            }
            ByteArrayOutputStream frame = new ByteArrayOutputStream(payload.length + 14);
            frame.write(0x80 | opcode);
            int length = payload.length;
            if (length < 126) {
                frame.write(0x80 | length);
            } else if (length <= 0xFFFF) {
                frame.write(0x80 | 126);
                frame.write((length >>> 8) & 0xFF);
                frame.write(length & 0xFF);
            } else {
                frame.write(0x80 | 127);
                for (int i = 7; i >= 0; i--) {
                    frame.write((int) (((long) length >>> (8 * i)) & 0xFF));
                }
            }
            byte[] mask = new byte[4];
            new SecureRandom().nextBytes(mask);
            frame.write(mask);
            int payloadStart = frame.size();
            frame.write(payload);
            byte[] data = frame.toByteArray();
            for (int i = 0; i < payload.length; i++) {
                data[payloadStart + i] = (byte) (data[payloadStart + i] ^ mask[i & 3]);
            }
            output.write(data);
            output.flush();
            log("ws send op=" + opcode + " len=" + payload.length + " " + preview(payload));
        }
    }

    private void enqueue(int opcode, byte[] payload) {
        if (closed.get()) {
            return;
        }
        outgoing.offer(new Frame(opcode, payload));
    }

    public void sendText(String text) {
        if (text == null) {
            return;
        }
        enqueue(0x1, text.getBytes(StandardCharsets.UTF_8));
    }

    public void sendBinary(byte[] data) {
        enqueue(0x2, data);
    }

    private void notifyClosed(String reason) {
        if (closeNotified.compareAndSet(false, true)) {
            open = false;
            log("ws closed: " + reason);
            listener.onClosed(reason);
        }
    }

    @Override
    public void close() {
        if (closed.compareAndSet(false, true)) {
            open = false;
            // No close frame: writeFrame() takes the writer monitor and performs a
            // blocking socket write, and close() runs on the UI thread from
            // onDestroy. Closing the socket is enough — the engine treats EOF as a
            // disconnect and tears the PTY down.
            closeQuietly();
            notifyClosed("local close");
        }
    }

    private void closeQuietly() {
        try {
            if (socket != null) {
                socket.close();
            }
        } catch (IOException ignored) {
        }
        socket = null;
    }

    private static String readLine(InputStream in) throws IOException {
        ByteArrayOutputStream line = new ByteArrayOutputStream();
        int c;
        while ((c = in.read()) >= 0) {
            if (c == '\n') {
                break;
            }
            if (c != '\r') {
                line.write(c);
            }
        }
        if (c < 0 && line.size() == 0) {
            return null;
        }
        return new String(line.toByteArray(), StandardCharsets.ISO_8859_1);
    }

    public static String preview(byte[] data) {
        if (data == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        int limit = Math.min(data.length, 100);
        for (int i = 0; i < limit; i++) {
            int c = data[i] & 0xFF;
            if (c == '\r') {
                sb.append("\\r");
            } else if (c == '\n') {
                sb.append("\\n");
            } else if (c == '\t') {
                sb.append("\\t");
            } else if (c >= 32 && c < 127) {
                sb.append((char) c);
            } else if (c == 0x1B) {
                sb.append("ESC");
            } else if (c >= 128) {
                sb.append('~');
            } else {
                sb.append("\\x").append(String.format("%02x", c));
            }
        }
        if (data.length > limit) {
            sb.append("...");
        }
        return sb.toString();
    }
}
