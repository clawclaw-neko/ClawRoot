package io.clawroot.app.ui;

import android.view.View;
import android.view.animation.DecelerateInterpolator;

/** Small shared animation helpers: press feedback, entry transitions and staggered lists. */
public final class Anim {

    private Anim() {
    }

    /** Scale-down press feedback for tappable views. */
    public static void press(View view, final Runnable action) {
        view.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                animatePress(v, action);
            }
        });
    }

    public static void animatePress(final View v, final Runnable action) {
        v.setScaleX(1f);
        v.setScaleY(1f);
        v.animate().scaleX(0.94f).scaleY(0.94f).setDuration(70).withEndAction(new Runnable() {
            @Override
            public void run() {
                v.animate().scaleX(1f).scaleY(1f).setDuration(130).withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        if (action != null) {
                            action.run();
                        }
                    }
                }).start();
            }
        }).start();
    }

    /** Fade and slide a view up into place. */
    public static void enter(View view, long delayMs) {
        view.setAlpha(0f);
        view.setTranslationY(Ui.dp(view.getContext(), 14));
        view.animate().alpha(1f).translationY(0f)
                .setStartDelay(delayMs)
                .setDuration(260)
                .setInterpolator(new DecelerateInterpolator())
                .start();
    }

    /** Stagger the direct children of a container. */
    public static void staggered(android.view.ViewGroup group) {
        for (int i = 0; i < group.getChildCount(); i++) {
            enter(group.getChildAt(i), Math.min(i, 8) * 40L);
        }
    }

    /** Cross-fade between two views. */
    public static void swap(final View from, final View to) {
        if (to.getVisibility() != View.VISIBLE) {
            to.setAlpha(0f);
            to.setVisibility(View.VISIBLE);
            to.animate().alpha(1f).setDuration(180).start();
        }
        if (from != null && from != to && from.getVisibility() == View.VISIBLE) {
            from.animate().alpha(0f).setDuration(140).withEndAction(new Runnable() {
                @Override
                public void run() {
                    from.setVisibility(View.GONE);
                    from.setAlpha(1f);
                }
            }).start();
        }
    }

    /** Vertical stagger used by lists and settings sections. */
    public static void staggerUp(android.view.ViewGroup group) {
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            child.setAlpha(0f);
            child.setTranslationY(Ui.dp(group.getContext(), 18));
            child.animate().alpha(1f).translationY(0f)
                    .setStartDelay(Math.min(i, 10) * 45L)
                    .setDuration(280)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
        }
    }

    /** Subtle bounce for status text. */
    public static void pulse(View view) {
        view.animate().scaleX(1.12f).scaleY(1.12f).setDuration(110).withEndAction(new Runnable() {
            @Override
            public void run() {
                view.animate().scaleX(1f).scaleY(1f).setDuration(160).start();
            }
        }).start();
    }
}
