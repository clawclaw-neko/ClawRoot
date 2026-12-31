package io.clawroot.app;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import io.clawroot.app.ui.Anim;
import io.clawroot.app.ui.Backdrop;
import io.clawroot.app.ui.ContainersPane;
import io.clawroot.app.ui.DockerPane;
import io.clawroot.app.ui.FilesPane;
import io.clawroot.app.ui.InstallPane;
import io.clawroot.app.ui.SettingsPane;
import io.clawroot.app.ui.Sheet;
import io.clawroot.app.ui.TerminalActivity;
import io.clawroot.app.ui.ToolsSheet;
import io.clawroot.app.ui.Ui;

/**
 * ClawRoot home: hero header, five workspaces and a floating navigation dock.
 * All screens are native views built from {@link Ui}; there is no WebView and
 * no blur/glass effect anywhere in the shell.
 */
public class MainActivity extends Activity {

    public static final int TAB_CONTAINERS = 0;
    public static final int TAB_INSTALL = 1;
    public static final int TAB_FILES = 2;
    public static final int TAB_DOCKER = 3;
    public static final int TAB_SETTINGS = 4;
    private static final String[] TAB_LABELS = {"容器", "安装", "文件", "Docker", "设置"};
    private static final String[] TAB_GLYPHS = {"▣", "＋", "▤", "◈", "⚙"};

    private final Handler handler = new Handler(Looper.getMainLooper());
    private FrameLayout content;
    private LinearLayout statusBanner;
    private TextView statusText;
    private TextView statusDetail;
    private LinearLayout navBar;
    private final LinearLayout[] navItems = new LinearLayout[TAB_LABELS.length];
    private final TextView[] navGlyphs = new TextView[TAB_LABELS.length];
    private final TextView[] navLabels = new TextView[TAB_LABELS.length];

    private ImageView wallpaper;
    private Backdrop backdrop;
    private ContainersPane containersPane;
    private InstallPane installPane;
    private FilesPane filesPane;
    private DockerPane dockerPane;
    private SettingsPane settingsPane;
    private View bootView;

    private boolean engineReady;
    private boolean dataLoaded;
    private boolean driveAttempted;
    private int currentTab = TAB_CONTAINERS;

