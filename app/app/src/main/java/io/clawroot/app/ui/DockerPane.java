package io.clawroot.app.ui;

import android.content.Intent;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import io.clawroot.app.App;
import io.clawroot.app.MainActivity;

/**
 * Docker environment workspace.
 *
 * <p>The Android app runs Docker inside the Podroid QEMU VM; Linux and
 * Windows continue to use Docker Engine natively. The VM resources are
 * downloaded from Podroid's release on first use and executed locally.</p>
 */
public final class DockerPane {

    private final MainActivity host;
    private final ScrollView root;
    private final LinearLayout content;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean pollScheduled;

    public DockerPane(final MainActivity host) {
        this.host = host;
        content = Ui.column(host);
        root = Ui.scroller(host, content);
        renderLoading();
        load();
    }

    public View view() {
        return root;
    }

    public void refresh() {
        load();
    }

    private void load() {
        App.get().api.get("/api/vm", new io.clawroot.app.Api.Callback() {
            @Override
            public void onResult(final JSONObject vm, final String vmError) {
                App.get().api.get("/api/docker", new io.clawroot.app.Api.Callback() {
                    @Override
                    public void onResult(JSONObject status, String error) {
                        if (error != null) {
                            renderError(error);
                        } else {
                            render(status, vmError == null ? vm : null);
                        }
                    }
                });
            }
        });
    }

    private void renderLoading() {
        content.removeAllViews();
        content.addView(Ui.text(host, "Docker 环境", 22, Ui.INK, true));
        content.addView(Ui.spacer(host, 10));
        content.addView(Ui.text(host, "正在读取 Docker 环境信息…", 12, Ui.MUTED, false));
    }

