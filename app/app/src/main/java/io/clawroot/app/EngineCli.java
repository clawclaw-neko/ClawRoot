package io.clawroot.app;

import android.content.Context;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Runs the bundled engine binary as a subprocess for operations the HTTP API does not expose
 * (exec inside a container, backup, rename...). Output is streamed line by line.
 */
public final class EngineCli {

    private static final String TAG = "clawroot-cli";

    public interface Sink {
        void onLine(String line);

        void onDone(int exitCode, String error);
    }

    public static final class Handle {
        // volatile: written by the worker thread, read by whoever presses 取消.
        private volatile Process process;
        private volatile boolean cancelled;

        public void cancel() {
            cancelled = true;
            Process p = process;
            if (p != null) {
                // destroyForcibly() is API 26 and minSdk is 24; destroy() is enough
                // for our own engine, which exits on SIGTERM.
                p.destroy();
            }
        }

        public boolean isCancelled() {
            return cancelled;
        }
    }

    private EngineCli() {
    }

    /** Runs {@code exec <container> /bin/sh -c <script>} and streams its output. */
    public static Handle exec(Context ctx, String container, String script, Sink sink) {
        List<String> args = new ArrayList<String>();
        args.add("exec");
        args.add(container);
        args.add("/bin/sh");
        args.add("-c");
        args.add(script);
        return run(ctx, args, sink);
    }

    public static Handle run(Context ctx, List<String> args, final Sink sink) {
        final Handle handle = new Handle();
        final Context app = ctx.getApplicationContext();
        Thread thread = new Thread(new Runnable() {
            @Override
            public void run() {
                ProcessBuilder builder = new ProcessBuilder();
                List<String> command = new ArrayList<String>();
                command.add(Bootstrap.engineBinary(app).getAbsolutePath());
                command.addAll(args);
                builder.command(command);
                builder.directory(app.getFilesDir());
                builder.redirectErrorStream(true);
                Map<String, String> env = builder.environment();
                env.clear();
                env.putAll(Bootstrap.environment(app));
                env.put("CLAWROOT_LANG", "zh-CN");
                String error = "";
                int exit = -1;
                try {
                    Process process = builder.start();
                    handle.process = process;
                    if (handle.cancelled) {
                        process.destroy();
                    }
                    InputStream in = process.getInputStream();
                    ByteArrayOutputStream line = new ByteArrayOutputStream();
                    int b;
                    while ((b = in.read()) >= 0) {
                        if (b == '\n' || b == '\r') {
                            if (line.size() > 0) {
                                emit(line.toByteArray(), sink);
                                line.reset();
                            }
                        } else {
                            line.write(b);
                            if (line.size() > 8192) {
                                emit(line.toByteArray(), sink);
                                line.reset();
                            }
                        }
                    }
                    if (line.size() > 0) {
                        emit(line.toByteArray(), sink);
                    }
                    exit = process.waitFor();
                    if (handle.cancelled) {
                        error = "已取消";
                    }
                } catch (Exception e) {
                    error = e.getMessage() == null ? e.toString() : e.getMessage();
                    Log.w(TAG, "cli failed", e);
                }
                if (sink != null) {
                    sink.onDone(exit, error);
                }
            }
        }, "clawroot-cli");
        thread.setDaemon(true);
        thread.start();
        return handle;
    }

    private static void emit(byte[] data, Sink sink) {
        if (sink == null) {
            return;
        }
        String text = new String(data, java.nio.charset.StandardCharsets.UTF_8);
        text = text.replaceAll("\u001B\\[[0-9;?]*[A-Za-z]", "").replace("\u001B", "");
        sink.onLine(text);
    }

    public static File backupsDir(Context ctx) {
        File[] media = ctx.getExternalMediaDirs();
        if (media != null && media.length > 0 && media[0] != null) {
            File dir = new File(media[0], "backups");
            if (!dir.isDirectory()) {
                dir.mkdirs();
            }
            return dir;
        }
        File fallback = new File(ctx.getFilesDir(), "backups");
        if (!fallback.isDirectory()) {
            fallback.mkdirs();
        }
        return fallback;
    }
}
