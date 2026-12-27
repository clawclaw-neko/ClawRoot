package io.clawroot.app.ui;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

import io.clawroot.app.App;
import io.clawroot.app.ContainerTools;
import io.clawroot.app.MainActivity;

/** Sheet with maintenance actions for one container. */
public final class ContainerActions {

    private ContainerActions() {
    }

    public static void open(final MainActivity host, final JSONObject container) {
        final Context ctx = host;
        final String name = container.optString("name");
        final Sheet sheet = Sheet.create(ctx, name);
        final LinearLayout content = sheet.content;

        LinearLayout logBox = Ui.column(ctx);
        final TextView log = Ui.mono(ctx, "", 12, Ui.MUTED);
        logBox.setBackground(Ui.rounded(ctx, Ui.BG, Ui.LINE, 12));
        int pad = Ui.dp(ctx, 10);
        logBox.setPadding(pad, pad, pad, pad);
        logBox.addView(log);

        content.addView(Ui.text(ctx, "维护操作", 13, Ui.MUTED, true));
        content.addView(Ui.spacer(ctx, 8));

        addAction(ctx, content, "工具箱（桌面 / 用户 / 镜像）", new Runnable() {
            @Override
            public void run() {
                sheet.dismiss();
                host.openTools(name);
            }
        });
        addAction(ctx, content, "启动文件（自动运行）", new Runnable() {
            @Override
            public void run() {
                startupEditor(host, name);
            }
        });
        addAction(ctx, content, "完整性检查", new Runnable() {
            @Override
            public void run() {
                log.setText("正在检查…");
                App.get().containerAction(name, "check", null, new ApiCallback(log, host) {
                    @Override
                    void success(JSONObject result) {
                        if (result.optBoolean("ok", false)) {
                            log.setText("完整性检查通过\n缺失 " + result.optInt("missing")
                                    + " · 变更 " + result.optInt("changed"));
                        } else {
                            StringBuilder sb = new StringBuilder("发现异常\n缺失 ")
                                    .append(result.optInt("missing")).append(" · 变更 ")
                                    .append(result.optInt("changed"));
                            org.json.JSONArray issues = result.optJSONArray("issues");
                            if (issues != null) {
                                int limit = Math.min(issues.length(), 8);
                                for (int i = 0; i < limit; i++) {
                                    JSONObject issue = issues.optJSONObject(i);
                                    if (issue != null) {
                                        sb.append('\n').append(issue.optString("kind")).append(' ')
                                                .append(issue.optString("path"));
                                    }
                                }
                            }
                            log.setText(sb.toString());
                        }
                    }
                });
            }
        });
        addAction(ctx, content, "修复容器", new Runnable() {
            @Override
            public void run() {
                log.setText("正在修复…");
                App.get().containerAction(name, "repair", null, new ApiCallback(log, host) {
                    @Override
                    void success(JSONObject result) {
                        log.setText("已恢复文件 " + result.optInt("restored") + " 个");
                    }
                });
            }
        });
        addAction(ctx, content, "补全文件", new Runnable() {
            @Override
            public void run() {
                log.setText("正在补全…");
                App.get().containerAction(name, "complete", null, new ApiCallback(log, host) {
                    @Override
                    void success(JSONObject result) {
                        log.setText("已补齐文件 " + result.optInt("restored") + " 个");
                    }
                });
            }
        });
        addAction(ctx, content, "修复执行权限", new Runnable() {
            @Override
            public void run() {
                log.setText("正在核对 manifest…");
                new Thread(new Runnable() {
                    @Override
                    public void run() {
                        final String result = ContainerTools.fixExecPermissions(container);
                        host.runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                log.setText(result);
                            }
                        });
                    }
                }, "clawroot-fix-perm").start();
            }
        });
        addAction(ctx, content, "挂载到系统文件管理器", new Runnable() {
            @Override
            public void run() {
                if (!ensureStoragePermission(host)) {
                    log.setText("需要存储权限：请在弹出的授权窗口点击「允许」，然后再次点击挂载。");
                    return;
                }
                log.setText("正在准备共享存储目录…");
                JSONObject body = new JSONObject();
                try {
                    body.put("mode", "auto");
                } catch (Exception ignored) {
                }
                App.get().containerAction(name, "drive", body, new ApiCallback(log, host) {
                    @Override
                    void success(JSONObject result) {
                        String target = result.optString("target", "");
                        String doc = result.optString("document_uri", "");
                        boolean writable = result.optBoolean("writable", false);
                        log.setText("路径: " + target
                                + "\n可写: " + (writable ? "是" : "否（请授予存储权限）")
                                + "\n已复制到剪贴板"
                                + (doc.isEmpty() ? "" : "\n文件管理器地址: " + doc));
                        ContainerTools.copy(ctx, "clawroot", target);
                        openInFileManager(host, target);
                    }

                    @Override
                    void failure(String error) {
                        log.setText("挂载失败: " + error
                                + "\n\n如果提示权限不足：请在系统设置 → 应用 → ClawRoot → 权限中开启「所有文件访问权限」，然后重试。");
                    }
                });
            }
        });
        addAction(ctx, content, "复制 rootfs 路径", new Runnable() {
            @Override
            public void run() {
                String path = container.optString("rootfs");
                ContainerTools.copy(ctx, "clawroot", path);
                log.setText("已复制: " + path);
            }
        });
        addAction(ctx, content, "重置容器（清空数据）", new Runnable() {
            @Override
            public void run() {
                Ui.confirm(host, "重置容器", "重置会删除容器内的所有数据，继续？", new Runnable() {
                    @Override
                    public void run() {
                        log.setText("正在重置…");
                        App.get().containerAction(name, "reset", null, new ApiCallback(log, host) {
                            @Override
                            void success(JSONObject result) {
                                log.setText("已重置");
                                App.get().loadContainers(null);
                            }
                        });
                    }
                });
            }
        });
        addAction(ctx, content, "删除容器", new Runnable() {
            @Override
            public void run() {
                Ui.confirm(host, "删除容器", "删除容器 " + name + "？", new Runnable() {
                    @Override
                    public void run() {
                        log.setText("正在删除…");
                        App.get().containerAction(name, "remove", null, new ApiCallback(log, host) {
                            @Override
                            void success(JSONObject result) {
                                App.get().loadContainers(null);
                                sheet.dismiss();
                                host.toast("已删除 " + name);
                            }
                        });
                    }
                });
            }
        });

        content.addView(Ui.spacer(ctx, 14));
        content.addView(logBox);
        sheet.show();
    }

    /** Editor for /root/.clawroot/startup.sh, executed when the container terminal starts. */
    static void startupEditor(final MainActivity host, final String name) {
        final Sheet sheet = Sheet.create(host, "启动文件 · " + name);
        final Context ctx = host;
        final android.widget.EditText editor = Ui.input(host, "#!/bin/sh\n# 启动时执行", "");
        editor.setSingleLine(false);
        editor.setMinLines(8);
        editor.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);
        editor.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        sheet.content.addView(Ui.text(host, "容器终端启动时自动执行 /root/.clawroot/startup.sh。", 12, Ui.MUTED, false));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(host, 220));
        params.topMargin = Ui.dp(host, 10);
        sheet.content.addView(editor, params);
        final TextView status = Ui.text(host, "加载中…", 11, Ui.MUTED, false);
        sheet.content.addView(status);
        io.clawroot.app.App.get().api.get("/api/containers/" + name + "/startup",
                new io.clawroot.app.Api.Callback() {
                    @Override
                    public void onResult(org.json.JSONObject result, String error) {
                        if (error != null) {
                            status.setText("读取失败: " + error);
                            return;
                        }
                        editor.setText(result.optString("script", ""));
                        status.setText(result.optBoolean("exists", false)
                                ? "已加载现有启动文件" : "尚未创建，保存后生效");
                    }
                });
        TextView save = Ui.button(host, "保存并启用", true);
        LinearLayout.LayoutParams saveParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        saveParams.topMargin = Ui.dp(host, 12);
        Anim.press(save, new Runnable() {
            @Override
            public void run() {
                try {
                    org.json.JSONObject body = new org.json.JSONObject();
                    body.put("script", editor.getText().toString());
                    io.clawroot.app.App.get().api.post("/api/containers/" + name + "/startup", body,
                            new io.clawroot.app.Api.Callback() {
                                @Override
                                public void onResult(org.json.JSONObject result, String error) {
                                    if (error == null) {
                                        status.setText("已保存，下次启动终端时执行");
                                        status.setTextColor(Ui.GOOD);
                                        host.toast("启动文件已保存");
                                    } else {
                                        status.setText("保存失败: " + error);
                                        status.setTextColor(Ui.BAD);
                                    }
                                }
                            });
                } catch (Exception e) {
                    status.setText("保存失败: " + e.getMessage());
                }
            }
        });
        sheet.content.addView(save, saveParams);
        sheet.show();
    }

    /**
     * Termux-style storage permission flow. Termux has targetSdk 28 and asks for
     * READ/WRITE_EXTERNAL_STORAGE at runtime; on Android 11+ that legacy grant
     * still allows writing to shared storage, so the heavy "all files" toggle is
     * only used as a fallback when the runtime grant is denied.
     */
    /** Remembers the mount request so it can resume after the permission dialog. */
    private static Runnable pendingMount;

    static boolean ensureStoragePermission(final MainActivity host) {
        String write = android.Manifest.permission.WRITE_EXTERNAL_STORAGE;
        String read = android.Manifest.permission.READ_EXTERNAL_STORAGE;
        if (host.checkSelfPermission(write) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            return true;
        }
        if (android.os.Build.VERSION.SDK_INT >= 30
                && android.os.Environment.isExternalStorageManager()) {
            return true;
        }
        if (host.shouldShowRequestPermissionRationale(write)) {
            // The user denied before; explain once before asking again.
            Ui.toast(host, "需要存储权限才能把容器放到文件管理器中");
        }
        host.requestPermissions(new String[]{read, write}, 3301);
        return false;
    }

    /** Opens the public container folder in the system file manager when possible. */
    static void openInFileManager(final MainActivity host, String path) {
        try {
            String rel = path.startsWith("/storage/emulated/0/")
                    ? path.substring("/storage/emulated/0/".length())
                    : path.startsWith("/sdcard/") ? path.substring("/sdcard/".length()) : "";
            if (rel.isEmpty()) {
                return;
            }
            String id = android.net.Uri.encode(rel);
            android.content.Intent intent = new android.content.Intent(android.content.Intent.ACTION_VIEW);
            intent.setDataAndType(android.net.Uri.parse(
                    "content://com.android.externalstorage.documents/document/primary%3A" + id),
                    "vnd.android.document/directory");
            intent.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
            host.startActivity(intent);
        } catch (Exception ignored) {
            // The path was already copied; the user can paste it into any file manager.
        }
    }

    private static void addAction(Context ctx, LinearLayout parent, String label, final Runnable action) {
        TextView button = Ui.button(ctx, label, false);
        button.setGravity(android.view.Gravity.CENTER);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = Ui.dp(ctx, 8);
        parent.addView(button, params);
        button.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                action.run();
            }
        });
    }

    private abstract static class ApiCallback implements io.clawroot.app.Api.Callback {
        private final TextView log;
        private final MainActivity host;

        ApiCallback(TextView log, MainActivity host) {
            this.log = log;
            this.host = host;
        }

        @Override
        public void onResult(JSONObject result, String error) {
            if (error != null) {
                failure(error);
                return;
            }
            try {
                success(result == null ? new JSONObject() : result);
            } catch (Exception e) {
                failure(String.valueOf(e.getMessage()));
            }
        }

        /** Default failure handling: show the error in the sheet log. */
        void failure(String error) {
            log.setText("失败: " + error);
        }

        abstract void success(JSONObject result);
    }
}
