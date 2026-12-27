package io.clawroot.app.ui;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** A bottom sheet built from the ClawRoot design system. */
public final class Sheet {

    public final Dialog dialog;
    public final LinearLayout content;
    private final LinearLayout root;

    private Sheet(Dialog dialog, LinearLayout root, LinearLayout content) {
        this.dialog = dialog;
        this.root = root;
        this.content = content;
    }

    public static Sheet create(Context ctx, String title) {
        Dialog dialog = new Dialog(ctx);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = Ui.column(ctx);
        root.setBackground(Ui.rounded(ctx, Ui.CARD, Ui.LINE, 26));

        int padH = Ui.dp(ctx, 18);
        LinearLayout head = Ui.row(ctx);
        head.setPadding(padH, Ui.dp(ctx, 14), padH, Ui.dp(ctx, 10));
        // ember drag handle
        View handle = new View(ctx);
        handle.setBackground(Ui.rounded(ctx, Ui.LINE, 0, 3));
        LinearLayout.LayoutParams handleParams = new LinearLayout.LayoutParams(Ui.dp(ctx, 40), Ui.dp(ctx, 4));
        handleParams.bottomMargin = Ui.dp(ctx, 12);
        LinearLayout headWrap = Ui.column(ctx);
        headWrap.setGravity(Gravity.CENTER_HORIZONTAL);
        headWrap.setPadding(0, Ui.dp(ctx, 10), 0, 0);
        headWrap.addView(handle, handleParams);
        root.addView(headWrap);

        LinearLayout titleRow = Ui.row(ctx);
        titleRow.setPadding(padH, 0, padH, Ui.dp(ctx, 10));
        TextView titleView = Ui.text(ctx, title, 17, Ui.INK, true);
        titleRow.addView(titleView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView close = Ui.icon(ctx, "✕", Ui.MUTED);
        close.setPadding(Ui.dp(ctx, 8), 0, 0, 0);
        titleRow.addView(close);
        root.addView(titleRow);

        ScrollView scroll = new ScrollView(ctx);
        scroll.setFillViewport(true);
        LinearLayout content = Ui.column(ctx);
        content.setPadding(padH, 0, padH, Ui.dp(ctx, 24));
        scroll.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        dialog.setContentView(root);

        close.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });

        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setGravity(Gravity.BOTTOM);
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            WindowManager.LayoutParams params = window.getAttributes();
            params.dimAmount = 0.66f;
            window.setAttributes(params);
        }
        return new Sheet(dialog, root, content);
    }

    public void show() {
        dialog.show();
        root.setTranslationY(Ui.dp(dialog.getContext(), 56));
        root.setAlpha(0.2f);
        root.animate().translationY(0f).alpha(1f).setDuration(240)
                .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
        Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.WRAP_CONTENT);
            window.setGravity(Gravity.BOTTOM);
        }
    }

    public void dismiss() {
        dialog.dismiss();
    }
}
