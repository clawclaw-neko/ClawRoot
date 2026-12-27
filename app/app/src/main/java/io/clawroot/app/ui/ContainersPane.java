package io.clawroot.app.ui;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import io.clawroot.app.App;
import io.clawroot.app.MainActivity;
import io.clawroot.app.R;

/** Home workspace: a hero summary, shared-drive shortcut and the container cards. */
public final class ContainersPane {

    private final MainActivity host;
    private final ScrollView root;
    private final LinearLayout list;
    private final TextView summary;

    public ContainersPane(MainActivity host) {
        this.host = host;
        final Context ctx = host;

        LinearLayout content = Ui.column(ctx);

        // ---------------------------------------------------------------- hero
        LinearLayout hero = Ui.column(ctx);
        GradientDrawable heroBg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                Ui.DARK ? new int[]{0xFF1B2333, 0xFF11161F} : new int[]{0xFFFFFFFF, 0xFFF1EDE4});
        heroBg.setCornerRadius(Ui.dp(ctx, 26));
        heroBg.setStroke(Ui.dp(ctx, 1), Ui.LINE);
        hero.setBackground(heroBg);
        hero.setPadding(Ui.dp(ctx, 18), Ui.dp(ctx, 18), Ui.dp(ctx, 18), Ui.dp(ctx, 18));
        hero.setElevation(Ui.dp(ctx, 2));

