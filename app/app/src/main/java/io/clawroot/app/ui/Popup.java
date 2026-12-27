package io.clawroot.app.ui;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/**
 * Hand-drawn replacement for android.app.AlertDialog: confirm, message, list,
 * single-line prompt and a small modal progress indicator. Everything is built
 * from the app's own views so the look matches the rest of ClawRoot.
 */
public final class Popup {

    private Popup() {
    }

    private static final class Panel {
        android.app.Dialog dialog;
        LinearLayout body;
        Activity activity;
    }

    private static Panel panel(Activity activity, String title) {
        Panel p = new Panel();
        p.activity = activity;
        android.app.Dialog dialog = new android.app.Dialog(activity, android.R.style.Theme_Translucent_NoTitleBar);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCanceledOnTouchOutside(true);

        FrameLayout overlay = new FrameLayout(activity);
        overlay.setBackgroundColor(Ui.DARK ? 0xB005080F : 0x99000000);
        overlay.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });

        LinearLayout card = Ui.column(activity);
        card.setBackground(Ui.rounded(activity, Ui.CARD, Ui.LINE, 24));
        card.setElevation(Ui.dp(activity, 6));
        int pad = Ui.dp(activity, 18);
        card.setPadding(pad, pad, pad, pad);
        card.setClickable(true);

        if (title != null) {
            TextView t = Ui.text(activity, title, 16, Ui.INK, true);
            card.addView(t);
            card.addView(Ui.spacer(activity, 8));
        }
        p.body = card;

        FrameLayout.LayoutParams cardParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardParams.gravity = Gravity.CENTER;
        cardParams.leftMargin = Ui.dp(activity, 28);
        cardParams.rightMargin = Ui.dp(activity, 28);
        overlay.addView(card, cardParams);

        dialog.setContentView(overlay);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT);
            window.setDimAmount(0f);
        }
        p.dialog = dialog;
        return p;
    }

    private static void reveal(Panel p) {
        View card = p.body;
        card.setScaleX(0.9f);
        card.setScaleY(0.9f);
        card.setAlpha(0f);
        card.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(180)
                .setInterpolator(new android.view.animation.OvershootInterpolator(0.9f)).start();
        p.dialog.show();
    }

    private static View button(Activity activity, String label, boolean primary, final Runnable onClick) {
        TextView view = Ui.button(activity, label, primary);
        view.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Anim.animatePress(v, onClick);
            }
        });
        return view;
    }

    private static LinearLayout actions(Activity activity, View... buttons) {
        LinearLayout row = Ui.row(activity);
        row.setPadding(0, Ui.dp(activity, 16), 0, 0);
        for (int i = 0; i < buttons.length; i++) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) {
                p.leftMargin = Ui.dp(activity, 8);
            }
            row.addView(buttons[i], p);
        }
        return row;
    }

    /** Yes/No confirmation. */
    public static void confirm(Activity activity, String title, String message, final Runnable onYes) {
        final Panel p = panel(activity, title);
        if (message != null && !message.isEmpty()) {
            p.body.addView(Ui.text(activity, message, 13, Ui.MUTED, false));
        }
        p.body.addView(actions(activity,
                button(activity, "取消", false, new Runnable() {
                    @Override
                    public void run() {
                        p.dialog.dismiss();
                    }
                }),
                button(activity, "确定", true, new Runnable() {
                    @Override
                    public void run() {
                        p.dialog.dismiss();
                        if (onYes != null) {
                            onYes.run();
                        }
                    }
                })));
        reveal(p);
    }

    /** Single message with an OK button. */
    public static void alert(Activity activity, String title, String message) {
        final Panel p = panel(activity, title);
        if (message != null && !message.isEmpty()) {
            p.body.addView(Ui.text(activity, message, 13, Ui.MUTED, false));
        }
        p.body.addView(actions(activity, button(activity, "好", true, new Runnable() {
            @Override
            public void run() {
                p.dialog.dismiss();
            }
        })));
        reveal(p);
    }

    /** List of choices; the tapped row is reported through the listener. */
    public static void list(Activity activity, String title, String[] items, final IndexListener listener) {
        final Panel p = panel(activity, title);
        android.widget.ScrollView scroll = new android.widget.ScrollView(activity);
        LinearLayout column = Ui.column(activity);
        scroll.addView(column, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        android.widget.FrameLayout.LayoutParams sp = new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(activity, 320));
        p.body.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(activity, Math.min(320, 56 * items.length + 8))));
        for (int i = 0; i < items.length; i++) {
            final int index = i;
            TextView chip = Ui.chip(activity, items[i], false);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.bottomMargin = Ui.dp(activity, 6);
            column.addView(chip, params);
            Anim.press(chip, new Runnable() {
                @Override
                public void run() {
                    p.dialog.dismiss();
                    if (listener != null) {
                        listener.onIndex(index);
                    }
                }
            });
        }
        p.body.addView(actions(activity, button(activity, "取消", false, new Runnable() {
            @Override
            public void run() {
                p.dialog.dismiss();
            }
        })));
        reveal(p);
    }

    /** Text prompt callback. */
    public interface TextListener {
        void onText(String value);
    }

    /** Text prompt; the value is delivered on OK through the listener. */
    public static void prompt(Activity activity, String title, String hint, boolean secret,
                              final TextListener listener) {
        final Panel p = panel(activity, title);
        final EditText input = Ui.input(activity, hint, "");
        if (secret) {
            input.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                    | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        }
        p.body.addView(input);
        p.body.addView(actions(activity,
                button(activity, "取消", false, new Runnable() {
                    @Override
                    public void run() {
                        p.dialog.dismiss();
                    }
                }),
                button(activity, "确定", true, new Runnable() {
                    @Override
                    public void run() {
                        String value = input.getText().toString().trim();
                        if (value.isEmpty()) {
                            Anim.pulse(input);
                            return;
                        }
                        p.dialog.dismiss();
                        if (listener != null) {
                            listener.onText(value);
                        }
                    }
                })));
        reveal(p);
        input.requestFocus();
        input.postDelayed(new Runnable() {
            @Override
            public void run() {
                android.view.inputmethod.InputMethodManager imm =
                        (android.view.inputmethod.InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE);
                if (imm != null) {
                    imm.showSoftInput(input, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
                }
            }
        }, 220);
    }

    /** Non-cancellable progress with an optional message; call dismiss() to close. */
    public static android.app.Dialog progress(Activity activity, String message) {
        final android.app.Dialog dialog = new android.app.Dialog(activity, android.R.style.Theme_Translucent_NoTitleBar);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCancelable(false);
        FrameLayout overlay = new FrameLayout(activity);
        overlay.setBackgroundColor(Ui.DARK ? 0xB005080F : 0x99000000);
        LinearLayout card = Ui.card(activity);
        LinearLayout row = Ui.row(activity);
        android.widget.ProgressBar bar = new android.widget.ProgressBar(activity);
        bar.setIndeterminate(true);
        row.addView(bar, new LinearLayout.LayoutParams(Ui.dp(activity, 28), Ui.dp(activity, 28)));
        TextView text = Ui.text(activity, message, 13, Ui.INK, false);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tp.leftMargin = Ui.dp(activity, 12);
        row.addView(text, tp);
        card.addView(row);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.CENTER;
        lp.leftMargin = Ui.dp(activity, 40);
        lp.rightMargin = Ui.dp(activity, 40);
        overlay.addView(card, lp);
        dialog.setContentView(overlay);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT);
        }
        card.setScaleX(0.92f);
        card.setScaleY(0.92f);
        card.setAlpha(0f);
        card.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(160).start();
        dialog.show();
        return dialog;
    }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    static void post(Runnable r) {
        MAIN.post(r);
    }

    /** Convenience for list helpers that need the selected index. */
    public interface IndexListener {
        void onIndex(int index);
    }

    public static void choose(Activity activity, String title, List<String> items, final IndexListener listener) {
        list(activity, title, items.toArray(new String[0]), listener);
    }
}
