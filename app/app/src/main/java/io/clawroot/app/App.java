package io.clawroot.app;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Process wide state: engine client, cached lists, and the install job registry.
 *
 * <p>The job registry is the single source of truth for "is an install already running".
 * The engine happily starts a second job for the same container name, which is how the old
 * web UI ended up installing twice; the native UI never posts a second request while a job for
 * that name exists.</p>
 */
public class App extends Application {

    private static final String TAG = "clawroot-app";

    public static final class Job {
        public String id;
        public String name;
        public String distro;
        public String release;
        public String stage = "queued";
        public long done;
        public long total;
        public boolean running = true;
        public String error = "";
        public int failures;
        public final List<String> logs = new ArrayList<String>();
        public long updated;

        public int percent() {
            if (total <= 0) {
                return -1;
            }
            return (int) Math.min(100, (done * 100) / total);
        }
    }

    public interface DataListener {
        void onData(String what);
    }

    public interface JobListener {
        void onJob(Job job);
    }

    private static App instance;

    public Api api;
    public JSONObject ping;
    public JSONObject settings;
    // Reassigned on the main thread after every refresh but read from background
    // threads (post-install repair), so the reference must be volatile.
    public volatile JSONArray containers = new JSONArray();
    public JSONArray distros = new JSONArray();
    public JSONArray providers = new JSONArray();
    /** Shared-drive state from GET/POST /api/drive ({root, writable, ...}). */
    public volatile JSONObject drive = new JSONObject();

