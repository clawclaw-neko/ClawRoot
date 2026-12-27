package io.clawroot.app.ui;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import io.clawroot.app.App;
import io.clawroot.app.ContainerTools;
import io.clawroot.app.EngineCli;
import io.clawroot.app.Toolbox;

/**
 * Toolbox presented as the app's own bottom sheet. It deliberately avoids
 * any platform dialog: every prompt, list and the log live inside the
 * {@link Sheet} layout so the look matches the rest of the interface.
 */
public final class ToolsSheet {

    private final Activity host;
    private final Sheet sheet;
    private String container;
    private EngineCli.Handle running;

    private ToolsSheet(Activity host, String container) {
        this.host = host;
        this.container = container == null ? "" : container;
        this.sheet = Sheet.create(host, "工具箱");
    }

    public static void open(Activity host, String container) {
        ToolsSheet tools = new ToolsSheet(host, container);
        tools.renderList();
        tools.sheet.show();
    }

    private void renderList() {
        final Context ctx = host;
        LinearLayout content = sheet.content;
        content.removeAllViews();

        LinearLayout head = Ui.row(ctx);
        TextView name = Ui.text(ctx, container.isEmpty() ? "选择容器" : container, 15, Ui.INK, true);
        head.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView switchBtn = Ui.button(ctx, "切换", false);
        Anim.press(switchBtn, new Runnable() {
            @Override
            public void run() {
                renderContainers();
            }
        });
        head.addView(switchBtn);
        content.addView(head);
        content.addView(Ui.spacer(ctx, 8));

        List<Toolbox.Tool> tools = Toolbox.tools();
        for (final Toolbox.Tool tool : tools) {
            LinearLayout card = Ui.card(ctx);
            LinearLayout titleRow = Ui.row(ctx);
            titleRow.addView(Ui.text(ctx, tool.title, 14, Ui.INK, true),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            if (tool.heavy) {
                titleRow.addView(Ui.badge(ctx, "较大", Ui.WARN));
            }
            card.addView(titleRow);
            card.addView(Ui.text(ctx, tool.description, 11, Ui.MUTED, false));
            final View.OnClickListener click = new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (container.isEmpty()) {
                        Ui.toast(host, "请先选择容器");
                        renderContainers();
                        return;
                    }
                    if (tool.fields == null || tool.fields.length == 0) {
                        execute(tool, new String[0]);
                    } else {
                        renderForm(tool);
                    }
                }
            };
            card.setOnClickListener(click);
            card.setClickable(true);
            Anim.press(card, new Runnable() {
                @Override
                public void run() {
                    click.onClick(card);
                }
            });
            content.addView(card);
            content.addView(Ui.spacer(ctx, 8));
        }
    }

    private void renderContainers() {
        final Context ctx = host;
        LinearLayout content = sheet.content;
        content.removeAllViews();
        content.addView(Ui.text(ctx, "选择容器", 15, Ui.INK, true));
        content.addView(Ui.spacer(ctx, 8));
        JSONArray list = App.get().containers;
        if (list == null || list.length() == 0) {
            content.addView(Ui.text(ctx, "还没有容器，请先安装。", 12, Ui.MUTED, false));
            return;
        }
        for (int i = 0; i < list.length(); i++) {
            final JSONObject c = list.optJSONObject(i);
            if (c == null) {
                continue;
            }
            final String n = c.optString("name");
            TextView chip = Ui.chip(ctx, n + "  " + c.optString("distro"), n.equals(container));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.bottomMargin = Ui.dp(ctx, 6);
            content.addView(chip, params);
            Anim.press(chip, new Runnable() {
                @Override
                public void run() {
                    container = n;
                    renderList();
                }
            });
        }
    }

    private void renderForm(final Toolbox.Tool tool) {
        final Context ctx = host;
        LinearLayout content = sheet.content;
        content.removeAllViews();
        content.addView(Ui.text(ctx, tool.title, 16, Ui.INK, true));
        content.addView(Ui.text(ctx, tool.description, 12, Ui.MUTED, false));
        content.addView(Ui.spacer(ctx, 10));
        final EditText[] inputs = new EditText[tool.fields.length];
        for (int i = 0; i < tool.fields.length; i++) {
            EditText edit = Ui.input(ctx, tool.hints != null && i < tool.hints.length
                    ? tool.hints[i] : tool.fields[i], "");
            edit.setInputType(tool.secret != null && i < tool.secret.length && tool.secret[i]
                    ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD
                    : InputType.TYPE_CLASS_TEXT);
            inputs[i] = edit;
            content.addView(Ui.field(ctx, tool.fields[i], edit));
            content.addView(Ui.spacer(ctx, 8));
        }
        LinearLayout actions = Ui.row(ctx);
        TextView back = Ui.button(ctx, "返回", false);
        Anim.press(back, new Runnable() {
            @Override
            public void run() {
                renderList();
            }
        });
        TextView run = Ui.button(ctx, "执行", true);
        Anim.press(run, new Runnable() {
            @Override
            public void run() {
                String[] values = new String[inputs.length];
                for (int i = 0; i < inputs.length; i++) {
                    values[i] = inputs[i].getText().toString().trim();
                    if (values[i].isEmpty()) {
                        Ui.toast(host, tool.fields[i] + " 不能为空");
                        return;
                    }
                    if (tool.secret == null || i >= tool.secret.length || !tool.secret[i]) {
                        if (!Toolbox.validName(values[i])) {
                            Ui.toast(host, tool.fields[i] + " 只能包含字母、数字、点、下划线和短横线");
                            return;
                        }
                    }
                }
                execute(tool, values);
            }
        });
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        p.rightMargin = Ui.dp(ctx, 8);
        actions.addView(back, p);
        actions.addView(run, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        content.addView(actions);
    }

    private void renderRunning(String title) {
        final Context ctx = host;
        LinearLayout content = sheet.content;
        content.removeAllViews();
        content.addView(Ui.text(ctx, title, 15, Ui.INK, true));
        final TextView status = Ui.text(ctx, "运行中…", 11, Ui.WARN, false);
        content.addView(status);
        final TextView log = Ui.mono(ctx, "", 10, Ui.MUTED);
        log.setTextIsSelectable(true);
        android.widget.ScrollView scroll = new android.widget.ScrollView(ctx);
        scroll.addView(log);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(ctx, 260));
        p.topMargin = Ui.dp(ctx, 8);
        content.addView(scroll, p);
        TextView stop = Ui.button(ctx, "停止 / 关闭", false);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sp.topMargin = Ui.dp(ctx, 10);
        Anim.press(stop, new Runnable() {
            @Override
            public void run() {
                if (running != null) {
                    running.cancel();
                }
                sheet.dismiss();
            }
        });
        content.addView(stop, sp);
        sheet.content.setTag(log);
        sheet.content.setTag(android.R.id.text1, status);
        this.logView = log;
        this.statusView = status;
    }

    private TextView logView;
    private TextView statusView;

    private void append(String line) {
        if (logView == null) {
            return;
        }
        CharSequence before = logView.getText();
        StringBuilder sb = new StringBuilder(before == null ? "" : before);
        sb.append(line).append('\n');
        if (sb.length() > 40000) {
            sb.delete(0, sb.length() - 40000);
        }
        logView.setText(sb);
    }

    private void execute(final Toolbox.Tool tool, final String[] values) {
        if (running != null) {
            Ui.toast(host, "已有工具正在运行");
            return;
        }
        if (tool.backup || "backup".equals(tool.id)) {
            runBackup();
            return;
        }
        renderRunning(tool.title);
        host.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (statusView != null) {
                    statusView.setText("运行中…");
                }
            }
        });
        final String script;
        try {
            script = tool.builder.build(values);
        } catch (Exception e) {
            append("构建脚本失败: " + e.getMessage());
            return;
        }
        running = EngineCli.exec(host, container, script, new EngineCli.Sink() {
            @Override
            public void onLine(final String line) {
                host.runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        append(line);
                    }
                });
            }

            @Override
            public void onDone(final int code, final String error) {
                host.runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        running = null;
                        if (statusView != null) {
                            if (error != null && !error.isEmpty()) {
                                statusView.setText("结束: " + error);
                                statusView.setTextColor(Ui.BAD);
                            } else if (code == 0) {
                                statusView.setText("完成");
                                statusView.setTextColor(Ui.GOOD);
                                Anim.pulse(statusView);
                            } else {
                                statusView.setText("失败，退出码 " + code);
                                statusView.setTextColor(Ui.BAD);
                            }
                        }
                        if ("rename-root".equals(tool.id) && code == 0 && values.length > 0) {
                            switchDefaultUser(values[0]);
                        }
                    }
                });
            }
        });
    }

    private void runBackup() {
        renderRunning("备份容器 " + container);
        String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date());
        final File file = new File(EngineCli.backupsDir(host), container + "-" + stamp + ".tar.xz");
        append("输出: " + file.getAbsolutePath());
        running = EngineCli.run(host, java.util.Arrays.asList("backup", container,
                "-o", file.getAbsolutePath()), new EngineCli.Sink() {
            @Override
            public void onLine(final String line) {
                host.runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        append(line);
                    }
                });
            }

            @Override
            public void onDone(final int code, final String error) {
                host.runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        running = null;
                        if (code == 0) {
                            ContainerTools.copy(host, "clawroot", file.getAbsolutePath());
                            if (statusView != null) {
                                statusView.setText("备份完成，路径已复制");
                                statusView.setTextColor(Ui.GOOD);
                            }
                        } else if (statusView != null) {
                            statusView.setText("备份失败: " + (error == null ? "exit " + code : error));
                            statusView.setTextColor(Ui.BAD);
                        }
                    }
                });
            }
        });
    }

    private void switchDefaultUser(final String user) {
        JSONObject cfg = App.get().settings;
        if (cfg == null) {
            return;
        }
        try {
            JSONObject next = new JSONObject(cfg.toString());
            next.put("default_user", user);
            App.get().saveSettings(next, new io.clawroot.app.Api.Callback() {
                @Override
                public void onResult(JSONObject result, String error) {
                    Ui.toast(host, error == null ? "默认登录用户已切换为 " + user
                            : "请在设置中把默认用户改为 " + user);
                }
            });
        } catch (Exception ignored) {
        }
    }
}
