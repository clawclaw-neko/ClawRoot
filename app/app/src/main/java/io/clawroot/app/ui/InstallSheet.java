package io.clawroot.app.ui;

import android.content.res.ColorStateList;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Color;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import io.clawroot.app.App;
import io.clawroot.app.ContainerTools;
import io.clawroot.app.MainActivity;

/**
 * Install sheet.
 *
 * <p>Only one job per container name can exist. While a job runs the primary button is disabled
 * and re-opening the sheet for the same container attaches to the running job instead of posting
 * a second install request, which is exactly what the engine would otherwise accept.</p>
 */
public final class InstallSheet {

    private InstallSheet() {
    }

    public static void open(final MainActivity host, final JSONObject distro) {
        open(host, distro, null);
    }

    public static void open(final MainActivity host, final JSONObject distro, String presetName) {
        final Context ctx = host;
        final App app = App.get();
        final String distroId = distro.optString("id");
        final Sheet sheet = Sheet.create(ctx, "安装 " + distro.optString("title", distroId));
        final LinearLayout content = sheet.content;

        final JSONArray prefer = distro.optJSONArray("prefer");
        final String[] releases;
        if (prefer != null && prefer.length() > 0) {
            releases = new String[prefer.length()];
            for (int i = 0; i < prefer.length(); i++) {
                releases[i] = prefer.optString(i);
            }
        } else {
            releases = new String[]{"latest"};
        }

        final String[] selectedRelease = {releases[0]};
        final String[] selectedRegion = {
                app.settings == null ? "auto" : app.settings.optString("region", "auto")
        };

        content.addView(Ui.text(ctx, "版本", 12, Ui.MUTED, false));
        final LinearLayout releaseRow = Ui.row(ctx);
        releaseRow.setPadding(0, Ui.dp(ctx, 6), 0, Ui.dp(ctx, 6));
        for (int i = 0; i < releases.length; i++) {
            final String release = releases[i];
            final TextView chip = Ui.chip(ctx, release, i == 0);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            params.rightMargin = Ui.dp(ctx, 6);
            releaseRow.addView(chip, params);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selectedRelease[0] = release;
                    for (int j = 0; j < releaseRow.getChildCount(); j++) {
                        View child = releaseRow.getChildAt(j);
                        child.setSelected(child == v);
                        if (child instanceof TextView) {
                            styleChip((TextView) child, child == v);
                        }
                    }
                }
            });
        }
        content.addView(releaseRow);

        content.addView(Ui.spacer(ctx, 10));
        final EditText nameInput = Ui.input(ctx, "容器名称", presetName != null ? presetName : distroId);
        nameInput.setInputType(InputType.TYPE_CLASS_TEXT);
        content.addView(Ui.field(ctx, "容器名称", nameInput));

        content.addView(Ui.text(ctx, "下载源", 12, Ui.MUTED, false));
        final LinearLayout regionRow = Ui.row(ctx);
        regionRow.setPadding(0, Ui.dp(ctx, 6), 0, Ui.dp(ctx, 6));
        final String[][] regions = {{"auto", "自动"}, {"cn", "国内镜像"}, {"global", "海外官方"}};
        for (int i = 0; i < regions.length; i++) {
            final String value = regions[i][0];
            final TextView chip = Ui.chip(ctx, regions[i][1], value.equals(selectedRegion[0]));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            params.rightMargin = Ui.dp(ctx, 6);
            regionRow.addView(chip, params);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selectedRegion[0] = value;
                    for (int j = 0; j < regionRow.getChildCount(); j++) {
                        View child = regionRow.getChildAt(j);
                        if (child instanceof TextView) {
                            styleChip((TextView) child, child == v);
                        }
                    }
                }
            });
        }
        content.addView(regionRow);

        LinearLayout progressBox = Ui.card(ctx);
        final TextView stage = Ui.text(ctx, "尚未开始", 13, Ui.INK, true);
        final ProgressBar bar = new ProgressBar(ctx, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setProgress(0);
        bar.setIndeterminate(false);
        bar.setProgressTintList(ColorStateList.valueOf(Ui.ACCENT));
        bar.setProgressBackgroundTintList(ColorStateList.valueOf(0xFF1B2740));
        LinearLayout.LayoutParams barParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(ctx, 8));
        barParams.topMargin = Ui.dp(ctx, 10);
        barParams.bottomMargin = Ui.dp(ctx, 8);
        final TextView logView = Ui.mono(ctx, "", 11, Ui.MUTED);
        progressBox.addView(stage);
        progressBox.addView(bar, barParams);
        progressBox.addView(logView);
        content.addView(Ui.spacer(ctx, 12));
        content.addView(progressBox);

        final TextView primary = Ui.button(ctx, "开始安装", true);
        LinearLayout.LayoutParams primaryParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        primaryParams.topMargin = Ui.dp(ctx, 14);
        content.addView(primary, primaryParams);

        final TextView hint = Ui.text(ctx, "", 11, Ui.WARN, false);
        content.addView(hint);

        // Bind to an existing job, if any, right away.
        final App.Job[] bound = {null};
        final boolean[] submitting = {false};
        final boolean[] finished = {false};

        final App.JobListener listener = new App.JobListener() {
            @Override
            public void onJob(App.Job job) {
                if (bound[0] == null || !job.name.equals(bound[0].name)) {
                    return;
                }
                if (job != bound[0]) {
                    return;
                }
                renderJob(job, stage, bar, logView, primary, hint, submitting);
                if (!job.running) {
                    if (job.error != null && !job.error.isEmpty()) {
                        primary.setText("重试安装");
                        primary.setEnabled(true);
                        primary.setAlpha(1f);
                        submitting[0] = false;
                    } else if (!finished[0]) {
                        finished[0] = true;
                        onFinished(host, app, sheet, nameInput, job);
                    }
                }
            }
        };
        app.addJobListener(listener);
        sheet.dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface dialog) {
                app.removeJobListener(listener);
            }
        });

        App.Job existing = app.activeJob(nameInput.getText().toString().trim());
        if (existing != null) {
            bound[0] = existing;
            renderJob(existing, stage, bar, logView, primary, hint, submitting);
        }

        primary.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (submitting[0]) {
                    return;
                }
                if (bound[0] != null && bound[0].running) {
                    host.toast("该容器正在安装中");
                    return;
                }
                final String name = nameInput.getText().toString().trim();
                if (!validName(name)) {
                    hint.setText("名称只能包含字母、数字、点、下划线和短横线");
                    return;
                }
                hint.setText("");
                App.Job active = app.activeJob(name);
                if (active != null) {
                    bound[0] = active;
                    renderJob(active, stage, bar, logView, primary, hint, submitting);
                    host.toast("该容器已有安装任务");
                    return;
                }
                submitting[0] = true;
                primary.setEnabled(false);
                primary.setAlpha(0.55f);
                primary.setText("安装中…");
                stage.setText("正在解析镜像…");
                bar.setIndeterminate(true);
                logView.setText("");

                app.startInstall(distroId, selectedRelease[0], name, selectedRegion[0],
                        new io.clawroot.app.Api.Callback() {
                            @Override
                            public void onResult(JSONObject result, String error) {
                                if (error != null) {
                                    submitting[0] = false;
                                    primary.setEnabled(true);
                                    primary.setAlpha(1f);
                                    primary.setText("开始安装");
                                    bar.setIndeterminate(false);
                                    stage.setText("启动安装失败");
                                    hint.setText(error);
                                    return;
                                }
                                App.Job job = app.activeJob(name);
                                if (job == null) {
                                    job = app.findJob(name);
                                }
                                if (job != null) {
                                    bound[0] = job;
                                    renderJob(job, stage, bar, logView, primary, hint, submitting);
                                }
                            }
                        });
            }
        });

        sheet.show();
        Anim.enter(content, 0);
    }

    private static void renderJob(App.Job job, TextView stage, ProgressBar bar, TextView logView,
                                  TextView primary, TextView hint, boolean[] submitting) {
        stage.setText(InstallPane.stageLabel(job.stage) + (job.running ? "…" : ""));
        int percent = job.percent();
        bar.setIndeterminate(percent < 0 && job.running);
        if (percent >= 0) {
            bar.setProgress(percent);
        }
        if (job.total > 0) {
            stage.setText(stage.getText() + "  " + percent + "%  "
                    + ContainerTools.humanSize(job.done) + " / " + ContainerTools.humanSize(job.total));
        }
        StringBuilder sb = new StringBuilder();
        int from = Math.max(0, job.logs.size() - 6);
        for (int i = from; i < job.logs.size(); i++) {
            sb.append(job.logs.get(i)).append('\n');
        }
        logView.setText(sb.toString());
        if (job.running) {
            submitting[0] = true;
            primary.setEnabled(false);
            primary.setAlpha(0.55f);
            primary.setText("安装中…");
        } else if (job.error != null && !job.error.isEmpty()) {
            submitting[0] = false;
            primary.setEnabled(true);
            primary.setAlpha(1f);
            hint.setText(job.error);
        }
    }

    private static void onFinished(final MainActivity host, final App app, final Sheet sheet,
                                   EditText nameInput, App.Job job) {
        host.toast("安装完成: " + job.name);
        final String name = job.name;
        app.loadContainers(new Runnable() {
            @Override
            public void run() {
                host.refreshDrive();
                host.showTab(MainActivity.TAB_CONTAINERS);
                new Thread(new Runnable() {
                    @Override
                    public void run() {
                        JSONObject container = app.findContainer(name);
                        if (container != null) {
                            String result = ContainerTools.fixExecPermissions(container);
                            ContainerTools.appendLog(host,
                                    "install permission fix: " + result.replace('\n', ' '));
                        }
                    }
                }, "clawroot-post-install").start();
            }
        });
        sheet.dismiss();
    }

    private static boolean validName(String name) {
        return name != null && !name.isEmpty() && name.length() <= 32
                && name.matches("[A-Za-z0-9._-]+");
    }

    private static void styleChip(TextView chip, boolean active) {
        Ui.setChipActive(chip, active);
    }
}