    private final Handler main = new Handler(Looper.getMainLooper());
    private final List<Job> jobs = new CopyOnWriteArrayList<Job>();
    private final Set<String> starting = Collections.synchronizedSet(new HashSet<String>());
    private final CopyOnWriteArrayList<DataListener> dataListeners = new CopyOnWriteArrayList<DataListener>();
    private final CopyOnWriteArrayList<JobListener> jobListeners = new CopyOnWriteArrayList<JobListener>();
    private volatile boolean refreshingContainers;

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        CrashLog.install(this);
        api = new Api(Bootstrap.port(this), Bootstrap.token(this));
    }

    public static App get() {
        return instance;
    }

    public static App getOrNull() {
        return instance;
    }

    // ------------------------------------------------------------- listeners

    public void addDataListener(DataListener listener) {
        if (!dataListeners.contains(listener)) {
            dataListeners.add(listener);
        }
    }

    public void removeDataListener(DataListener listener) {
        dataListeners.remove(listener);
    }

    public void addJobListener(JobListener listener) {
        if (!jobListeners.contains(listener)) {
            jobListeners.add(listener);
        }
    }

    public void removeJobListener(JobListener listener) {
        jobListeners.remove(listener);
    }

    private void fireData(String what) {
        final String name = what;
        main.post(new Runnable() {
            @Override
            public void run() {
                for (DataListener listener : dataListeners) {
                    try {
                        listener.onData(name);
                    } catch (RuntimeException e) {
                        Log.w(TAG, "data listener failed", e);
                    }
                }
            }
        });
    }

    private void fireJob(final Job job) {
        main.post(new Runnable() {
            @Override
            public void run() {
                for (JobListener listener : jobListeners) {
                    try {
                        listener.onJob(job);
                    } catch (RuntimeException e) {
                        Log.w(TAG, "job listener failed", e);
                    }
                }
            }
        });
    }

    // --------------------------------------------------------------- refresh

    public void loadPing(final Api.Callback callback) {
        api.get("/api/ping", new Api.Callback() {
            @Override
            public void onResult(JSONObject result, String error) {
                if (result != null) {
                    ping = result;
                }
                if (callback != null) {
                    callback.onResult(result, error);
                }
            }
        });
    }

    public void loadContainers(final Runnable done) {
        refreshingContainers = true;
        api.get("/api/containers", new Api.Callback() {
            @Override
            public void onResult(JSONObject result, String error) {
                refreshingContainers = false;
                if (result != null) {
                    containers = result.optJSONArray("containers");
                    if (containers == null) {
                        containers = new JSONArray();
                    }
                    fireData("containers");
                }
                if (done != null) {
                    done.run();
                }
            }
        });
    }

    public void loadDistros(final Runnable done) {
        api.get("/api/distros", new Api.Callback() {
            @Override
            public void onResult(JSONObject result, String error) {
                if (result != null) {
                    JSONArray list = result.optJSONArray("distros");
                    distros = list == null ? new JSONArray() : list;
                    fireData("distros");
                }
                if (done != null) {
                    done.run();
                }
            }
        });
        api.get("/api/mirrors", new Api.Callback() {
            @Override
            public void onResult(JSONObject result, String error) {
                if (result != null) {
                    JSONArray list = result.optJSONArray("providers");
                    providers = list == null ? new JSONArray() : list;
                    fireData("providers");
                }
            }
        });
    }

    public void loadDrive(final Runnable done) {
        api.get("/api/drive", new Api.Callback() {
            @Override
            public void onResult(JSONObject result, String error) {
                if (result != null) {
                    drive = result;
                    fireData("drive");
                }
                if (done != null) {
                    done.run();
                }
            }
        });
    }

    /** Creates the shared drive folder and, when asked, mirrors every container into it. */
    public void ensureDrive(boolean mountAll, final Api.Callback callback) {
        JSONObject body = new JSONObject();
        try {
            body.put("mount_all", mountAll);
        } catch (Exception ignored) {
        }
        api.postLong("/api/drive", body, new Api.Callback() {
            @Override
            public void onResult(JSONObject result, String error) {
                if (result != null) {
                    drive = result;
                    fireData("drive");
                }
                if (callback != null) {
                    callback.onResult(result, error);
                }
            }
        });
    }

    public void loadSettings(final Runnable done) {
        api.get("/api/settings", new Api.Callback() {
            @Override
            public void onResult(JSONObject result, String error) {
                if (result != null) {
                    settings = result;
                    fireData("settings");
                }
                if (done != null) {
                    done.run();
                }
            }
        });
    }

    public void saveSettings(JSONObject next, final Api.Callback callback) {
        api.post("/api/settings", next, new Api.Callback() {
            @Override
            public void onResult(JSONObject result, String error) {
                if (result != null) {
                    settings = result;
                    fireData("settings");
                }
                if (callback != null) {
                    callback.onResult(result, error);
                }
            }
        });
    }

    public JSONObject findContainer(String name) {
        for (int i = 0; i < containers.length(); i++) {
            JSONObject c = containers.optJSONObject(i);
            if (c != null && name.equals(c.optString("name"))) {
                return c;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ jobs

    public Job findJob(String name) {
        for (Job job : jobs) {
            if (job.name.equals(name)) {
                return job;
            }
        }
        return null;
    }

    public Job activeJob(String name) {
        for (Job job : jobs) {
            if (job.name.equals(name) && job.running) {
                return job;
            }
        }
        return null;
    }

    public List<Job> jobs() {
        return jobs;
    }

    public void clearFinishedJob(String name) {
        for (Job job : jobs) {
            if (job.name.equals(name) && !job.running) {
                jobs.remove(job);
                return;
            }
        }
    }

    /**
     * Starts an install unless a job for the same container name already exists.
     * The callback is invoked with the existing job in that case (never with a second job).
     */
    public void startInstall(String distro, String release, String name, String region,
                             final Api.Callback callback) {
        final Job existing = activeJob(name);
        if (existing != null) {
            if (callback != null) {
                JSONObject result = new JSONObject();
                try {
                    result.put("job", jobJson(existing));
                } catch (Exception ignored) {
                }
                callback.onResult(result, null);
            }
            return;
        }
        if (!starting.add(name)) {
            if (callback != null) {
                callback.onResult(null, "该容器的安装正在启动中");
            }
            return;
        }
        JSONObject body = new JSONObject();
        try {
            body.put("distro", distro);
            body.put("release", release);
            body.put("name", name);
            body.put("region", region);
            body.put("providers", new JSONArray());
        } catch (Exception ignored) {
        }
        api.post("/api/containers", body, new Api.Callback() {
            @Override
            public void onResult(JSONObject result, String error) {
                starting.remove(name);
                if (result == null) {
                    if (callback != null) {
                        callback.onResult(null, error);
                    }
                    return;
                }
                JSONObject json = result.optJSONObject("job");
                if (json == null) {
                    if (callback != null) {
                        callback.onResult(null, "引擎未返回安装任务");
                    }
                    return;
                }
                Job job = new Job();
                job.id = json.optString("id");
                job.name = json.optString("name", name);
                job.distro = json.optString("distro", distro);
                job.release = json.optString("release", release);
                job.stage = json.optString("stage", "queued");
                job.running = json.optBoolean("running", true);
                job.updated = System.currentTimeMillis();
                jobs.add(job);
                if (callback != null) {
                    callback.onResult(result, null);
                }
                fireJob(job);
                pollJob(job);
            }
        });
    }

    private JSONObject jobJson(Job job) {
        JSONObject json = new JSONObject();
        try {
            json.put("id", job.id);
            json.put("name", job.name);
            json.put("distro", job.distro);
            json.put("release", job.release);
            json.put("stage", job.stage);
            json.put("done", job.done);
            json.put("total", job.total);
            json.put("running", job.running);
            json.put("error", job.error);
        } catch (Exception ignored) {
        }
        return json;
    }

    private void pollJob(final Job job) {
        if (!job.running) {
            return;
        }
        main.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (!job.running) {
                    return;
                }
                api.get("/api/jobs/" + job.id, new Api.Callback() {
                    @Override
                    public void onResult(JSONObject result, String error) {
                        if (result != null) {
                            job.failures = 0;
                            job.stage = result.optString("stage", job.stage);
                            job.done = result.optLong("done", job.done);
                            job.total = result.optLong("total", job.total);
                            job.error = result.optString("error", job.error);
                            job.running = result.optBoolean("running", false);
                            job.updated = System.currentTimeMillis();
                            JSONArray logs = result.optJSONArray("logs");
                            job.logs.clear();
                            if (logs != null) {
                                for (int i = 0; i < logs.length(); i++) {
                                    job.logs.add(logs.optString(i));
                                }
                            }
                        } else if (error != null && error.contains("job not found")) {
                            job.running = false;
                            job.error = "任务不存在，可能引擎已重启";
                        } else {
                            job.failures++;
                            if (job.failures >= 8) {
                                job.running = false;
                                job.error = "无法连接容器引擎，安装状态未知";
                            }
                        }
                        fireJob(job);
                        if (job.running) {
                            pollJob(job);
                        } else {
                            if (job.error == null || job.error.isEmpty()) {
                                loadContainers(null);
                            }
                            jobs.remove(job);
                            fireJob(job);
                        }
                    }
                });
            }
        }, 700);
    }

    // --------------------------------------------------------------- actions

    public void containerAction(String name, String action, JSONObject body, final Api.Callback callback) {
        // Container names can hold characters that break a URL path — '#' truncates
        // it, '?' starts a query — so escape the path segment before interpolating.
        String safe = android.net.Uri.encode(name);
        String path = "/api/containers/" + safe + "/" + action;
        if ("remove".equals(action)) {
            api.delete("/api/containers/" + safe + "?force=1", callback);
            return;
        }
        if ("check".equals(action)) {
            api.get("/api/containers/" + safe + "/check?deep=0&packages=0", callback);
            return;
        }
        if ("mt".equals(action) || "drive".equals(action)) {
            // Mirroring a filesystem can take minutes; the default 20s read
            // timeout made the app report "timeout" while the engine was still
            // copying. Give this one call a long budget.
            api.postLong(path, body, callback);
            return;
        }
        api.post(path, body == null ? new JSONObject() : body, callback);
    }

    public void ready(String name, Api.Callback callback) {
        api.get("/api/containers/" + android.net.Uri.encode(name) + "/ready", callback);
    }

    public boolean isRefreshingContainers() {
        return refreshingContainers;
    }
}
