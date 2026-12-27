package io.clawroot.app;

import android.app.Activity;

import io.clawroot.app.ui.Ui;

/** Small indirection so helpers don't need to import the whole UI package. */
public final class UiToast {
    private UiToast() {
    }

    public static void show(Activity activity, String message) {
        Ui.toast(activity, message);
    }
}
