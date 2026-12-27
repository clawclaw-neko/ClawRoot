package io.clawroot.app.ui;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import io.clawroot.app.AppSettings;

/**
 * The ClawRoot design system.
 *
 * <p>Every screen is assembled programmatically from these builders so the app
 * stays free of XML layouts and platform-dialog chrome. The visual language is
 * deliberately solid and layered: ink surfaces, warm ember accents, hairline
 * details, rounded corners and subtle elevation. There is no blur, no
 * backdrop filter and no glass material anywhere.</p>
 *
 * <p>Palette fields are mutable so a light/dark switch can be applied at
 * runtime; call {@link #applyTheme(Context)} before building a screen.</p>
 */
public final class Ui {

    public static int BG = 0xFF0A0D14;
    public static int BG_SOFT = 0xFF0F141E;
    public static int CARD = 0xFF141B27;
    public static int CARD_HI = 0xFF1B2433;
    public static int LINE = 0xFF263246;
    public static int INK = 0xFFF2F6FF;
    public static int MUTED = 0xFF96A3BA;
    public static int ACCENT = 0xFFFF8A3D;
    public static int ACCENT2 = 0xFF35D0BA;
    public static int ON_ACCENT = 0xFF1A1208;
    public static int GOOD = 0xFF4ADE80;
    public static int WARN = 0xFFFBBF24;
    public static int BAD = 0xFFFB7185;

    public static boolean DARK = true;

    private Ui() {
    }

    /** Recomputes the palette from the theme preference. */
    public static void applyTheme(Context ctx) {
        boolean dark = AppSettings.isDark(ctx);
        DARK = dark;
        if (dark) {
            BG = 0xFF0A0D14;
            BG_SOFT = 0xFF0F141E;
            CARD = 0xFF141B27;
            CARD_HI = 0xFF1B2433;
            LINE = 0xFF263246;
            INK = 0xFFF2F6FF;
            MUTED = 0xFF96A3BA;
            ACCENT = 0xFFFF8A3D;
            ACCENT2 = 0xFF35D0BA;
            ON_ACCENT = 0xFF1A1208;
            GOOD = 0xFF4ADE80;
            WARN = 0xFFFBBF24;
            BAD = 0xFFFB7185;
        } else {
            BG = 0xFFF4F1EA;
            BG_SOFT = 0xFFFFFFFF;
            CARD = 0xFFFFFFFF;
            CARD_HI = 0xFFEDE9DF;
            LINE = 0xFFDDD6C8;
            INK = 0xFF17202E;
            MUTED = 0xFF687387;
            ACCENT = 0xFFD9631A;
            ACCENT2 = 0xFF0C9488;
            ON_ACCENT = 0xFFFFFFFF;
            GOOD = 0xFF12835A;
            WARN = 0xFFA86408;
            BAD = 0xFFC23348;
        }
    }

