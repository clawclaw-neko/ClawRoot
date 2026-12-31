package io.clawroot.app.ui;

import android.content.Intent;
import android.net.Uri;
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
 * <p>Ordinary Android/Termux apps cannot run a Docker daemon, so this pane
 * gives the user honest constraints plus the Docker CLI / remote-host path.
 * It also offers the local-VM route through Podroid (a separate QEMU/UML
 * Alpine VM app). The engine supplies the remote guide.</p>
 */
public final class DockerPane {

    private final MainActivity host;
    private final ScrollView root;
    private final LinearLayout content;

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
        App.get().api.get("/api/docker", new io.clawroot.app.Api.Callback() {
            @Override
            public void onResult(JSONObject result, String error) {
                if (error != null) {
                    renderError(error);
                } else {
                    render(result);
                }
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
        content.addView(Ui.text(host, "普通 Android / Termux 应用无法运行 Docker 引擎；" +
                "推荐通过 Docker CLI 连接 Windows 或 Linux 主机上的 Docker。", 12, Ui.MUTED, false));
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
        renderPodroidCard();
        renderGuideCard(fallbackGuide());
        renderDocButton();
    }

    private void render(JSONObject status) {
        content.removeAllViews();
        content.addView(Ui.text(host, "Docker 环境", 22, Ui.INK, true));
        content.addView(Ui.spacer(host, 4));
        content.addView(Ui.text(host, "Android 端可通过远程 Docker 使用，也可参考 Podroid 的虚拟机方案运行本地 Docker。", 12, Ui.MUTED, false));
        content.addView(Ui.spacer(host, 14));

        String message = status == null ? "" : status.optString("message", "");
        if (message.isEmpty()) {
            message = "普通 Android / Termux 应用无法运行 Docker 引擎";
        }
        LinearLayout warn = Ui.card(host);
        warn.addView(Ui.text(host, message, 14, Ui.INK, true));
        warn.addView(Ui.spacer(host, 6));
        warn.addView(Ui.text(host, "Docker daemon 需要内核级 namespace/cgroup 权限；普通 proot 容器无法提供。", 12, Ui.MUTED, false));
        content.addView(warn);
        content.addView(Ui.spacer(host, 12));

        JSONArray guide = status == null ? null : status.optJSONArray("guide");
        renderGuideCard(guide);
        content.addView(Ui.spacer(host, 12));

        LinearLayout footer = Ui.card(host);
        footer.addView(Ui.text(host, "其他平台", 14, Ui.INK, true));
        footer.addView(Ui.spacer(host, 6));
        footer.addView(Ui.text(host, "Windows 版可在 Docker 页安装 WSL Docker Engine 或 Docker Desktop；" +
                "Linux 版可在 Docker 页安装宿主 Docker Engine。", 12, Ui.MUTED, false));
        content.addView(footer);
        content.addView(Ui.spacer(host, 12));
        renderPodroidCard();
        renderDocButton();
    }

    private void renderPodroidCard() {
        LinearLayout card = Ui.card(host);
        card.addView(Ui.text(host, "本地 Docker（Podroid 方案）", 14, Ui.INK, true));
        card.addView(Ui.spacer(host, 6));
        card.addView(Ui.text(host, "Android 本地 Docker 需要独立的 Linux 虚拟机。Podroid 是另一个开源应用（GPLv2），" +
                "使用免 root 的 QEMU/UML 后端运行 Alpine VM，并预装 Docker、Podman 和 LXC。", 12, Ui.MUTED, false));
        final TextView button = Ui.button(host, podroidInstalled() ? "打开 Podroid" : "获取 Podroid（GitHub）", false);
        button.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openPodroidOrDownload();
            }
        });
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = Ui.dp(host, 10);
        card.addView(button, params);
        content.addView(card);
        content.addView(Ui.spacer(host, 12));
    }

    private boolean podroidInstalled() {
        try {
            if (host.getPackageManager().getLaunchIntentForPackage("com.excp.podroid") != null) {
                return true;
            }
            return host.getPackageManager().getLaunchIntentForPackage("com.excp.podroid.debug") != null;
        } catch (Exception e) {
            return false;
        }
    }

    private void openPodroidOrDownload() {
        try {
            Intent launch = host.getPackageManager().getLaunchIntentForPackage("com.excp.podroid");
            if (launch == null) {
                launch = host.getPackageManager().getLaunchIntentForPackage("com.excp.podroid.debug");
            }
            if (launch != null) {
                host.startActivity(launch);
                return;
            }
        } catch (Exception ignored) {
        }
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://github.com/ExTV/Podroid/releases/latest"));
            host.startActivity(intent);
        } catch (Exception e) {
            Ui.toast(host, "无法打开 Podroid 下载页：" + e.getMessage());
        }
    }

    private void renderGuideCard(JSONArray guide) {
        LinearLayout card = Ui.card(host);
        card.addView(Ui.text(host, "Docker CLI / 远程主机", 14, Ui.INK, true));
        if (guide == null || guide.length() == 0) {
            card.addView(Ui.spacer(host, 6));
            card.addView(Ui.text(host, "请在 Windows 或 Linux 主机上运行 Docker，并在 Android 端使用远程 Docker CLI。", 12, Ui.MUTED, false));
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
        out.put("普通 Android / Termux 的 proot 环境无法运行 Docker 引擎；Docker 需要内核级的 namespace 和 cgroup 权限。");
        out.put("推荐方案：在一台 Linux 或 Windows 主机上安装 Docker Engine / Docker Desktop，再让 Android 上的 Docker CLI 连接过去。");
        out.put("不要将 Docker 的 2375 端口直接暴露到公网；优先使用 SSH 隧道或 TLS。");
        out.put("连接示例：export DOCKER_HOST=tcp://<主机IP>:2375，然后运行 docker ps。");
        out.put("SSH 隧道示例：ssh -L 2375:localhost:2375 user@主机，然后运行 docker -H tcp://127.0.0.1:2375 ps。");
        return out;
    }
}
