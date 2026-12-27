package io.clawroot.app;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;

/** Battery-optimisation helpers for keeping the container engine alive. */
public final class Battery {

    private Battery() {
    }

    public static boolean isIgnoring(Context ctx) {
        PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
        return pm != null && pm.isIgnoringBatteryOptimizations(ctx.getPackageName());
    }

    /**
     * Opens the system dialog that requests the ignore-battery-optimisation
     * permission. Falls back to the app's battery settings page when a vendor
     * ROM does not expose the direct request action.
     */
    public static void requestIgnore(Activity activity) {
        if (isIgnoring(activity)) {
            UiToast.show(activity, "ClawRoot 已经不受电池优化限制");
            return;
        }
        try {
            Intent intent = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
            intent.setData(Uri.parse("package:" + activity.getPackageName()));
            activity.startActivity(intent);
        } catch (Exception e) {
            try {
                activity.startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
            } catch (Exception ignored) {
                UiToast.show(activity, "无法打开电池优化设置");
            }
        }
    }

    /** Opens the generic battery optimisation list (useful when the dialog is unavailable). */
    public static void openBatterySettings(Activity activity) {
        try {
            activity.startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
        } catch (Exception e) {
            try {
                activity.startActivity(new Intent(Settings.ACTION_SETTINGS));
            } catch (Exception ignored) {
            }
        }
    }

    public static String statusLabel(Context ctx) {
        if (Build.VERSION.SDK_INT < 23) {
            return "系统版本无需此设置";
        }
        return isIgnoring(ctx) ? "已允许后台运行" : "仍受电池优化限制";
    }
}
