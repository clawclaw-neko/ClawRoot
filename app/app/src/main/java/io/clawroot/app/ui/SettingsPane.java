package io.clawroot.app.ui;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import io.clawroot.app.App;
import io.clawroot.app.AppSettings;
import io.clawroot.app.Backgrounds;
import io.clawroot.app.Battery;
import io.clawroot.app.Bootstrap;
import io.clawroot.app.MainActivity;
import io.clawroot.app.Updater;

/** Rebuilt settings: a single scroll of grouped cards with a warm new visual language. */
public final class SettingsPane {

    private final MainActivity host;
    private final ScrollView root;
    private final LinearLayout form;

    public SettingsPane(MainActivity host) {
        this.host = host;
        final Context ctx = host;

        LinearLayout content = Ui.column(ctx);
        content.addView(Ui.text(ctx, "设置", 22, Ui.INK, true));
        content.addView(Ui.text(ctx, "外观、后台保活、共享盘、容器与引擎", 12, Ui.MUTED, false));
        content.addView(Ui.spacer(ctx, 14));

        form = Ui.column(ctx);
        content.addView(form);
        root = Ui.scroller(ctx, content);

        App.get().addDataListener(new App.DataListener() {
            @Override
            public void onData(String what) {
                if ("settings".equals(what) || "containers".equals(what) || "drive".equals(what)) {
                    render();
                }
            }
        });
    }

    public View view() {
        return root;
    }

    public void refresh() {
        render();
    }

    private void render() {
        Context ctx = host;
        form.removeAllViews();
        renderAppearance(ctx);
        renderBackgroundAndDrive(ctx);
        renderContainer(ctx);
        renderNetwork(ctx);
        if (App.get().settings != null) {
            renderDiagnostics(ctx);
        }
        renderAbout(ctx);
        Anim.staggered(form);
    }

    // ------------------------------------------------------- appearance

