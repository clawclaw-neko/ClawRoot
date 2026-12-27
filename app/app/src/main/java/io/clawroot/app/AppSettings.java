package io.clawroot.app;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Local UI preferences. The theme is a local setting because it must be known
 * before the engine answers; the engine mirrors it in config.json for clients.
 */
public final class AppSettings {

    private static final String PREFS = "clawroot-ui";
    private static final String KEY_THEME = "theme";

    private AppSettings() {
    }

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** "system", "dark" or "light". */
    public static String themeMode() {
        App app = App.getOrNull();
        if (app == null) {
            return "system";
        }
        String value = prefs(app).getString(KEY_THEME, "system");
        if (!"dark".equals(value) && !"light".equals(value) && !"system".equals(value)) {
            value = "system";
        }
        return value;
    }

    public static void setThemeMode(Context ctx, String mode) {
        if (!"dark".equals(mode) && !"light".equals(mode) && !"system".equals(mode)) {
            mode = "system";
        }
        prefs(ctx).edit().putString(KEY_THEME, mode).apply();
    }

    /** Whether the UI currently renders its dark palette. */
    public static boolean isDark(Context ctx) {
        String mode = themeMode();
        if ("dark".equals(mode)) {
            return true;
        }
        if ("light".equals(mode)) {
            return false;
        }
        int night = ctx.getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK;
        return night == android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }
}
