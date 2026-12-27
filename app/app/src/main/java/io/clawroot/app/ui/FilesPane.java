package io.clawroot.app.ui;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import io.clawroot.app.App;
import io.clawroot.app.ContainerTools;
import io.clawroot.app.MainActivity;

/** Files workspace: the shared drive first, then a browser over a container rootfs. */
public final class FilesPane {

    private final MainActivity host;
    private final ScrollView root;
    private final TextView containerLabel;
    private final TextView pathLabel;
    private final LinearLayout list;
    private final TextView driveStatus;
    private final TextView drivePath;
    private String container = "";
    private String path = "/";

    public FilesPane(final MainActivity host) {
        this.host = host;
        final Context ctx = host;

        LinearLayout content = Ui.column(ctx);
        content.addView(Ui.text(ctx, "文件", 22, Ui.INK, true));
        content.addView(Ui.spacer(ctx, 4));
        content.addView(Ui.text(ctx, "共享盘用于系统文件管理器；下面可直接浏览容器根文件系统。",
                12, Ui.MUTED, false));
        content.addView(Ui.spacer(ctx, 14));

        // ------------------------------------------------------------- drive
        LinearLayout drive = Ui.card(ctx);
        LinearLayout driveHead = Ui.row(ctx);
        TextView driveIcon = Ui.icon(ctx, "⛁", Ui.ACCENT2);
        driveIcon.setBackground(Ui.rounded(ctx, Ui.CARD_HI, Ui.LINE, 12));
        driveIcon.setPadding(Ui.dp(ctx, 9), Ui.dp(ctx, 5), Ui.dp(ctx, 9), Ui.dp(ctx, 5));
        driveHead.addView(driveIcon);
        LinearLayout driveTitles = Ui.column(ctx);
        LinearLayout.LayoutParams dtp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        dtp.leftMargin = Ui.dp(ctx, 10);
        driveTitles.addView(Ui.text(ctx, "ClawRoot 共享盘", 14, Ui.INK, true));
        driveStatus = Ui.text(ctx, "检查中…", 11, Ui.MUTED, false);
        driveTitles.addView(driveStatus);
        driveHead.addView(driveTitles, dtp);
        drive.addView(driveHead);
        drivePath = Ui.mono(ctx, "", 11, Ui.MUTED);
        drivePath.setPadding(0, Ui.dp(ctx, 8), 0, 0);
        drive.addView(drivePath);
        LinearLayout driveActions = Ui.row(ctx);
        driveActions.setPadding(0, Ui.dp(ctx, 10), 0, 0);
        TextView openDrive = Ui.button(ctx, "打开", true);
        openDrive.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                host.openDriveFolder();
            }
        });
        TextView syncDrive = Ui.button(ctx, "同步全部", false);
        syncDrive.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                host.refreshDrive();
                host.toast("正在同步共享盘…");
            }
        });
        LinearLayout.LayoutParams dp1 = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        dp1.rightMargin = Ui.dp(ctx, 8);
        driveActions.addView(openDrive, dp1);
        driveActions.addView(syncDrive, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        drive.addView(driveActions);
        content.addView(drive);
        content.addView(Ui.spacer(ctx, 14));

        // -------------------------------------------------------- container bar
        LinearLayout bar = Ui.row(ctx);
        LinearLayout selector = Ui.card(ctx);
        selector.setPadding(Ui.dp(ctx, 14), Ui.dp(ctx, 10), Ui.dp(ctx, 14), Ui.dp(ctx, 10));
        LinearLayout selectorRow = Ui.row(ctx);
        selectorRow.addView(Ui.icon(ctx, "▣", Ui.ACCENT));
        containerLabel = Ui.text(ctx, "选择容器", 14, Ui.INK, true);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        clp.leftMargin = Ui.dp(ctx, 8);
        selectorRow.addView(containerLabel, clp);
        selectorRow.addView(Ui.icon(ctx, "▾", Ui.MUTED));
        selector.addView(selectorRow);
        bar.addView(selector, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView refresh = Ui.button(ctx, "刷新", false);
        LinearLayout.LayoutParams refreshParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        refreshParams.leftMargin = Ui.dp(ctx, 8);
        refresh.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                load(path);
            }
        });
        bar.addView(refresh, refreshParams);
        content.addView(bar);

        selector.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                chooseContainer();
            }
        });

        content.addView(Ui.spacer(ctx, 12));

        LinearLayout pathRow = Ui.row(ctx);
        TextView up = Ui.button(ctx, "↩ 上一级", false);
        up.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String parent = path.equals("/") ? "/" : path.substring(0, path.lastIndexOf('/'));
                if (parent.isEmpty()) {
                    parent = "/";
                }
                load(parent);
            }
        });
        pathRow.addView(up);
        pathLabel = Ui.text(ctx, "/", 12, Ui.MUTED, false);
        LinearLayout.LayoutParams pathParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        pathParams.leftMargin = Ui.dp(ctx, 10);
        pathLabel.setSingleLine(true);
        pathRow.addView(pathLabel, pathParams);
        content.addView(pathRow);
        content.addView(Ui.spacer(ctx, 10));

        list = Ui.column(ctx);
        content.addView(list);

        root = Ui.scroller(ctx, content);
        App.get().addDataListener(new App.DataListener() {
            @Override
            public void onData(String what) {
                if ("containers".equals(what)) {
                    syncContainer();
                } else if ("drive".equals(what)) {
                    renderDrive();
                }
            }
        });
        renderDrive();
    }

    public View view() {
        return root;
    }

    public void open(String name) {
        container = name;
        path = "/";
        syncContainer();
        load("/");
    }

    public void refresh() {
        syncContainer();
        renderDrive();
        if (!container.isEmpty()) {
            load(path);
        }
    }

    private void renderDrive() {
        JSONObject drive = App.get().drive;
        if (drive == null || drive.length() == 0) {
            driveStatus.setText("尚未准备共享盘");
            drivePath.setText("");
            return;
        }
        String rootPath = drive.optString("root", "");
        boolean writable = drive.optBoolean("writable", false);
        driveStatus.setText((writable ? "● 可写 · " : "● 受限 · ") + drive.optString("mode", "auto"));
        driveStatus.setTextColor(writable ? Ui.GOOD : Ui.WARN);
        drivePath.setText(rootPath);
    }

    private void syncContainer() {
        App app = App.get();
        JSONArray containers = app.containers;
        boolean exists = false;
        for (int i = 0; i < containers.length(); i++) {
            JSONObject c = containers.optJSONObject(i);
            if (c != null && container.equals(c.optString("name"))) {
                exists = true;
            }
        }
        if (!exists) {
            container = containers.length() > 0
                    ? containers.optJSONObject(0).optString("name") : "";
            path = "/";
        }
        containerLabel.setText(container.isEmpty() ? "尚未安装容器" : container);
        pathLabel.setText(path);
    }

    private void chooseContainer() {
        App app = App.get();
        final JSONArray containers = app.containers;
        if (containers.length() == 0) {
            host.toast("请先安装容器");
            return;
        }
        String[] names = new String[containers.length()];
        for (int i = 0; i < containers.length(); i++) {
            names[i] = containers.optJSONObject(i).optString("name");
        }
        Popup.list(host, "选择容器", names, new Popup.IndexListener() {
            @Override
            public void onIndex(int index) {
                JSONArray list = App.get().containers;
                if (list == null || index < 0 || index >= list.length()) {
                    return;
                }
                container = list.optJSONObject(index).optString("name");
                path = "/";
                syncContainer();
                load("/");
            }
        });
    }

    private void load(final String target) {
        final Context ctx = host;
        if (container.isEmpty()) {
            list.removeAllViews();
            list.addView(Ui.text(ctx, "请先安装容器", 13, Ui.MUTED, false));
            return;
        }
        path = target;
        pathLabel.setText(target);
        list.removeAllViews();
        list.addView(Ui.text(ctx, "加载中…", 13, Ui.MUTED, false));
        App.get().api.get("/api/containers/" + container + "/files?path="
                + android.net.Uri.encode(target), new io.clawroot.app.Api.Callback() {
            @Override
            public void onResult(JSONObject result, String error) {
                list.removeAllViews();
                if (error != null) {
                    list.addView(Ui.text(ctx, "读取失败: " + error, 13, Ui.BAD, false));
                    return;
                }
                path = result.optString("path", target);
                pathLabel.setText(path);
                JSONArray items = result.optJSONArray("items");
                if (items == null || items.length() == 0) {
                    list.addView(Ui.text(ctx, "空目录", 13, Ui.MUTED, false));
                    return;
                }
                LinearLayout box = Ui.card(ctx);
                box.setPadding(Ui.dp(ctx, 4), Ui.dp(ctx, 4), Ui.dp(ctx, 4), Ui.dp(ctx, 4));
                for (int i = 0; i < items.length(); i++) {
                    final JSONObject item = items.optJSONObject(i);
                    if (item == null) {
                        continue;
                    }
                    if (i > 0) {
                        box.addView(Ui.divider(ctx));
                    }
                    box.addView(buildRow(ctx, item));
                }
                list.addView(box);
            }
        });
    }

    private View buildRow(final Context ctx, final JSONObject item) {
        final String name = item.optString("name");
        final boolean dir = item.optBoolean("dir", false);
        LinearLayout row = Ui.row(ctx);
        int padH = Ui.dp(ctx, 12);
        row.setPadding(padH, Ui.dp(ctx, 12), padH, Ui.dp(ctx, 12));
        row.setClickable(true);
        TextView icon = Ui.text(ctx, dir ? "▸" : "·", 15, dir ? Ui.ACCENT2 : Ui.MUTED, true);
        icon.setGravity(Gravity.CENTER);
        row.addView(icon, new LinearLayout.LayoutParams(Ui.dp(ctx, 22),
                ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView label = Ui.text(ctx, name + (item.optString("link", "").isEmpty() ? ""
                : " → " + item.optString("link")), 13, Ui.INK, false);
        label.setSingleLine(true);
        row.addView(label, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (!dir) {
            TextView size = Ui.text(ctx, ContainerTools.humanSize(item.optLong("size")),
                    11, Ui.MUTED, false);
            row.addView(size);
        }
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String base = path.equals("/") ? "" : path;
                if (dir) {
                    load(base + "/" + name);
                } else {
                    preview(base + "/" + name);
                }
            }
        });
        return row;
    }

    private void preview(final String filePath) {
        final Context ctx = host;
        final Sheet sheet = Sheet.create(ctx, filePath);
        sheet.content.addView(Ui.text(ctx, "正在读取…", 13, Ui.MUTED, false));
        sheet.show();
        App.get().api.get("/api/containers/" + container + "/file?path="
                + android.net.Uri.encode(filePath), new io.clawroot.app.Api.Callback() {
            @Override
            public void onResult(JSONObject result, String error) {
                sheet.content.removeAllViews();
                if (error != null) {
                    sheet.content.addView(Ui.text(ctx, "读取失败: " + error, 13, Ui.BAD, false));
                    return;
                }
                if (result.optBoolean("text", false)) {
                    TextView text = Ui.mono(ctx, result.optString("data"), 12, Ui.INK);
                    text.setTextIsSelectable(true);
                    android.widget.ScrollView scroll = new android.widget.ScrollView(ctx);
                    scroll.addView(text);
                    LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(ctx, 420));
                    sheet.content.addView(scroll, params);
                } else {
                    sheet.content.addView(Ui.text(ctx, "二进制文件 · "
                            + ContainerTools.humanSize(result.optLong("size")), 13, Ui.MUTED, false));
                    TextView hostPath = Ui.mono(ctx, result.optString("host"), 12, Ui.ACCENT2);
                    hostPath.setTextIsSelectable(true);
                    sheet.content.addView(hostPath);
                    TextView copy = Ui.button(ctx, "复制主机路径", false);
                    copy.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            ContainerTools.copy(ctx, "clawroot", result.optString("host"));
                            host.toast("已复制");
                        }
                    });
                    LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    params.topMargin = Ui.dp(ctx, 12);
                    sheet.content.addView(copy, params);
                }
            }
        });
    }
}
