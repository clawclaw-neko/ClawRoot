package io.clawroot.app.ui;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import io.clawroot.app.App;
import io.clawroot.app.MainActivity;

/** Discover workspace: search across the catalog and start installs. */
public final class InstallPane {

    private final MainActivity host;
    private final ScrollView root;
    private final LinearLayout grid;
    private final LinearLayout jobBox;
    private final EditText search;
    private String filter = "";

    public InstallPane(final MainActivity host) {
        this.host = host;
        final Context ctx = host;

        LinearLayout content = Ui.column(ctx);
        content.addView(Ui.text(ctx, "发行版", 22, Ui.INK, true));
        content.addView(Ui.spacer(ctx, 4));
        content.addView(Ui.text(ctx, "从国内或海外镜像站下载，解压到应用私有目录，由内置 proot 启动。",
                12, Ui.MUTED, false));
        content.addView(Ui.spacer(ctx, 14));

        jobBox = Ui.column(ctx);
        content.addView(jobBox);

        search = Ui.input(ctx, "搜索发行版 / 包管理器", "");
        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                filter = s.toString().trim().toLowerCase();
                render();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
        content.addView(search);
        content.addView(Ui.spacer(ctx, 14));

        grid = Ui.column(ctx);
        content.addView(grid);
        root = Ui.scroller(ctx, content);

        App.get().addDataListener(new App.DataListener() {
            @Override
            public void onData(String what) {
                if ("distros".equals(what)) {
                    render();
                }
            }
        });
        App.get().addJobListener(new App.JobListener() {
            @Override
            public void onJob(App.Job job) {
                renderJobs();
            }
        });
    }

    public View view() {
        return root;
    }

    public void refresh() {
        render();
        renderJobs();
    }

    private void render() {
        Context ctx = host;
        grid.removeAllViews();
        JSONArray distros = App.get().distros;
        JSONArray filtered = new JSONArray();
        for (int i = 0; i < distros.length(); i++) {
            JSONObject d = distros.optJSONObject(i);
            if (d == null) {
                continue;
            }
            String id = d.optString("id");
            String title = d.optString("title", id);
            if (filter.isEmpty() || id.contains(filter) || title.toLowerCase().contains(filter)
                    || d.optString("pkg").contains(filter)) {
                filtered.put(d);
            }
        }
        if (filtered.length() == 0) {
            grid.addView(Ui.text(ctx, "没有匹配的发行版", 13, Ui.MUTED, false));
            return;
        }
        LinearLayout row = null;
        for (int i = 0; i < filtered.length(); i++) {
            final JSONObject distro = filtered.optJSONObject(i);
            if (i % 2 == 0) {
                row = Ui.row(ctx);
                row.setGravity(Gravity.TOP);
                grid.addView(row, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            View card = distroCard(ctx, distro);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            params.rightMargin = i % 2 == 0 ? Ui.dp(ctx, 10) : 0;
            params.bottomMargin = Ui.dp(ctx, 10);
            row.addView(card, params);
        }
        if (row != null && row.getChildCount() == 1) {
            View filler = new View(ctx);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            row.addView(filler, params);
        }
    }

    private View distroCard(final Context ctx, final JSONObject distro) {
        LinearLayout card = Ui.column(ctx);
        GradientDrawable normal = Ui.rounded(ctx, Ui.CARD, Ui.LINE, 20);
        GradientDrawable pressed = Ui.rounded(ctx, Ui.CARD_HI, Ui.ACCENT, 20);
        card.setBackground(Ui.states(ctx, normal, pressed));
        card.setElevation(Ui.dp(ctx, 1.2f));
        card.setPadding(Ui.dp(ctx, 14), Ui.dp(ctx, 14), Ui.dp(ctx, 14), Ui.dp(ctx, 14));
        card.setClickable(true);
        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                InstallSheet.open(host, distro);
            }
        });

