package org.telegram.ui.Components;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.LinearGradient;
import android.graphics.Shader;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.View;

import org.telegram.ui.ActionBar.Theme;

/** Shared, theme-aware VibeGram liquid-wave background. No bitmap or network access. */
public final class VibeGramWaves extends ColorDrawable {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final Rect visible = new Rect();
    private View target;
    private final PowerManager power;
    private boolean dark;

    public VibeGramWaves(View target) {
        super(Theme.isCurrentThemeDark() ? 0xFF080A0D : 0xFFF1F4F8);
        this.target = target;
        dark = Theme.isCurrentThemeDark();
        power = (PowerManager) target.getContext().getSystemService(Context.POWER_SERVICE);
    }

    public void setAnimationView(View target) {
        if (target != null) this.target = target;
    }

    public static void install(View target) {
        if (target != null && org.telegram.messenger.UserConfig.getInstance(org.telegram.messenger.UserConfig.selectedAccount).isClientActivated()
                && !(target.getBackground() instanceof VibeGramWaves)) {
            target.setBackground(new VibeGramWaves(target));
        }
    }

    @Override public void draw(Canvas canvas) {
        Rect b = getBounds();
        int save = canvas.save();
        canvas.translate(b.left, b.top);
        drawSurface(canvas, b.width(), b.height(), getAlpha() / 255f);
        canvas.restoreToCount(save);
    }

    public void drawSurface(Canvas canvas, int width, int height, float alpha) {
        if (width <= 0 || height <= 0 || alpha <= 0f) return;
        final boolean animate = target.isAttachedToWindow() && target.isShown()
                && target.getWindowVisibility() == View.VISIBLE && target.hasWindowFocus()
                && target.getGlobalVisibleRect(visible)
                && (power == null || !power.isPowerSaveMode())
                && !org.telegram.messenger.VibeGramAdvanced.enabled("static_waves");
        final boolean nowDark = Theme.isCurrentThemeDark();
        if (nowDark != dark) {
            dark = nowDark;
            int opacity = getAlpha();
            super.setColor(dark ? 0xFF080A0D : 0xFFF1F4F8);
            setAlpha(opacity);
        }
        final float phase = animate ? (SystemClock.uptimeMillis() % 16000L) / 16000f * 6.2831855f : 0f;
        final int save = alpha < 1f
                ? canvas.saveLayerAlpha(0, 0, width, height, Math.round(255f * alpha))
                : canvas.save();
        canvas.clipRect(0, 0, width, height);
        color(dark ? 0xFF080A0D : 0xFFF1F4F8, 1f);
        canvas.drawRect(0, 0, width, height, paint);
        if (dark) {
            wave(canvas, width, height, .28f, .15f, phase, 0xFF242D37, .82f);
            wave(canvas, width, height, .58f, .13f, phase + 1.8f, 0xFF313B46, .74f);
            wave(canvas, width, height, .85f, .10f, phase + 3.2f, 0xFF242B33, .85f);
        } else {
            wave(canvas, width, height, .35f, .10f, phase, 0xFFCAD6E5, .62f);
            wave(canvas, width, height, .64f, .10f, phase + 1.8f, 0xFFB7C9DE, .40f);
            wave(canvas, width, height, .86f, .065f, phase + 3.2f, 0xFFDCE6F1, .75f);
        }
        canvas.restoreToCount(save);
        if (animate) target.postInvalidateDelayed(33L);
    }

    private void color(int c, float alpha) {
        paint.setColor(c);
        paint.setAlpha(Math.max(0, Math.min(255, Math.round((c >>> 24) * alpha))));
    }

    private void wave(Canvas c, float w, float h, float y, float amplitude, float p, int tint, float alpha) {
        float a = h * amplitude;
        float offset = (float) Math.sin(p) * a;
        float offset2 = (float) Math.cos(p) * a;
        float baseline = h * y;
        path.reset();
        path.moveTo(0, baseline + offset);
        path.cubicTo(w * .25f, baseline - a + offset2, w * .46f, baseline + a - offset, w * .62f, baseline);
        path.cubicTo(w * .81f, baseline - a - offset2, w * .92f, baseline - a, w, baseline - a + offset);
        path.lineTo(w, h);
        path.lineTo(0, h);
        path.close();
        color(tint, alpha);
        if (dark) {
            paint.setShader(new LinearGradient(0, baseline - a * 2f, w * .28f, baseline + a * 2.8f,
                    new int[] {0xFF090B0E, tint, 0xFF10151A, 0xFF080A0D},
                    new float[] {0f, .38f, .66f, 1f}, Shader.TileMode.CLAMP));
            c.drawPath(path, paint);
            paint.setShader(null);
        } else {
            c.drawPath(path, paint);
        }
    }
}