        LinearLayout heroTop = Ui.row(ctx);
        TextView title = Ui.text(ctx, "你的 Linux 工作区", 12, Ui.MUTED, true);
        heroTop.addView(title, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        summary = Ui.text(ctx, "0 个容器", 12, Ui.ACCENT, true);
        heroTop.addView(summary);
        hero.addView(heroTop);
        hero.addView(Ui.spacer(ctx, 8));

        TextView big = Ui.text(ctx, "在口袋里运行完整的 Linux", 22, Ui.INK, true);
        hero.addView(big);
        hero.addView(Ui.text(ctx, "无需 root · 国内镜像优先 · 终端、文件与工具箱一体", 12, Ui.MUTED, false));
        hero.addView(Ui.spacer(ctx, 14));
        TextView cta = Ui.button(ctx, "＋ 安装新发行版", true);
        cta.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                host.showTab(MainActivity.TAB_INSTALL);
            }
        });
        hero.addView(cta);

        content.addView(hero);
        content.addView(Ui.spacer(ctx, 12));

        // --------------------------------------------------------------- drive
        LinearLayout driveCard = Ui.card(ctx);
        LinearLayout driveRow = Ui.row(ctx);
        TextView driveIcon = Ui.icon(ctx, "⛁", Ui.ACCENT2);
        driveIcon.setBackground(Ui.rounded(ctx, Ui.CARD_HI, Ui.LINE, 12));
        driveIcon.setPadding(Ui.dp(ctx, 9), Ui.dp(ctx, 5), Ui.dp(ctx, 9), Ui.dp(ctx, 5));
        driveRow.addView(driveIcon);
        LinearLayout driveText = Ui.column(ctx);
        LinearLayout.LayoutParams dtp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        dtp.leftMargin = Ui.dp(ctx, 12);
        driveText.addView(Ui.text(ctx, "共享盘", 14, Ui.INK, true));
        TextView driveSub = Ui.text(ctx, "打开应用后自动准备，在系统文件管理器中可见", 11, Ui.MUTED, false);
        driveSub.setSingleLine(true);
        driveText.addView(driveSub);
        driveRow.addView(driveText, dtp);
        driveCard.addView(driveRow);
        LinearLayout driveActions = Ui.row(ctx);
        driveActions.setPadding(0, Ui.dp(ctx, 12), 0, 0);
        TextView openDrive = Ui.button(ctx, "打开文件管理器", false);
        openDrive.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                host.openDriveFolder();
            }
        });
        TextView sync = Ui.button(ctx, "同步容器", false);
        sync.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                host.refreshDrive();
                host.toast("正在同步共享盘…");
            }
        });
        LinearLayout.LayoutParams dap = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        dap.rightMargin = Ui.dp(ctx, 8);
        driveActions.addView(openDrive, dap);
        driveActions.addView(sync, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        driveCard.addView(driveActions);
        content.addView(driveCard);
        content.addView(Ui.spacer(ctx, 14));

        TextView listTitle = Ui.label(ctx, "已安装的容器");
        content.addView(listTitle);
        content.addView(Ui.spacer(ctx, 8));

        list = Ui.column(ctx);
        content.addView(list, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        root = Ui.scroller(ctx, content);
        App.get().addDataListener(new App.DataListener() {
            @Override
            public void onData(String what) {
                if ("containers".equals(what) || "distros".equals(what) || "drive".equals(what)) {
                    refresh();
                }
            }
        });
    }

    public View view() {
        return root;
    }

    public void refresh() {
        App app = App.get();
        Context ctx = host;
        list.removeAllViews();
        JSONArray containers = app.containers;
        summary.setText(containers.length() + " 个容器");
        if (containers.length() == 0) {
            LinearLayout empty = Ui.card(ctx);
            empty.addView(Ui.text(ctx, "还没有容器", 17, Ui.INK, true));
            empty.addView(Ui.spacer(ctx, 4));
            empty.addView(Ui.text(ctx, "从 Alpine、Debian 或 Arch 开始，安装完成后即可打开终端。",
                    12, Ui.MUTED, false));
            TextView go = Ui.button(ctx, "去安装", true);
            go.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    host.showTab(MainActivity.TAB_INSTALL);
                }
            });
            LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            gp.topMargin = Ui.dp(ctx, 12);
            empty.addView(go, gp);
            list.addView(empty);
            return;
        }
        for (int i = 0; i < containers.length(); i++) {
            JSONObject container = containers.optJSONObject(i);
            if (container != null) {
                list.addView(buildCard(container));
                list.addView(Ui.spacer(ctx, 12));
            }
        }
    }

    private View buildCard(final JSONObject container) {
        Context ctx = host;
        String name = container.optString("name");
        String distro = container.optString("distro");
        JSONObject meta = distroInfo(distro);
        int color = color(meta.optString("color", "#FF8A3D"));
        String icon = meta.optString("icon", name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase());

        LinearLayout card = Ui.card(ctx);
        // thin accent rail at the top of each card
        View rail = new View(ctx);
        rail.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{color, Ui.ACCENT2}));
        LinearLayout.LayoutParams railParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(ctx, 3));
        railParams.bottomMargin = Ui.dp(ctx, 12);
        card.addView(rail, railParams);

        LinearLayout top = Ui.row(ctx);
        int badgeSize = Ui.dp(ctx, 46);
        int drawable = distroDrawable(distro);
        if (drawable != 0) {
            android.widget.ImageView iv = new android.widget.ImageView(ctx);
            iv.setImageResource(drawable);
            iv.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
            top.addView(iv, new LinearLayout.LayoutParams(badgeSize, badgeSize));
        } else {
            TextView badgeIcon = Ui.text(ctx, icon, 17, 0xFFFFFFFF, true);
            badgeIcon.setGravity(Gravity.CENTER);
            badgeIcon.setBackground(Ui.rounded(ctx, color, 0, 14));
            top.addView(badgeIcon, new LinearLayout.LayoutParams(badgeSize, badgeSize));
        }

        LinearLayout info = Ui.column(ctx);
        LinearLayout.LayoutParams infoParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        infoParams.leftMargin = Ui.dp(ctx, 12);
        info.addView(Ui.text(ctx, name, 18, Ui.INK, true));
        String sub = container.optString("title", distro) + " " + container.optString("release")
                + " · " + container.optString("arch") + " · "
                + container.optString("total_size_human", "?");
        info.addView(Ui.text(ctx, sub, 11, Ui.MUTED, false));
        top.addView(info, infoParams);

        boolean running = container.optBoolean("running", false);
        TextView badge = Ui.badge(ctx, running ? "运行中" : "已停止", running ? Ui.GOOD : Ui.MUTED);
        top.addView(badge);
        card.addView(top);

        LinearLayout actions = Ui.row(ctx);
        actions.setPadding(0, Ui.dp(ctx, 14), 0, 0);
        TextView terminal = Ui.button(ctx, "终端", true);
        terminal.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                host.openTerminal(container.optString("name"));
            }
        });
        TextView files = Ui.button(ctx, "文件", false);
        files.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                host.openFiles(container.optString("name"));
            }
        });
        TextView tools = Ui.button(ctx, "工具箱", false);
        tools.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                host.openTools(container.optString("name"));
            }
        });
        TextView more = Ui.button(ctx, "更多", false);
        more.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                ContainerActions.open(host, container);
            }
        });
        LinearLayout.LayoutParams actionParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        actionParams.rightMargin = Ui.dp(ctx, 6);
        actions.addView(terminal, actionParams);
        LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        p2.rightMargin = Ui.dp(ctx, 6);
        actions.addView(files, p2);
        LinearLayout.LayoutParams p3 = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        p3.rightMargin = Ui.dp(ctx, 6);
        actions.addView(tools, p3);
        actions.addView(more, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(actions);
        return card;
    }

    public static int distroDrawable(String distroId) {
        if (distroId == null) {
            return 0;
        }
        switch (distroId) {
            case "alpine": return R.drawable.ic_distro_alpine;
            case "archlinux": return R.drawable.ic_distro_arch;
            case "debian": return R.drawable.ic_distro_debian;
            case "ubuntu": return R.drawable.ic_distro_ubuntu;
            case "kali": return R.drawable.ic_distro_kali;
            case "fedora": return R.drawable.ic_distro_fedora;
            case "centos": return R.drawable.ic_distro_centos;
            case "almalinux": return R.drawable.ic_distro_almalinux;
            case "rockylinux": return R.drawable.ic_distro_rockylinux;
            case "oracle": return R.drawable.ic_distro_oracle;
            case "openeuler": return R.drawable.ic_distro_openeuler;
            case "opensuse": return R.drawable.ic_distro_opensuse;
            case "devuan": return R.drawable.ic_distro_devuan;
            case "voidlinux": return R.drawable.ic_distro_void;
            case "nixos": return R.drawable.ic_distro_nixos;
            case "openwrt": return R.drawable.ic_distro_openwrt;
            case "alt": return R.drawable.ic_distro_alt;
            case "busybox": return R.drawable.ic_distro_busybox;
            case "msys2": return R.drawable.ic_distro_msys2;
        }
        return 0;
    }

    private JSONObject distroInfo(String id) {
        App app = App.get();
        for (int i = 0; i < app.distros.length(); i++) {
            JSONObject d = app.distros.optJSONObject(i);
            if (d != null && id.equals(d.optString("id"))) {
                return d;
            }
        }
        return new JSONObject();
    }

    private int color(String hex) {
        try {
            return 0xFF000000 | Integer.parseInt(hex.replace("#", ""), 16);
        } catch (Exception e) {
            return Ui.ACCENT;
        }
    }
}