    private void renderAppearance(Context ctx) {
        LinearLayout card = Ui.card(ctx);
        card.addView(Ui.label(ctx, "外观"));
        card.addView(Ui.spacer(ctx, 8));
        card.addView(Ui.text(ctx, "主题", 14, Ui.INK, true));
        card.addView(Ui.text(ctx, "ClawRoot 现在提供完整的浅色与深色界面。", 11, Ui.MUTED, false));

        final String[] values = {"system", "dark", "light"};
        final String[] labels = {"跟随系统", "深色", "浅色"};
        final String current = AppSettings.themeMode();
        LinearLayout row = Ui.row(ctx);
        row.setPadding(0, Ui.dp(ctx, 10), 0, 0);
        for (int i = 0; i < values.length; i++) {
            final String value = values[i];
            TextView chip = Ui.chip(ctx, labels[i], value.equals(current));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            p.rightMargin = i == values.length - 1 ? 0 : Ui.dp(ctx, 6);
            row.addView(chip, p);
            Anim.press(chip, new Runnable() {
                @Override
                public void run() {
                    AppSettings.setThemeMode(host, value);
                    pushTheme(value);
                    Ui.applyTheme(host);
                    host.onAppearanceChanged();
                }
            });
        }
        card.addView(row);
        card.addView(Ui.spacer(ctx, 12));

        // wallpaper (no blur, just a contained image under the scrim)
        card.addView(Ui.text(ctx, "背景图", 14, Ui.INK, true));
        card.addView(Ui.text(ctx, Backgrounds.hasCustom(ctx)
                        ? "已设置自定义背景；主页会以柔和遮罩展示。" : "当前使用 ClawRoot 原生渐变背景。",
                11, Ui.MUTED, false));
        LinearLayout bgRow = Ui.row(ctx);
        bgRow.setPadding(0, Ui.dp(ctx, 10), 0, 0);
        TextView pick = Ui.button(ctx, "从相册选择", true);
        pick.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                host.pickBackground();
            }
        });
        TextView clear = Ui.button(ctx, "移除背景", false);
        clear.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Backgrounds.clear(host);
                host.applyCustomBackdrop();
                render();
                host.toast("已移除背景");
            }
        });
        LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        p1.rightMargin = Ui.dp(ctx, 8);
        bgRow.addView(pick, p1);
        bgRow.addView(clear, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(bgRow);
        form.addView(card);
        form.addView(Ui.spacer(ctx, 12));
    }

    private void pushTheme(String mode) {
        App app = App.get();
        if (app.settings == null) {
            return;
        }
        try {
            JSONObject next = new JSONObject(app.settings.toString());
            next.put("theme", mode);
            app.saveSettings(next, null);
        } catch (Exception ignored) {
        }
    }

    // ------------------------------------------------ background + drive

    private void renderBackgroundAndDrive(Context ctx) {
        // battery optimisation / keep-alive
        LinearLayout battery = Ui.card(ctx);
        battery.addView(Ui.label(ctx, "后台保活"));
        battery.addView(Ui.spacer(ctx, 8));
        LinearLayout statusRow = Ui.row(ctx);
        LinearLayout statusText = Ui.column(ctx);
        statusText.addView(Ui.text(ctx, "忽略电池优化", 14, Ui.INK, true));
        boolean ignoring = Battery.isIgnoring(ctx);
        TextView status = Ui.text(ctx, Battery.statusLabel(ctx), 11, ignoring ? Ui.GOOD : Ui.WARN, true);
        statusText.addView(status);
        statusRow.addView(statusText, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView enable = Ui.button(ctx, ignoring ? "已允许" : "去开启", !ignoring);
        enable.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Battery.requestIgnore(host);
                host.getWindow().getDecorView().postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        render();
                    }
                }, 900);
            }
        });
        statusRow.addView(enable);
        battery.addView(statusRow);
        LinearLayout batteryActions = Ui.row(ctx);
        batteryActions.setPadding(0, Ui.dp(ctx, 10), 0, 0);
        TextView settingsBtn = Ui.button(ctx, "系统电池设置", false);
        settingsBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Battery.openBatterySettings(host);
            }
        });
        batteryActions.addView(settingsBtn, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        battery.addView(batteryActions);
        battery.addView(Ui.spacer(ctx, 6));
        battery.addView(Ui.text(ctx, "ClawRoot 使用前台服务运行容器引擎；允许忽略电池优化可避免厂商后台清理。",
                11, Ui.MUTED, false));
        form.addView(battery);
        form.addView(Ui.spacer(ctx, 12));

        // shared drive
        LinearLayout drive = Ui.card(ctx);
        drive.addView(Ui.label(ctx, "共享盘"));
        drive.addView(Ui.spacer(ctx, 8));
        JSONObject driveState = App.get().drive;
        boolean writable = driveState != null && driveState.optBoolean("writable", false);
        String rootPath = driveState == null ? "" : driveState.optString("root", "");
        drive.addView(Ui.text(ctx, "系统文件管理器可见的共享盘", 14, Ui.INK, true));
        drive.addView(Ui.mono(ctx, rootPath.isEmpty() ? "尚未准备" : rootPath, 11, Ui.MUTED));
        TextView driveStateView = Ui.badge(ctx, writable ? "可写" : "受限",
                writable ? Ui.GOOD : Ui.WARN);
        LinearLayout driveBadgeRow = Ui.row(ctx);
        driveBadgeRow.setPadding(0, Ui.dp(ctx, 8), 0, 0);
        driveBadgeRow.addView(driveStateView);
        drive.addView(driveBadgeRow);
        LinearLayout driveActions = Ui.row(ctx);
        driveActions.setPadding(0, Ui.dp(ctx, 10), 0, 0);
        TextView open = Ui.button(ctx, "打开文件管理器", true);
        open.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                host.openDriveFolder();
            }
        });
        TextView sync = Ui.button(ctx, "同步全部", false);
        sync.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                host.refreshDrive();
                host.toast("正在同步共享盘…");
            }
        });
        LinearLayout.LayoutParams a1 = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        a1.rightMargin = Ui.dp(ctx, 8);
        driveActions.addView(open, a1);
        driveActions.addView(sync, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        drive.addView(driveActions);

        LinearLayout permRow = Ui.row(ctx);
        permRow.setPadding(0, Ui.dp(ctx, 10), 0, 0);
        String permStatus = storageLabel();
        permRow.addView(Ui.text(ctx, permStatus, 11, Ui.MUTED, false), new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView grant = Ui.button(ctx, "授权", false);
        grant.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                host.openAllFilesSettings();
            }
        });
        permRow.addView(grant);
        drive.addView(permRow);

        if (App.get().settings != null) {
            drive.addView(Ui.spacer(ctx, 8));
            drive.addView(toggle(ctx, "打开应用时自动同步共享盘",
                    App.get().settings.optBoolean("auto_drive", true), new ToggleHandler() {
                        @Override
                        public void onChanged(boolean checked) {
                            patch("auto_drive", checked);
                        }
                    }));
        }
        form.addView(drive);
        form.addView(Ui.spacer(ctx, 12));

        // storage details: drive dir / mode
        JSONObject cfg = App.get().settings;
        if (cfg == null) {
            return;
        }
        LinearLayout storage = Ui.card(ctx);
        storage.addView(Ui.label(ctx, "存储路径"));
        storage.addView(Ui.spacer(ctx, 8));
        final EditText dir = Ui.input(ctx, "/storage/emulated/0/Download/ClawRoot",
                cfg.optString("drive_dir", "/storage/emulated/0/Download/ClawRoot"));
        storage.addView(Ui.field(ctx, "共享盘目录", dir));
        storage.addView(Ui.spacer(ctx, 8));
        storage.addView(Ui.text(ctx, "挂载方式", 12, Ui.MUTED, false));
        final String[] modes = {"auto", "bind", "mirror"};
        final String[] labels = {"自动", "绑定（需 root）", "镜像（免 root）"};
        LinearLayout modeRow = Ui.row(ctx);
        modeRow.setPadding(0, Ui.dp(ctx, 6), 0, 0);
        final String[] selected = {cfg.optString("drive_mode", "auto")};
        final TextView[] chips = new TextView[modes.length];
        for (int i = 0; i < modes.length; i++) {
            final String value = modes[i];
            final TextView chip = Ui.chip(ctx, labels[i], value.equals(selected[0]));
            chips[i] = chip;
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            p.rightMargin = i == modes.length - 1 ? 0 : Ui.dp(ctx, 6);
            modeRow.addView(chip, p);
            Anim.press(chip, new Runnable() {
                @Override
                public void run() {
                    selected[0] = value;
                    for (int j = 0; j < modes.length; j++) {
                        Ui.setChipActive(chips[j], modes[j].equals(value));
                    }
                    patch("drive_mode", value);
                }
            });
        }
        storage.addView(modeRow);
        TextView save = Ui.button(ctx, "保存存储路径", true);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sp.topMargin = Ui.dp(ctx, 12);
        save.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                patch("drive_dir", dir.getText().toString().trim());
                host.refreshDrive();
                host.toast("已保存共享盘路径");
            }
        });
        storage.addView(save, sp);
        form.addView(storage);
        form.addView(Ui.spacer(ctx, 12));
    }

    private String storageLabel() {
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                return Environment.isExternalStorageManager() ? "所有文件访问：已授权" : "所有文件访问：未授权";
            } catch (Throwable ignored) {
            }
        }
        boolean granted = host.checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
                == android.content.pm.PackageManager.PERMISSION_GRANTED;
        return granted ? "存储权限：已授权" : "存储权限：未授权";
    }

    // -------------------------------------------------------- containers

    private void renderContainer(Context ctx) {
        JSONObject cfg = App.get().settings;
        if (cfg == null) {
            form.addView(Ui.text(ctx, "设置加载中…", 13, Ui.MUTED, false));
            return;
        }
        LinearLayout card = Ui.card(ctx);
        card.addView(Ui.label(ctx, "容器默认"));
        card.addView(Ui.spacer(ctx, 8));
        final EditText shell = Ui.input(ctx, "/bin/bash", cfg.optString("default_shell", "/bin/bash"));
        card.addView(Ui.field(ctx, "默认 Shell", shell));
        final EditText user = Ui.input(ctx, "root", cfg.optString("default_user", "root"));
        card.addView(Ui.field(ctx, "默认用户", user));
        final EditText binds = Ui.input(ctx, "/sdcard:/root/sdcard", join(cfg.optJSONArray("binds")));
        card.addView(Ui.field(ctx, "绑定目录（逗号分隔 host:guest）", binds));
        final EditText env = Ui.input(ctx, "KEY=VALUE", join(cfg.optJSONArray("env")));
        card.addView(Ui.field(ctx, "环境变量（逗号分隔 KEY=VALUE）", env));
        TextView save = Ui.button(ctx, "保存容器默认", true);
        LinearLayout.LayoutParams saveParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        saveParams.topMargin = Ui.dp(ctx, 12);
        save.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    JSONObject next = new JSONObject(App.get().settings.toString());
                    next.put("default_shell", shell.getText().toString().trim());
                    next.put("default_user", user.getText().toString().trim());
                    next.put("binds", split(binds.getText().toString()));
                    next.put("env", split(env.getText().toString()));
                    App.get().saveSettings(next, new io.clawroot.app.Api.Callback() {
                        @Override
                        public void onResult(JSONObject result, String error) {
                            host.toast(error == null ? "容器默认已保存" : "保存失败: " + error);
                        }
                    });
                } catch (Exception ignored) {
                }
            }
        });
        card.addView(save, saveParams);
        card.addView(Ui.spacer(ctx, 8));
        card.addView(toggle(ctx, "把 /sdcard 映射进容器", cfg.optBoolean("expose_sdcard", false),
                new ToggleHandler() {
                    @Override
                    public void onChanged(boolean checked) {
                        patch("expose_sdcard", checked);
                        if (checked && Build.VERSION.SDK_INT >= 30) {
                            host.openAllFilesSettings();
                        }
                    }
                }));
        card.addView(toggle(ctx, "保留镜像缓存", cfg.optBoolean("keep_cache", true),
                new ToggleHandler() {
                    @Override
                    public void onChanged(boolean checked) {
                        patch("keep_cache", checked);
                    }
                }));
        form.addView(card);
        form.addView(Ui.spacer(ctx, 12));

        LinearLayout startup = Ui.card(ctx);
        startup.addView(Ui.label(ctx, "启动文件"));
        startup.addView(Ui.spacer(ctx, 8));
        startup.addView(Ui.text(ctx, "容器终端启动时会自动执行 /root/.clawroot/startup.sh；可在工具箱里编辑。",
                11, Ui.MUTED, false));
        TextView open = Ui.button(ctx, "打开启动文件", false);
        LinearLayout.LayoutParams openParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        openParams.topMargin = Ui.dp(ctx, 10);
        open.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickStartupContainer();
            }
        });
        startup.addView(open, openParams);
        form.addView(startup);
        form.addView(Ui.spacer(ctx, 12));
    }

    private void pickStartupContainer() {
        JSONArray containers = App.get().containers;
        if (containers == null || containers.length() == 0) {
            host.toast("请先安装容器");
            return;
        }
        final String[] names = new String[containers.length()];
        for (int i = 0; i < containers.length(); i++) {
            names[i] = containers.optJSONObject(i).optString("name");
        }
        Popup.list(host, "选择容器", names, new Popup.IndexListener() {
            @Override
            public void onIndex(int index) {
                if (index >= 0 && index < names.length) {
                    ContainerActions.startupEditor(host, names[index]);
                }
            }
        });
    }

    // ------------------------------------------------------- network

    private void renderNetwork(Context ctx) {
        JSONObject cfg = App.get().settings;
        if (cfg == null) {
            return;
        }
        LinearLayout region = Ui.card(ctx);
        region.addView(Ui.label(ctx, "镜像与下载"));
        region.addView(Ui.spacer(ctx, 8));
        final String[] styles = {"auto", "cn", "global"};
        final String[] labels = {"自动", "国内", "海外"};
        LinearLayout row = Ui.row(ctx);
        row.setPadding(0, Ui.dp(ctx, 4), 0, Ui.dp(ctx, 6));
        for (int i = 0; i < 3; i++) {
            final String value = styles[i];
            TextView chip = Ui.chip(ctx, labels[i], value.equals(cfg.optString("region", "auto")));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            params.rightMargin = i == 2 ? 0 : Ui.dp(ctx, 6);
            row.addView(chip, params);
            Anim.press(chip, new Runnable() {
                @Override
                public void run() {
                    patch("region", value);
                }
            });
        }
        region.addView(row);
        final EditText retries = Ui.input(ctx, "3", String.valueOf(cfg.optInt("download_retries", 3)));
        retries.setInputType(InputType.TYPE_CLASS_NUMBER);
        region.addView(Ui.field(ctx, "下载重试次数", retries));
        final EditText timeout = Ui.input(ctx, "60", String.valueOf(cfg.optInt("download_timeout", 60)));
        timeout.setInputType(InputType.TYPE_CLASS_NUMBER);
        region.addView(Ui.field(ctx, "单次下载超时（秒）", timeout));
        TextView save = Ui.button(ctx, "保存下载设置", true);
        LinearLayout.LayoutParams saveParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        saveParams.topMargin = Ui.dp(ctx, 12);
        save.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    JSONObject next = new JSONObject(App.get().settings.toString());
                    next.put("download_retries", Integer.parseInt(retries.getText().toString().trim()));
                    next.put("download_timeout", Integer.parseInt(timeout.getText().toString().trim()));
                    App.get().saveSettings(next, new io.clawroot.app.Api.Callback() {
                        @Override
                        public void onResult(JSONObject result, String error) {
                            host.toast(error == null ? "已保存" : "保存失败: " + error);
                        }
                    });
                } catch (Exception ignored) {
                }
            }
        });
        region.addView(save, saveParams);
        form.addView(region);
        form.addView(Ui.spacer(ctx, 12));

        LinearLayout integrity = Ui.card(ctx);
        integrity.addView(Ui.label(ctx, "完整性"));
        integrity.addView(Ui.spacer(ctx, 8));
        integrity.addView(toggle(ctx, "启动前校验", cfg.optBoolean("integrity_check", true),
                new ToggleHandler() {
                    @Override
                    public void onChanged(boolean checked) {
                        patch("integrity_check", checked);
                    }
                }));
        integrity.addView(toggle(ctx, "深度校验", cfg.optBoolean("integrity_deep", false),
                new ToggleHandler() {
                    @Override
                    public void onChanged(boolean checked) {
                        patch("integrity_deep", checked);
                    }
                }));
        integrity.addView(toggle(ctx, "自动修复", cfg.optBoolean("auto_repair", false),
                new ToggleHandler() {
                    @Override
                    public void onChanged(boolean checked) {
                        patch("auto_repair", checked);
                    }
                }));
        form.addView(integrity);
        form.addView(Ui.spacer(ctx, 12));
    }

    // ---------------------------------------------------- diagnostics

    private void renderDiagnostics(Context ctx) {
        LinearLayout diag = Ui.card(ctx);
        diag.addView(Ui.label(ctx, "诊断"));
        diag.addView(Ui.spacer(ctx, 8));
        diag.addView(Ui.text(ctx, "数据目录", 12, Ui.MUTED, false));
        diag.addView(Ui.mono(ctx, Bootstrap.homeDir(host).getAbsolutePath(), 11, Ui.INK));
        diag.addView(Ui.spacer(ctx, 6));
        diag.addView(Ui.text(ctx, "proot", 12, Ui.MUTED, false));
        diag.addView(Ui.mono(ctx, Bootstrap.prootBinary(host).getAbsolutePath(), 11, Ui.INK));
        LinearLayout diagRow = Ui.row(ctx);
        diagRow.setPadding(0, Ui.dp(ctx, 12), 0, 0);
        TextView check = Ui.button(ctx, "运行自检", false);
        check.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                runProotCheck();
            }
        });
        TextView logs = Ui.button(ctx, "引擎日志", false);
        logs.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showLog();
            }
        });
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        cp.rightMargin = Ui.dp(ctx, 8);
        diagRow.addView(check, cp);
        diagRow.addView(logs, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        diag.addView(diagRow);
        TextView net = Ui.button(ctx, "网络诊断（DNS 与镜像连通性）", false);
        LinearLayout.LayoutParams netParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        netParams.topMargin = Ui.dp(ctx, 8);
        net.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                runNetCheck();
            }
        });
        diag.addView(net, netParams);
        form.addView(diag);
        form.addView(Ui.spacer(ctx, 12));
    }

    // --------------------------------------------------------- about

    private void renderAbout(Context ctx) {
        LinearLayout card = Ui.card(ctx);
        LinearLayout head = Ui.row(ctx);
        android.widget.ImageView icon = new android.widget.ImageView(ctx);
        icon.setImageResource(io.clawroot.app.R.mipmap.ic_launcher);
        head.addView(icon, new LinearLayout.LayoutParams(Ui.dp(ctx, 56), Ui.dp(ctx, 56)));
        LinearLayout titles = Ui.column(ctx);
        titles.setPadding(Ui.dp(ctx, 12), 0, 0, 0);
        titles.addView(Ui.text(ctx, "ClawRoot", 19, Ui.INK, true));
        titles.addView(Ui.text(ctx, "版本 " + versionName(), 12, Ui.MUTED, false));
        titles.addView(Ui.text(ctx, "MIT · Android / Termux 容器工作台", 11, Ui.MUTED, false));
        head.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(head);
        card.addView(Ui.spacer(ctx, 10));
        card.addView(linkRow(ctx, "项目主页", "https://github.com/" + Updater.REPO));
        card.addView(linkRow(ctx, "问题反馈", "https://github.com/" + Updater.REPO + "/issues"));
        card.addView(linkRow(ctx, "文档站", "https://clawclaw-neko.github.io/ClawRoot/"));
        card.addView(Ui.text(ctx, "内置 proot 来自 Termux（GPL-2.0），详见 THIRD_PARTY_NOTICES。",
                11, Ui.MUTED, false));
        card.addView(Ui.spacer(ctx, 10));

        card.addView(Ui.text(ctx, "检查更新", 14, Ui.INK, true));
        final TextView result = Ui.text(ctx, "从 GitHub Releases 读取最新版本。", 11, Ui.MUTED, false);
        result.setPadding(0, Ui.dp(ctx, 6), 0, 0);
        card.addView(result);
        TextView check = Ui.button(ctx, "立即检查", true);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = Ui.dp(ctx, 10);
        check.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                check.setEnabled(false);
                result.setText("正在检查…");
                result.setTextColor(Ui.MUTED);
                Updater.check(versionName(), new Updater.Callback() {
                    @Override
                    public void done(final Updater.Release release, final boolean newer, final String error) {
                        host.runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                check.setEnabled(true);
                                if (error != null) {
                                    result.setText("检查失败：" + error);
                                    result.setTextColor(Ui.BAD);
                                    return;
                                }
                                if (release == null) {
                                    result.setText("没有获取到版本信息");
                                    return;
                                }
                                if (newer) {
                                    result.setText("发现新版本 " + release.tag + "\n" + release.name);
                                    result.setTextColor(Ui.GOOD);
                                    Anim.pulse(result);
                                    Popup.confirm(host, "发现新版本 " + release.tag,
                                            release.body == null || release.body.isEmpty()
                                                    ? "前往 GitHub Releases 下载。" : release.body,
                                            new Runnable() {
                                                @Override
                                                public void run() {
                                                    host.startActivity(new Intent(Intent.ACTION_VIEW,
                                                            Uri.parse(release.url)));
                                                }
                                            });
                                } else {
                                    result.setText("已是最新版本（" + release.tag + "）");
                                    result.setTextColor(Ui.GOOD);
                                }
                            }
                        });
                    }
                });
            }
        });
        card.addView(check, params);
        form.addView(card);
    }

    private View linkRow(Context ctx, String label, final String url) {
        LinearLayout row = Ui.row(ctx);
        row.setPadding(0, Ui.dp(ctx, 10), 0, 0);
        row.addView(Ui.text(ctx, label, 13, Ui.INK, false),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView open = Ui.button(ctx, "打开", false);
        open.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                host.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
            }
        });
        row.addView(open);
        return row;
    }

    // -------------------------------------------------------- helpers

    interface ToggleHandler {
        void onChanged(boolean checked);
    }

    private View toggle(Context ctx, String label, boolean checked, final ToggleHandler handler) {
        LinearLayout row = Ui.row(ctx);
        row.setPadding(0, Ui.dp(ctx, 6), 0, Ui.dp(ctx, 6));
        row.addView(Ui.text(ctx, label, 13, Ui.INK, false),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Switch toggle = new Switch(ctx);
        toggle.setChecked(checked);
        toggle.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(android.widget.CompoundButton buttonView, boolean isChecked) {
                handler.onChanged(isChecked);
            }
        });
        row.addView(toggle);
        return row;
    }

    private void patch(String key, Object value) {
        App app = App.get();
        if (app.settings == null) {
            return;
        }
        try {
            JSONObject next = new JSONObject(app.settings.toString());
            next.put(key, value);
            app.saveSettings(next, new io.clawroot.app.Api.Callback() {
                @Override
                public void onResult(JSONObject result, String error) {
                    if (error != null) {
                        host.toast("保存失败: " + error);
                    }
                }
            });
        } catch (Exception ignored) {
        }
    }

    private void runNetCheck() {
        final android.app.Dialog dialog = Ui.progressDialog(host, "正在检查 DNS 与镜像连通性…");
        App.get().api.request("GET", "/api/netcheck", null, 30000,
                new io.clawroot.app.Api.Callback() {
                    @Override
                    public void onResult(JSONObject result, String error) {
                        if (dialog.isShowing()) {
                            dialog.dismiss();
                        }
                        if (error != null) {
                            Popup.alert(host, "网络诊断", "检查失败：" + error);
                            return;
                        }
                        showNetCheck(result);
                    }
                });
    }

    private void showNetCheck(JSONObject report) {
        Sheet sheet = Sheet.create(host, "网络诊断");
        JSONObject r = report == null ? new JSONObject() : report;
        sheet.content.addView(Ui.text(host,
                "平台 " + r.optString("platform", "?") + " · 区域 " + r.optString("region", "?"),
                12, Ui.MUTED, false));
        sheet.content.addView(Ui.spacer(host, 6));
        JSONArray dns = r.optJSONArray("dns");
        StringBuilder dnsText = new StringBuilder();
        if (dns != null) {
            for (int i = 0; i < dns.length(); i++) {
                if (i > 0) {
                    dnsText.append(", ");
                }
                dnsText.append(dns.optString(i));
            }
        }
        sheet.content.addView(Ui.text(host, "DNS（" + r.optString("dns_mode", "system") + "）：" +
                (dnsText.length() == 0 ? "系统解析器" : dnsText.toString()), 12, Ui.MUTED, false));
        sheet.content.addView(Ui.spacer(host, 10));
        JSONArray providers = r.optJSONArray("providers");
        if (providers == null) {
            sheet.content.addView(Ui.text(host, "没有可用结果", 12, Ui.MUTED, false));
        } else {
            for (int i = 0; i < providers.length(); i++) {
                JSONObject p = providers.optJSONObject(i);
                if (p == null) {
                    continue;
                }
                boolean ok = p.optBoolean("ok");
                LinearLayout card = Ui.card(host);
                card.addView(Ui.text(host, p.optString("id") + "  " + (ok ? "OK" : "失败") +
                        "  " + p.optLong("latency_ms") + "ms", 13, ok ? Ui.GOOD : Ui.BAD, true));
                String err = p.optString("error", "");
                if (!err.isEmpty()) {
                    card.addView(Ui.spacer(host, 4));
                    card.addView(Ui.mono(host, err, 10, Ui.MUTED));
                }
                sheet.content.addView(card);
                sheet.content.addView(Ui.spacer(host, 8));
            }
        }
        sheet.show();
    }

    private void runProotCheck() {
        final android.app.Dialog dialog = Ui.progressDialog(host, "正在自检…");
        new Thread(new Runnable() {
            @Override
            public void run() {
                final Bootstrap.ProotCheck result = Bootstrap.checkProot(host);
                host.runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (dialog.isShowing()) {
                            dialog.dismiss();
                        }
                        Popup.alert(host, "proot 自检",
                                (result.ok ? "通过\n\n" : "失败\n\n") + result.detail);
                    }
                });
            }
        }).start();
    }

    private void showLog() {
        Sheet sheet = Sheet.create(host, "引擎日志");
        TextView text = Ui.mono(host, Bootstrap.tailLog(host, 400), 10, Ui.MUTED);
        text.setTextIsSelectable(true);
        sheet.content.addView(text);
        sheet.show();
    }

    private String versionName() {
        try {
            return host.getPackageManager().getPackageInfo(host.getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "?";
        }
    }

    private JSONArray split(String text) {
        JSONArray out = new JSONArray();
        for (String part : text.split(",")) {
            String value = part.trim();
            if (!value.isEmpty()) {
                out.put(value);
            }
        }
        return out;
    }

    private String join(JSONArray array) {
        if (array == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < array.length(); i++) {
            if (sb.length() > 0) {
                sb.append(',');
            }
            sb.append(array.optString(i));
        }
        return sb.toString();
    }

    static void requestAllFiles(final Activity host) {
        if (Build.VERSION.SDK_INT < 30) {
            return;
        }
        if (Environment.isExternalStorageManager()) {
            Ui.toast(host, "已拥有所有文件访问权限");
            return;
        }
        try {
            Intent intent = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
            intent.setData(Uri.parse("package:" + host.getPackageName()));
            host.startActivity(intent);
        } catch (Exception e) {
            try {
                host.startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
            } catch (Exception ignored) {
                Ui.toast(host, "无法打开权限设置");
            }
        }
    }
}
