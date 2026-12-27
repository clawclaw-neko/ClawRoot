package io.clawroot.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;

/**
 * Hand-drawn page atmosphere. Two soft light pools, a vertical ink gradient and
 * a few engraved hairline arcs give every screen depth without any blur or
 * backdrop filter (nothing here touches RenderEffect, blur or frosted glass).
 */
public final class Backdrop extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public Backdrop(Context ctx) {
        super(ctx);
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        // base vertical wash
        paint.setShader(new LinearGradient(0, 0, w * 0.3f, h,
                new int[]{Ui.DARK ? 0xFF101621 : 0xFFFBF8F2,
                        Ui.DARK ? 0xFF0A0D14 : 0xFFF4F1EA,
                        Ui.DARK ? 0xFF0C131D : 0xFFF7F3EC},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);

        // ember glow, top-right
        paint.setShader(new RadialGradient(w * 0.92f, h * 0.06f, Math.max(w, h) * 0.72f,
                new int[]{withAlpha(Ui.ACCENT, Ui.DARK ? 74 : 46), withAlpha(Ui.ACCENT, 0)},
                new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);

        // teal glow, bottom-left
        paint.setShader(new RadialGradient(w * 0.05f, h * 0.86f, Math.max(w, h) * 0.66f,
                new int[]{withAlpha(Ui.ACCENT2, Ui.DARK ? 56 : 36), withAlpha(Ui.ACCENT2, 0)},
                new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);

        // engraved arcs: claw-like sweeping hairline
        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Ui.dp(getContext(), 1f));
        paint.setColor(withAlpha(Ui.INK, Ui.DARK ? 14 : 18));
        float cx = w * 1.06f;
        float cy = h * 0.18f;
        for (int i = 0; i < 5; i++) {
            float r = w * (0.28f + i * 0.16f);
            canvas.drawCircle(cx, cy, r, paint);
        }
        paint.setStyle(Paint.Style.FILL);
    }

    private static int withAlpha(int color, int alpha) {
        return (Math.max(0, Math.min(255, alpha)) << 24) | (color & 0xFFFFFF);
    }
}