        int size = Ui.dp(ctx, 42);
        int drawable = ContainersPane.distroDrawable(distro.optString("id"));
        if (drawable != 0) {
            android.widget.ImageView icon = new android.widget.ImageView(ctx);
            icon.setImageResource(drawable);
            icon.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
            LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(size, size);
            iconParams.bottomMargin = Ui.dp(ctx, 4);
            card.addView(icon, iconParams);
        } else {
            TextView icon = Ui.text(ctx, distro.optString("icon", "?"), 16, 0xFFFFFFFF, true);
            icon.setGravity(Gravity.CENTER);
            icon.setBackground(Ui.rounded(ctx, distroColor(distro), 0, 12));
            LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(size, size);
            iconParams.bottomMargin = Ui.dp(ctx, 4);
            card.addView(icon, iconParams);
        }

        card.addView(Ui.spacer(ctx, 6));
        card.addView(Ui.text(ctx, distro.optString("title", distro.optString("id")), 14, Ui.INK, true));
        String note = distro.optString("note", distro.optString("pkg"));
        TextView noteView = Ui.text(ctx, note, 11, Ui.MUTED, false);
        noteView.setMaxLines(2);
        card.addView(noteView);
        TextView pkg = Ui.text(ctx, distro.optString("pkg", ""), 11, Ui.ACCENT2, false);
        card.addView(pkg);
        card.setMinimumHeight(Ui.dp(ctx, 128));
        return card;
    }

    private void renderJobs() {
        Context ctx = host;
        jobBox.removeAllViews();
        for (final App.Job job : App.get().jobs()) {
            if (!job.running) {
                continue;
            }
            LinearLayout card = Ui.card(ctx);
            LinearLayout top = Ui.row(ctx);
            top.addView(Ui.text(ctx, job.name, 15, Ui.INK, true), new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            top.addView(Ui.text(ctx, stageLabel(job.stage), 12, Ui.ACCENT2, true));
            card.addView(top);
            int percent = job.percent();
            String detail = percent >= 0 ? percent + "%" : "准备中";
            if (job.total > 0) {
                detail += "  " + io.clawroot.app.ContainerTools.humanSize(job.done) + " / "
                        + io.clawroot.app.ContainerTools.humanSize(job.total);
            }
            card.addView(Ui.spacer(ctx, 4));
            card.addView(Ui.text(ctx, detail, 12, Ui.MUTED, false));
            android.widget.ProgressBar bar = new android.widget.ProgressBar(ctx, null,
                    android.R.attr.progressBarStyleHorizontal);
            bar.setMax(100);
            bar.setProgress(Math.max(0, percent));
            bar.setIndeterminate(percent < 0);
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(ctx, 7));
            bp.topMargin = Ui.dp(ctx, 8);
            card.addView(bar, bp);
            TextView action = Ui.button(ctx, "查看进度", false);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.topMargin = Ui.dp(ctx, 10);
            card.addView(action, params);
            action.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    JSONObject distro = findDistro(job.distro);
                    if (distro == null) {
                        distro = new JSONObject();
                        try {
                            distro.put("id", job.distro);
                            distro.put("title", job.distro);
                        } catch (Exception ignored) {
                        }
                    }
                    InstallSheet.open(host, distro, job.name);
                }
            });
            jobBox.addView(card);
            jobBox.addView(Ui.spacer(ctx, 10));
        }
        if (jobBox.getChildCount() > 0) {
            jobBox.addView(Ui.spacer(ctx, 4));
        }
    }

    private JSONObject findDistro(String id) {
        JSONArray distros = App.get().distros;
        for (int i = 0; i < distros.length(); i++) {
            JSONObject d = distros.optJSONObject(i);
            if (d != null && id.equals(d.optString("id"))) {
                return d;
            }
        }
        return null;
    }

    static String stageLabel(String stage) {
        if ("queued".equals(stage)) {
            return "排队中";
        } else if ("resolve".equals(stage)) {
            return "解析镜像";
        } else if ("download".equals(stage)) {
            return "下载镜像";
        } else if ("extract".equals(stage)) {
            return "解压容器";
        } else if ("finalize".equals(stage)) {
            return "配置容器";
        } else if ("done".equals(stage)) {
            return "完成";
        } else if ("failed".equals(stage)) {
            return "失败";
        }
        return stage;
    }

    private int distroColor(JSONObject distro) {
        try {
            return 0xFF000000 | Integer.parseInt(distro.optString("color", "#FF8A3D")
                    .replace("#", ""), 16);
        } catch (Exception e) {
            return Ui.ACCENT;
        }
    }
}