    public static void applyStatusBar(Activity activity) {
        Window window = activity.getWindow();
        window.setStatusBarColor(BG);
        window.setNavigationBarColor(BG);
        int flags = DARK ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        if (!DARK && android.os.Build.VERSION.SDK_INT >= 26) {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        window.getDecorView().setSystemUiVisibility(flags);
    }

    /** Status bar over the hero backdrop, still fully opaque in both themes. */
    public static void applyTransparentStatusBar(Activity activity) {
        Window window = activity.getWindow();
        window.setStatusBarColor(BG);
        window.setNavigationBarColor(BG);
        int flags = DARK ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        if (!DARK && android.os.Build.VERSION.SDK_INT >= 26) {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        window.getDecorView().setSystemUiVisibility(flags);
    }

    public static int dp(Context ctx, float value) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                ctx.getResources().getDisplayMetrics()));
    }

    public static int sp(Context ctx, float value) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, value,
                ctx.getResources().getDisplayMetrics()));
    }

    public static GradientDrawable rounded(Context ctx, int fill, int stroke, float radiusDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fill);
        drawable.setCornerRadius(dp(ctx, radiusDp));
        if (stroke != 0) {
            drawable.setStroke(dp(ctx, 1), stroke);
        }
        return drawable;
    }

    public static GradientDrawable gradient(Context ctx, int start, int end, float radiusDp) {
        GradientDrawable drawable = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR, new int[]{start, end});
        drawable.setCornerRadius(dp(ctx, radiusDp));
        return drawable;
    }

    public static GradientDrawable accent(Context ctx, float radiusDp) {
        return gradient(ctx, ACCENT, ACCENT2, radiusDp);
    }

    public static StateListDrawable states(Context ctx, GradientDrawable normal, GradientDrawable pressed) {
        StateListDrawable drawable = new StateListDrawable();
        drawable.addState(new int[]{android.R.attr.state_pressed}, pressed);
        drawable.addState(new int[]{android.R.attr.state_focused}, pressed);
        drawable.addState(new int[]{}, normal);
        return drawable;
    }

    public static LinearLayout column(Context ctx) {
        LinearLayout layout = new LinearLayout(ctx);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    public static LinearLayout row(Context ctx) {
        LinearLayout layout = new LinearLayout(ctx);
        layout.setOrientation(LinearLayout.HORIZONTAL);
        layout.setGravity(Gravity.CENTER_VERTICAL);
        return layout;
    }

    /** Layered solid card: opaque surface, hairline border and a gentle shadow. */
    public static LinearLayout card(Context ctx) {
        LinearLayout layout = column(ctx);
        layout.setBackground(rounded(ctx, CARD, LINE, 22));
        layout.setElevation(dp(ctx, 1.5f));
        int pad = dp(ctx, 16);
        layout.setPadding(pad, pad, pad, pad);
        return layout;
    }

    /** Card with an ember-to-teal hairline on the left; used for container rows. */
    public static LinearLayout accentCard(Context ctx) {
        LinearLayout layout = column(ctx);
        layout.setBackground(rounded(ctx, CARD, LINE, 22));
        layout.setElevation(dp(ctx, 1.5f));
        int pad = dp(ctx, 16);
        layout.setPadding(pad, pad, pad, pad);
        return layout;
    }

    public static TextView text(Context ctx, CharSequence value, float sizeSp, int color, boolean bold) {
        TextView view = new TextView(ctx);
        view.setText(value);
        view.setTextSize(sizeSp);
        view.setTextColor(color);
        view.setLineSpacing(dp(ctx, 2), 1f);
        if (bold) {
            view.setTypeface(view.getTypeface(), android.graphics.Typeface.BOLD);
        }
        return view;
    }

    public static TextView mono(Context ctx, CharSequence value, float sizeSp, int color) {
        TextView view = text(ctx, value, sizeSp, color, false);
        view.setTypeface(android.graphics.Typeface.MONOSPACE);
        view.setLineSpacing(dp(ctx, 1), 1f);
        return view;
    }

    public static TextView icon(Context ctx, String glyph, int color) {
        TextView view = text(ctx, glyph, 18, color, true);
        view.setGravity(Gravity.CENTER);
        return view;
    }

    /** Small uppercase section label. */
    public static TextView label(Context ctx, String value) {
        TextView view = text(ctx, value.toUpperCase(), 11, MUTED, true);
        view.setLetterSpacing(0.12f);
        return view;
    }

    public static TextView button(Context ctx, CharSequence label, boolean primary) {
        TextView view = text(ctx, label, 14, primary ? ON_ACCENT : INK, true);
        view.setGravity(Gravity.CENTER);
        view.setClickable(true);
        view.setFocusable(true);
        view.setIncludeFontPadding(false);
        int padH = dp(ctx, 16);
        int padV = dp(ctx, 11);
        view.setPadding(padH, padV, padH, padV);
        if (primary) {
            view.setBackground(states(ctx, accent(ctx, 14),
                    rounded(ctx, ACCENT, 0, 14)));
        } else {
            view.setBackground(states(ctx, rounded(ctx, CARD_HI, LINE, 14),
                    rounded(ctx, LINE, LINE, 14)));
        }
        return view;
    }

    public static void setChipActive(TextView chip, boolean active) {
        Context ctx = chip.getContext();
        chip.setTextColor(active ? ON_ACCENT : MUTED);
        chip.setTypeface(chip.getTypeface(), active ? android.graphics.Typeface.BOLD
                : android.graphics.Typeface.NORMAL);
        chip.setBackground(active
                ? states(ctx, accent(ctx, 20), rounded(ctx, ACCENT, 0, 20))
                : states(ctx, rounded(ctx, CARD_HI, LINE, 20), rounded(ctx, LINE, LINE, 20)));
    }

    public static TextView chip(Context ctx, CharSequence label, boolean active) {
        TextView view = text(ctx, label, 13, active ? ON_ACCENT : MUTED, active);
        int padH = dp(ctx, 13);
        view.setMinHeight(dp(ctx, 38));
        view.setGravity(Gravity.CENTER);
        view.setIncludeFontPadding(false);
        view.setPadding(padH, dp(ctx, 6), padH, dp(ctx, 6));
        view.setClickable(true);
        view.setFocusable(true);
        view.setBackground(active
                ? states(ctx, accent(ctx, 20), rounded(ctx, ACCENT, 0, 20))
                : states(ctx, rounded(ctx, CARD_HI, LINE, 20), rounded(ctx, LINE, LINE, 20)));
        return view;
    }

    public static EditText input(Context ctx, String hint, String value) {
        final EditText edit = new EditText(ctx);
        edit.setHint(hint);
        edit.setText(value == null ? "" : value);
        edit.setTextSize(14);
        edit.setTextColor(INK);
        edit.setHintTextColor(MUTED);
        edit.setBackground(fieldBackground(ctx, false));
        int pad = dp(ctx, 14);
        edit.setPadding(pad, dp(ctx, 11), pad, dp(ctx, 11));
        edit.setSingleLine(true);
        edit.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        edit.setCursorVisible(true);
        edit.setIncludeFontPadding(false);
        edit.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                edit.setBackground(fieldBackground(ctx, hasFocus));
            }
        });
        return edit;
    }

    /** Field surface: solid inset fill, hairline border, accent ring on focus. */
    public static android.graphics.drawable.Drawable fieldBackground(Context ctx, boolean focused) {
        GradientDrawable fill = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{focused ? CARD_HI : BG_SOFT, focused ? CARD_HI : BG_SOFT});
        fill.setCornerRadius(dp(ctx, 14));
        fill.setStroke(dp(ctx, focused ? 1.4f : 1f), focused ? ACCENT : LINE);
        return fill;
    }

    public static LinearLayout field(Context ctx, String label, View input) {
        LinearLayout layout = column(ctx);
        TextView caption = text(ctx, label, 12, MUTED, false);
        layout.addView(caption);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(ctx, 6);
        layout.addView(input, params);
        return layout;
    }

    public static View divider(Context ctx) {
        View view = new View(ctx);
        view.setBackgroundColor(LINE);
        view.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                Math.max(1, dp(ctx, 0.7f))));
        return view;
    }

    public static View spacer(Context ctx, int heightDp) {
        View view = new View(ctx);
        view.setLayoutParams(new LinearLayout.LayoutParams(1, dp(ctx, heightDp)));
        return view;
    }

    public static ScrollView scroller(Context ctx, View content) {
        ScrollView scroll = new ScrollView(ctx);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        int pad = dp(ctx, 18);
        scroll.setPadding(pad, dp(ctx, 12), pad, dp(ctx, 104));
        scroll.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return scroll;
    }

    /** App-styled toast pill with fade + slide, anchored above the navigation bar. */
    public static void toast(final Context ctx, String message) {
        if (ctx == null || TextUtils.isEmpty(message)) {
            return;
        }
        if (!(ctx instanceof Activity)) {
            Toast.makeText(ctx, message, Toast.LENGTH_SHORT).show();
            return;
        }
        final Activity activity = (Activity) ctx;
        final android.widget.PopupWindow popup = new android.widget.PopupWindow(activity);
        TextView pill = text(ctx, message, 13, INK, false);
        pill.setPadding(dp(ctx, 16), dp(ctx, 11), dp(ctx, 16), dp(ctx, 11));
        pill.setBackground(rounded(ctx, CARD, LINE, 18));
        pill.setElevation(dp(ctx, 4));
        pill.setAlpha(0f);
        popup.setContentView(pill);
        popup.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
        popup.setOutsideTouchable(true);
        popup.setFocusable(false);
        popup.setAnimationStyle(0);
        try {
            popup.showAtLocation(activity.getWindow().getDecorView(),
                    Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL, 0, dp(ctx, 96));
        } catch (Throwable t) {
            return;
        }
        pill.animate().alpha(1f).translationY(-dp(ctx, 10)).setDuration(180).start();
        pill.postDelayed(new Runnable() {
            @Override
            public void run() {
                pill.animate().alpha(0f).translationY(-dp(ctx, 24)).setDuration(220)
                        .withEndAction(new Runnable() {
                            @Override
                            public void run() {
                                popup.dismiss();
                            }
                        }).start();
            }
        }, 1800);
    }

    public static android.app.Dialog progressDialog(Context ctx, String message) {
        if (ctx instanceof Activity) {
            return Popup.progress((Activity) ctx, message);
        }
        android.app.Dialog dialog = new android.app.Dialog(ctx);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        dialog.setContentView(card(ctx));
        dialog.setCancelable(false);
        dialog.show();
        return dialog;
    }

    public static void confirm(Context ctx, String title, String message, final Runnable onYes) {
        if (ctx instanceof Activity) {
            Popup.confirm((Activity) ctx, title, message, onYes);
        }
    }

    public static void alert(Context ctx, String title, String message) {
        if (ctx instanceof Activity) {
            Popup.alert((Activity) ctx, title, message == null ? "" : message);
        }
    }

    public static ImageView image(Context ctx, int drawable) {
        ImageView view = new ImageView(ctx);
        view.setImageResource(drawable);
        return view;
    }

    public static TextView badge(Context ctx, String label, int color) {
        TextView view = text(ctx, label, 11, color, true);
        view.setPadding(dp(ctx, 8), dp(ctx, 3), dp(ctx, 8), dp(ctx, 3));
        view.setBackground(rounded(ctx, 0x22000000 | (color & 0x00FFFFFF), 0, 20));
        return view;
    }
}