    private final Runnable periodicRefresh = new Runnable() {
        @Override
        public void run() {
            if (engineReady && !EngineService.isRunning()) {
                engineReady = false;
                onEngineFailed("引擎进程已退出");
                checkEngine(0);
            } else if (engineReady && currentTab == TAB_CONTAINERS) {
                App.get().loadContainers(null);
            }
            handler.postDelayed(this, 15000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            Ui.applyTheme(this);
            Ui.applyTransparentStatusBar(this);
            App.get();
            buildUi();
            requestNotificationPermission();
            startEngineService();
            bootView.setVisibility(View.VISIBLE);
            checkPreviousCrash();
            checkEngine(0);
        } catch (Throwable t) {
            CrashLog.record(this, t);
            showFatal(t);
        }
    }

    /** Last resort: render a readable error instead of letting the process die. */
    private void showFatal(Throwable t) {
        try {
            android.widget.ScrollView scroll = new android.widget.ScrollView(this);
            LinearLayout box = Ui.column(this);
            box.setBackgroundColor(Ui.BG);
            int pad = Ui.dp(this, 18);
            box.setPadding(pad, pad, pad, pad);
            box.addView(Ui.text(this, "应用启动失败", 20, Ui.BAD, true));
            box.addView(Ui.text(this, "错误信息", 13, Ui.MUTED, true));
            TextView trace = Ui.mono(this, android.util.Log.getStackTraceString(t), 10, Ui.MUTED);
            trace.setTextIsSelectable(true);
            box.addView(trace);
            scroll.addView(box);
            setContentView(scroll);
        } catch (Throwable ignored) {
        }
    }

    /** Shows the trace of the previous crash, if any, so a field crash is never silent. */
    private void checkPreviousCrash() {
        if (!CrashLog.hasCrash(this)) {
            return;
        }
        String trace = CrashLog.read(this, 32 * 1024);
        if (trace.isEmpty()) {
            return;
        }
        final Sheet sheet = Sheet.create(this, "上次运行崩溃日志");
        TextView body = Ui.mono(this, trace, 10, Ui.MUTED);
        body.setTextIsSelectable(true);
        sheet.content.addView(body);
        TextView clear = Ui.button(this, "清空日志", false);
        clear.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                CrashLog.clear(MainActivity.this);
                sheet.dismiss();
            }
        });
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = Ui.dp(this, 10);
        sheet.content.addView(clear, params);
        sheet.show();
    }

    private void buildUi() {
        final FrameLayout frame = new FrameLayout(this);
        backdrop = new Backdrop(this);
        frame.addView(backdrop, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        wallpaper = new ImageView(this);
        wallpaper.setScaleType(ImageView.ScaleType.CENTER_CROP);
        wallpaper.setAlpha(0f);
        frame.addView(wallpaper, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        View scrim = new View(this);
        scrim.setBackground(new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                Ui.DARK
                        ? new int[]{0x99070A10, 0xE60A0D14, 0xF20A0D14}
                        : new int[]{0x66F4F1EA, 0xD9F4F1EA, 0xF2F4F1EA}));
        frame.addView(scrim, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        LinearLayout root = Ui.column(this);
        root.setBackgroundColor(0x00000000);
        root.setFitsSystemWindows(true);
        int padH = Ui.dp(this, 18);

        // ------------------------------------------------------------ header
        LinearLayout header = Ui.row(this);
        header.setPadding(padH, Ui.dp(this, 14), padH, Ui.dp(this, 10));

        FrameLayout logoWrap = new FrameLayout(this);
        logoWrap.setBackground(Ui.rounded(this, Ui.CARD, Ui.LINE, 14));
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.mipmap.ic_launcher);
        int logoSize = Ui.dp(this, 34);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(logoSize, logoSize, Gravity.CENTER);
        logoWrap.addView(logo, lp);
        header.addView(logoWrap, new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));

        LinearLayout brand = Ui.column(this);
        LinearLayout.LayoutParams brandParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        brandParams.leftMargin = Ui.dp(this, 12);
        brand.addView(Ui.text(this, "ClawRoot", 18, Ui.INK, true));
        brand.addView(Ui.text(this, "Linux, untethered.", 11, Ui.MUTED, false));
        header.addView(brand, brandParams);

        statusText = Ui.text(this, "● 启动中", 12, Ui.WARN, true);
        statusText.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6));
        statusText.setBackground(Ui.rounded(this, Ui.CARD, Ui.LINE, 14));
        header.addView(statusText);
        root.addView(header);

        // ------------------------------------------------------ status banner
        statusBanner = Ui.column(this);
        statusBanner.setBackground(Ui.rounded(this, Ui.DARK ? 0xFF2A1B0C : 0xFFFFF4E5,
                Ui.DARK ? 0xFF6B4316 : 0xFFEBCB9B, 18));
        statusBanner.setPadding(padH, Ui.dp(this, 12), padH, Ui.dp(this, 12));
        LinearLayout.LayoutParams bannerParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bannerParams.setMargins(padH, 0, padH, Ui.dp(this, 8));
        statusDetail = Ui.text(this, "正在启动本地容器引擎…", 12, Ui.INK, false);
        statusBanner.addView(statusDetail);
        LinearLayout bannerActions = Ui.row(this);
        TextView retry = Ui.button(this, "重试启动", true);
        retry.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startEngineService(true);
                checkEngine(0);
            }
        });
        TextView logs = Ui.button(this, "查看日志", false);
        logs.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showLog();
            }
        });
        LinearLayout.LayoutParams actionParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        actionParams.topMargin = Ui.dp(this, 10);
        actionParams.rightMargin = Ui.dp(this, 8);
        bannerActions.addView(retry, actionParams);
        bannerActions.addView(logs);
        statusBanner.addView(bannerActions);
        root.addView(statusBanner, bannerParams);

        // ------------------------------------------------------------ content
        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        containersPane = new ContainersPane(this);
        installPane = new InstallPane(this);
        filesPane = new FilesPane(this);
        dockerPane = new DockerPane(this);
        settingsPane = new SettingsPane(this);
        FrameLayout.LayoutParams fill = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        content.addView(containersPane.view(), fill);
        content.addView(installPane.view(), fill);
        content.addView(filesPane.view(), fill);
        content.addView(dockerPane.view(), fill);
        content.addView(settingsPane.view(), fill);

        bootView = buildBootView();
        content.addView(bootView, fill);

        // ---------------------------------------------------------- nav dock
        navBar = Ui.row(this);
        navBar.setBackground(Ui.rounded(this, Ui.CARD, Ui.LINE, 26));
        navBar.setElevation(Ui.dp(this, 6));
        navBar.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6));
        for (int i = 0; i < TAB_LABELS.length; i++) {
            final int index = i;
            LinearLayout item = Ui.column(this);
            item.setGravity(Gravity.CENTER);
            item.setPadding(Ui.dp(this, 4), Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8));
            TextView glyph = Ui.text(this, TAB_GLYPHS[i], 17, Ui.MUTED, true);
            glyph.setGravity(Gravity.CENTER);
            TextView label = Ui.text(this, TAB_LABELS[i], 11, Ui.MUTED, true);
            label.setGravity(Gravity.CENTER);
            item.addView(glyph);
            item.addView(label);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            params.rightMargin = i == TAB_LABELS.length - 1 ? 0 : Ui.dp(this, 4);
            navBar.addView(item, params);
            navItems[i] = item;
            navGlyphs[i] = glyph;
            navLabels[i] = label;
            Anim.press(item, new Runnable() {
                @Override
                public void run() {
                    showTab(index);
                }
            });
        }
        LinearLayout.LayoutParams navParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        navParams.setMargins(padH, 0, padH, Ui.dp(this, 12));
        root.addView(navBar, navParams);

        frame.addView(root, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(frame);
        applyCustomBackdrop();
        showTab(TAB_CONTAINERS);
    }

    /** Applies the optional wallpaper picked in Settings; no blur is applied. */
    public void applyCustomBackdrop() {
        if (wallpaper == null) {
            return;
        }
        if (!Backgrounds.hasCustom(this)) {
            wallpaper.setImageDrawable(null);
            wallpaper.setAlpha(0f);
            return;
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                final android.graphics.Bitmap bitmap = Backgrounds.get(MainActivity.this);
                if (bitmap == null) {
                    return;
                }
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (wallpaper != null && !bitmap.isRecycled()) {
                            wallpaper.setImageBitmap(bitmap);
                            wallpaper.animate().alpha(Ui.DARK ? 0.56f : 0.42f).setDuration(320).start();
                        }
                    }
                });
            }
        }, "clawroot-bg-apply").start();
    }

    private View buildBootView() {
        LinearLayout box = Ui.column(this);
        box.setGravity(Gravity.CENTER);
        ImageView bootIcon = new ImageView(this);
        bootIcon.setImageResource(R.mipmap.ic_launcher);
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(
                Ui.dp(this, 84), Ui.dp(this, 84));
        iconParams.bottomMargin = Ui.dp(this, 16);
        box.addView(bootIcon, iconParams);
        TextView title = Ui.text(this, "正在准备容器引擎", 16, Ui.INK, true);
        title.setGravity(Gravity.CENTER);
        TextView detail = Ui.text(this, "首次启动会释放内置运行时，请稍候…", 12, Ui.MUTED, false);
        detail.setGravity(Gravity.CENTER);
        box.addView(title);
        box.addView(Ui.spacer(this, 6));
        box.addView(detail);
        return box;
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 7);
        }
    }

    private void startEngineService() {
        startEngineService(false);
    }

    private void startEngineService(boolean restart) {
        Intent service = new Intent(this, EngineService.class);
        if (restart) {
            service.setAction(EngineService.ACTION_RESTART);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(service);
        } else {
            startService(service);
        }
    }

    private void checkEngine(final int attempt) {
        if (attempt == 0) {
            statusBanner.setVisibility(View.VISIBLE);
            statusText.setText("● 启动中");
            statusText.setTextColor(Ui.WARN);
            statusDetail.setText("正在启动本地容器引擎…");
        }
        App.get().api.get("/api/ping", new Api.Callback() {
            @Override
            public void onResult(org.json.JSONObject result, String error) {
                if (result != null) {
                    onEngineReady(result);
                    return;
                }
                if (attempt < 60) {
                    handler.postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            checkEngine(attempt + 1);
                        }
                    }, 500);
                    return;
                }
                onEngineFailed(error);
            }
        });
    }

    private void onEngineReady(org.json.JSONObject ping) {
        engineReady = true;
        App.get().ping = ping;
        bootView.setVisibility(View.GONE);
        statusText.setText("● 在线");
        statusText.setTextColor(Ui.GOOD);
        statusBanner.setVisibility(View.GONE);
        if (!dataLoaded) {
            dataLoaded = true;
            loadData();
            handler.post(periodicRefresh);
        }
        prepareDrive();
    }

    private void onEngineFailed(String error) {
        engineReady = false;
        if (bootView != null) {
            bootView.setVisibility(View.GONE);
        }
        statusText.setText("● 离线");
        statusText.setTextColor(Ui.BAD);
        statusBanner.setVisibility(View.VISIBLE);
        statusBanner.setBackground(Ui.rounded(this, Ui.DARK ? 0xFF2A1116 : 0xFFFFEBEE,
                Ui.DARK ? 0xFF7F1D2B : 0xFFE6B6B6, 18));
        StringBuilder message = new StringBuilder("容器引擎没有响应");
        if (error != null && !error.isEmpty()) {
            message.append("：").append(error);
        }
        String engineError = EngineService.lastError();
        if (engineError != null && !engineError.isEmpty()) {
            message.append("\n原因：").append(engineError);
        }
        message.append("\n可查看引擎日志，或点“重试启动”。");
        statusDetail.setText(message.toString());
    }

    private void loadData() {
        App app = App.get();
        app.loadPing(null);
        app.loadContainers(new Runnable() {
            @Override
            public void run() {
                try {
                    containersPane.refresh();
                } catch (Throwable t) {
                    CrashLog.record(MainActivity.this, t);
                }
            }
        });
        app.loadDistros(new Runnable() {
            @Override
            public void run() {
                try {
                    installPane.refresh();
                } catch (Throwable t) {
                    CrashLog.record(MainActivity.this, t);
                }
            }
        });
        app.loadSettings(new Runnable() {
            @Override
            public void run() {
                try {
                    settingsPane.refresh();
                } catch (Throwable t) {
                    CrashLog.record(MainActivity.this, t);
                }
            }
        });
        app.loadDrive(new Runnable() {
            @Override
            public void run() {
                try {
                    filesPane.refresh();
                    settingsPane.refresh();
                    containersPane.refresh();
                } catch (Throwable t) {
                    CrashLog.record(MainActivity.this, t);
                }
            }
        });
        try {
            installPane.refresh();
        } catch (Throwable t) {
            CrashLog.record(this, t);
        }
    }

    // ------------------------------------------------------------- shared drive

    private boolean hasStoragePermission() {
        if (Build.VERSION.SDK_INT >= 30 && Environment.isExternalStorageManager()) {
            return true;
        }
        return checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED;
    }

    /**
     * Called whenever the engine is ready. Creates the shared drive folder and
     * mounts every container there, and asks for storage permission on first use.
     */
    private void prepareDrive() {
        if (!hasStoragePermission()) {
            if (!driveAttempted) {
                driveAttempted = true;
                try {
                    requestPermissions(new String[]{
                            Manifest.permission.READ_EXTERNAL_STORAGE,
                            Manifest.permission.WRITE_EXTERNAL_STORAGE}, 3301);
                } catch (Throwable ignored) {
                }
            }
            App.get().loadDrive(null);
            return;
        }
        App.get().ensureDrive(true, new Api.Callback() {
            @Override
            public void onResult(org.json.JSONObject result, String error) {
                if (result != null) {
                    final boolean writable = result.optBoolean("writable", false);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (containersPane != null) {
                                containersPane.refresh();
                            }
                            if (filesPane != null) {
                                filesPane.refresh();
                            }
                            if (settingsPane != null) {
                                settingsPane.refresh();
                            }
                            if (!writable) {
                                Ui.toast(MainActivity.this,
                                        "共享盘不可写：请在设置中授权存储或所有文件访问权限");
                            }
                        }
                    });
                }
            }
        });
    }

    /** Re-runs shared-drive setup after the user grants storage. */
    public void refreshDrive() {
        App.get().loadDrive(null);
        prepareDrive();
    }

    public void openAllFilesSettings() {
        if (Build.VERSION.SDK_INT < 30) {
            if (!hasStoragePermission()) {
                requestPermissions(new String[]{
                        Manifest.permission.READ_EXTERNAL_STORAGE,
                        Manifest.permission.WRITE_EXTERNAL_STORAGE}, 3301);
            } else {
                Ui.toast(this, "已拥有存储权限");
            }
            return;
        }
        if (Environment.isExternalStorageManager()) {
            Ui.toast(this, "已拥有所有文件访问权限");
            return;
        }
        try {
            Intent intent = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
            intent.setData(Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        } catch (Exception e) {
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
            } catch (Exception ignored) {
                Ui.toast(this, "无法打开权限设置");
            }
        }
    }

    /** Opens the shared drive folder in the system file manager. */
    public void openDriveFolder() {
        org.json.JSONObject drive = App.get().drive;
        String doc = drive == null ? "" : drive.optString("document_uri", "");
        String root = drive == null ? "" : drive.optString("root", "");
        if (doc.isEmpty() && !root.isEmpty()) {
            String rel = root.startsWith("/storage/emulated/0/")
                    ? root.substring("/storage/emulated/0/".length())
                    : root.startsWith("/sdcard/") ? root.substring("/sdcard/".length()) : "";
            if (!rel.isEmpty()) {
                doc = "content://com.android.externalstorage.documents/document/primary%3A"
                        + Uri.encode(rel);
            }
        }
        if (doc.isEmpty()) {
            Ui.toast(this, "请先创建共享盘");
            return;
        }
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(Uri.parse(doc), "vnd.android.document/directory");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(intent);
        } catch (Exception e) {
            Ui.toast(this, "无法打开文件管理器：" + e.getMessage());
        }
    }

    // ------------------------------------------------------------------- tabs

    public void showTab(int tab) {
        currentTab = tab;
        View[] views = {containersPane == null ? null : containersPane.view(),
                installPane == null ? null : installPane.view(),
                filesPane == null ? null : filesPane.view(),
                dockerPane == null ? null : dockerPane.view(),
                settingsPane == null ? null : settingsPane.view()};
        for (int i = 0; i < views.length; i++) {
            View view = views[i];
            if (view == null) {
                continue;
            }
            if (i == tab && view.getVisibility() != View.VISIBLE) {
                view.setAlpha(0f);
                view.setTranslationY(Ui.dp(this, 16));
                view.setVisibility(View.VISIBLE);
                view.animate().alpha(1f).translationY(0f).setDuration(220).start();
            }
            boolean active = i == tab;
            navGlyphs[i].setTextColor(active ? Ui.ON_ACCENT : Ui.MUTED);
            navLabels[i].setTextColor(active ? Ui.ON_ACCENT : Ui.MUTED);
            navItems[i].setBackground(active ? Ui.accent(this, 20) : null);
        }
        for (int i = 0; i < views.length; i++) {
            if (views[i] != null && i != tab) {
                views[i].setVisibility(View.GONE);
                views[i].setAlpha(1f);
            }
        }
        if (!engineReady) {
            return;
        }
        try {
            if (tab == TAB_CONTAINERS) {
                containersPane.refresh();
                App.get().loadContainers(null);
            } else if (tab == TAB_INSTALL) {
                installPane.refresh();
            } else if (tab == TAB_FILES) {
                filesPane.refresh();
            } else if (tab == TAB_DOCKER) {
                if (dockerPane != null) {
                    dockerPane.refresh();
                }
            } else if (tab == TAB_SETTINGS) {
                settingsPane.refresh();
            }
        } catch (Throwable t) {
            CrashLog.record(this, t);
            toast("界面刷新失败: " + t.getMessage());
        }
    }

    public void openTerminal(String name) {
        Intent intent = new Intent(this, TerminalActivity.class);
        intent.putExtra(TerminalActivity.EXTRA_NAME, name);
        startActivity(intent);
    }

    public void openFiles(String name) {
        filesPane.open(name);
        showTab(TAB_FILES);
    }

    /** Called after the theme or wallpaper changed. Recreates the activity for a clean palette. */
    public void onAppearanceChanged() {
        recreate();
    }

    private static final int REQUEST_BACKGROUND = 41;

    public void pickBackground() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        try {
            startActivityForResult(intent, REQUEST_BACKGROUND);
        } catch (Exception e) {
            toast("无法打开相册: " + e.getMessage());
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 3301) {
            boolean granted = grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED;
            if (granted) {
                Ui.toast(this, "存储权限已授予，正在准备共享盘");
            } else if (Build.VERSION.SDK_INT >= 30) {
                toast("未授权，可在设置中开启「所有文件访问权限」");
            }
            refreshDrive();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_BACKGROUND || resultCode != RESULT_OK
                || data == null || data.getData() == null) {
            return;
        }
        final android.app.Dialog dialog = Ui.progressDialog(this, "正在导入背景…");
        Backgrounds.importFromUri(this, data.getData(), new Backgrounds.Callback() {
            @Override
            public void done(final boolean ok, final String message) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (dialog.isShowing()) {
                            dialog.dismiss();
                        }
                        if (ok) {
                            applyCustomBackdrop();
                            settingsPane.refresh();
                            toast("背景已更新");
                        } else {
                            toast("导入失败: " + message);
                        }
                    }
                });
            }
        });
    }

    public void openTools() {
        ToolsSheet.open(this, "");
    }

    public void openTools(String name) {
        ToolsSheet.open(this, name);
    }

    public void toast(String message) {
        Ui.toast(this, message);
    }

    private void showLog() {
        Sheet sheet = Sheet.create(this, "引擎日志");
        TextView text = Ui.mono(this, Bootstrap.tailLog(this, 400), 10, Ui.MUTED);
        text.setTextIsSelectable(true);
        sheet.content.addView(text);
        sheet.show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (engineReady) {
            App.get().loadContainers(null);
            if (currentTab == TAB_FILES) {
                filesPane.refresh();
            } else if (currentTab == TAB_SETTINGS) {
                settingsPane.refresh();
            }
            org.json.JSONObject drive = App.get().drive;
            if (hasStoragePermission() && (drive == null || !drive.optBoolean("writable", false))) {
                refreshDrive();
            }
        } else {
            checkEngine(0);
        }
    }

    @Override
    public void onBackPressed() {
        if (currentTab != TAB_CONTAINERS) {
            showTab(TAB_CONTAINERS);
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