    private void renderError(String error) {
        content.removeAllViews();
        content.addView(Ui.text(host, "Docker 环境", 22, Ui.INK, true));
        content.addView(Ui.spacer(host, 4));
        content.addView(Ui.text(host, "Android 端使用内置 Podroid/QEMU 虚拟机运行本地 Docker；" +
                "Linux、Windows 使用 Docker Engine。", 12, Ui.MUTED, false));
        content.addView(Ui.spacer(host, 14));

        LinearLayout card = Ui.card(host);
        card.addView(Ui.text(host, "无法读取引擎信息", 14, Ui.INK, true));
        card.addView(Ui.spacer(host, 6));
        card.addView(Ui.text(host, error == null ? "未知错误" : error, 12, Ui.WARN, false));
        final TextView retry = Ui.button(host, "重试", false);
        retry.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                load();
            }
        });
        LinearLayout.LayoutParams retryParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        retryParams.topMargin = Ui.dp(host, 10);
        card.addView(retry, retryParams);
        content.addView(card);
        content.addView(Ui.spacer(host, 12));
        renderGuideCard(fallbackGuide());
        renderDocButton();
    }

    private void render(JSONObject status, JSONObject vm) {
        content.removeAllViews();
        content.addView(Ui.text(host, "Docker 环境", 22, Ui.INK, true));
        content.addView(Ui.spacer(host, 4));
        content.addView(Ui.text(host, "Android 端使用内置 Podroid/QEMU 虚拟机运行本地 Docker；" +
                "Linux、Windows 使用 Docker Engine。", 12, Ui.MUTED, false));
        content.addView(Ui.spacer(host, 14));

        if (vm != null) {
            renderVmCard(vm);
            content.addView(Ui.spacer(host, 12));
        }

        JSONArray guide = status == null ? null : status.optJSONArray("guide");
        renderGuideCard(guide);
        content.addView(Ui.spacer(host, 12));

        LinearLayout footer = Ui.card(host);
        footer.addView(Ui.text(host, "其他平台", 14, Ui.INK, true));
        footer.addView(Ui.spacer(host, 6));
        footer.addView(Ui.text(host, "Windows 版使用 WSL Docker Engine 或 Docker Desktop；" +
                "Linux 版使用宿主 Docker Engine。", 12, Ui.MUTED, false));
        content.addView(footer);
        content.addView(Ui.spacer(host, 12));
        renderDocButton();

        if (vm != null) {
            String phase = vm.optString("phase", "");
            if ("downloading".equals(phase) || "extracting".equals(phase)
                    || "starting".equals(phase) || "stopping".equals(phase)) {
                schedulePoll();
            }
        }
    }

    private void renderVmCard(final JSONObject vm) {
        LinearLayout card = Ui.card(host);
        card.addView(Ui.text(host, "本地 Docker VM（Podroid / QEMU）", 14, Ui.INK, true));
        card.addView(Ui.spacer(host, 6));
        card.addView(Ui.text(host, "使用 Podroid v1.3.0 的 QEMU 内核与 Alpine rootfs（内含 Docker、Podman、LXC）；" +
                "首次使用需要下载约 310 MB，之后离线启动。", 12, Ui.MUTED, false));

        boolean supported = vm.optBoolean("supported", false);
        boolean installed = vm.optBoolean("installed", false);
        boolean running = vm.optBoolean("running", false);
        boolean ready = vm.optBoolean("ready", false);
        String phase = vm.optString("phase", "");
        String message = vm.optString("message", "");
        String error = vm.optString("error", "");

        card.addView(Ui.spacer(host, 8));
        if (!supported) {
            card.addView(Ui.text(host, "此构建未启用 Android VM 支持。", 12, Ui.MUTED, false));
            content.addView(card);
            return;
        }

        if (!installed) {
            if ("downloading".equals(phase)) {
                int progress = vm.optInt("progress", 0);
                long done = vm.optLong("downloaded", 0);
                long total = vm.optLong("total", 0);
                card.addView(Ui.text(host, "正在下载 VM 资源… " + progress + "%" +
                        (total > 0 ? "（" + human(done) + " / " + human(total) + "）" : ""),
                        12, Ui.GOOD, true));
            } else if ("extracting".equals(phase)) {
                card.addView(Ui.text(host, "正在解压 QEMU、内核与 Alpine rootfs…", 12, Ui.GOOD, true));
            } else if ("error".equals(phase)) {
                card.addView(Ui.text(host, "准备失败", 12, Ui.BAD, true));
                if (!error.isEmpty()) {
                    card.addView(Ui.mono(host, error, 10, Ui.MUTED));
                }
            } else {
                card.addView(Ui.text(host, message.isEmpty()
                        ? "首次使用需要下载 Podroid v1.3.0 的 VM 资源。" : message, 12, Ui.MUTED, false));
            }
            TextView prepare = Ui.button(host, "error".equals(phase) ? "重试准备" : "准备 VM 资源", false);
            prepare.setEnabled(!"downloading".equals(phase) && !"extracting".equals(phase));
            prepare.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    postVm("/api/vm/install");
                }
            });
            addButton(card, prepare);
        } else {
            if (message.isEmpty()) {
                if (error.isEmpty()) {
                    message = running ? "VM 正在启动或已运行。" : "VM 已准备，可以启动。";
                } else {
                    message = error;
                }
            }
            card.addView(Ui.text(host, message, 12, "error".equals(phase) ? Ui.BAD : Ui.MUTED,
                    "error".equals(phase) || running));
            if (!error.isEmpty() && !message.contains(error)) {
                card.addView(Ui.spacer(host, 4));
                card.addView(Ui.mono(host, error, 10, Ui.MUTED));
            }
            if (ready) {
                card.addView(Ui.spacer(host, 8));
                card.addView(Ui.text(host, "登录：root / podroid；登录后运行 docker ps。", 12,
                        Ui.MUTED, false));
            }

            LinearLayout row = Ui.row(host);
            row.setPadding(0, Ui.dp(host, 10), 0, 0);
            if (running) {
                TextView stop = Ui.button(host, "停止 VM", false);
                stop.setEnabled(!"stopping".equals(phase));
                stop.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        postVm("/api/vm/stop");
                    }
                });
                addRowButton(row, stop);
                if (ready) {
                    TextView terminal = Ui.button(host, "打开 Docker 终端", true);
                    terminal.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            host.startActivity(new Intent(host, TerminalActivity.class)
                                    .putExtra(TerminalActivity.EXTRA_NAME, TerminalActivity.VM_NAME));
                        }
                    });
                    addRowButton(row, terminal);
                }
            } else {
                TextView start = Ui.button(host, phase.equals("error") ? "重试启动" : "启动 VM", true);
                start.setEnabled(!"starting".equals(phase) && !"stopping".equals(phase));
                start.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        postVm("/api/vm/start");
                    }
                });
                addRowButton(row, start);
            }
            if (row.getChildCount() > 0) {
                card.addView(row);
            }
        }

        card.addView(Ui.spacer(host, 8));
        TextView source = Ui.button(host, "Podroid 项目与许可证", false);
        source.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    host.startActivity(new Intent(Intent.ACTION_VIEW,
                            Uri.parse("https://github.com/ExTV/Podroid")));
                } catch (Exception e) {
                    Ui.toast(host, "无法打开浏览器：" + e.getMessage());
                }
            }
        });
        addButton(card, source);
        content.addView(card);
    }

    private void addButton(LinearLayout parent, TextView button) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = Ui.dp(host, 8);
        parent.addView(button, params);
    }

    private void addRowButton(LinearLayout row, TextView button) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        params.rightMargin = Ui.dp(host, 6);
        row.addView(button, params);
    }

    private void postVm(final String path) {
        App.get().api.post(path, new JSONObject(), new io.clawroot.app.Api.Callback() {
            @Override
            public void onResult(JSONObject result, String error) {
                if (error != null && !error.isEmpty()) {
                    Ui.toast(host, error);
                }
                load();
            }
        });
    }

    private void schedulePoll() {
        if (pollScheduled) {
            return;
        }
        pollScheduled = true;
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                pollScheduled = false;
                if (!host.isFinishing()) {
                    load();
                }
            }
        }, 1000);
    }

    private String human(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        if (bytes < 1024 * 1024) {
            return String.format(java.util.Locale.US, "%.1f KB", bytes / 1024.0);
        }
        if (bytes < 1024 * 1024 * 1024) {
            return String.format(java.util.Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0));
        }
        return String.format(java.util.Locale.US, "%.1f GB", bytes / (1024.0 * 1024.0 * 1024.0));
    }

    private void renderGuideCard(JSONArray guide) {
        LinearLayout card = Ui.card(host);
        card.addView(Ui.text(host, "远程 Docker / CLI", 14, Ui.INK, true));
        if (guide == null || guide.length() == 0) {
            card.addView(Ui.spacer(host, 6));
            card.addView(Ui.text(host, "也可以在一台 Linux 或 Windows 主机上运行 Docker，再让 Android 上的 Docker CLI 连接过去。",
                    12, Ui.MUTED, false));
        } else {
            for (int i = 0; i < guide.length(); i++) {
                card.addView(Ui.spacer(host, 6));
                card.addView(Ui.text(host, guide.optString(i), 12, Ui.MUTED, false));
            }
        }
        content.addView(card);
    }

    private void renderDocButton() {
        final TextView docs = Ui.button(host, "打开 Docker 官方安装文档", false);
        docs.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    Intent intent = new Intent(Intent.ACTION_VIEW,
                            Uri.parse("https://docs.docker.com/engine/install/"));
                    host.startActivity(intent);
                } catch (Exception e) {
                    Ui.toast(host, "无法打开浏览器：" + e.getMessage());
                }
            }
        });
        content.addView(docs);
    }

    private JSONArray fallbackGuide() {
        JSONArray out = new JSONArray();
        out.put("Android 端也可以直接使用本页的本地 Docker VM；远程方案适合需要连接服务器 Docker 的场景。");
        out.put("在 Linux 或 Windows 主机上安装 Docker Engine / Docker Desktop，再让 Android 上的 Docker CLI 连接过去。");
        out.put("不要将 Docker 的 2375 端口直接暴露到公网；优先使用 SSH 隧道或 TLS。");
        out.put("连接示例：export DOCKER_HOST=tcp://<主机IP>:2375，然后运行 docker ps。");
        out.put("SSH 隧道示例：ssh -L 2375:localhost:2375 user@主机，然后运行 docker -H tcp://127.0.0.1:2375 ps。");
        return out;
    }
}
