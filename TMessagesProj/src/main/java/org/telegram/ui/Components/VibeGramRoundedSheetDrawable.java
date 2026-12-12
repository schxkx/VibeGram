// Adapted from Alkugram/android (GPL-2.0), commit 6a4c00051e20eefc26204e7f87bd919786d56a17.
// VibeGram adaptation: 2026-12-12, existing local preferences and theme integration.
/*
 * AlkuGram "Дизайн iOS": the background of bottom sheets — 38dp top corners and a grabber, like iOS 26 sheets.
 * Tinted through its color filter exactly like the stock sheet_shadow_round nine-patch (MULTIPLY over white).
 */

package org.telegram.ui.Components;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

import androidx.annotation.NonNull;

import org.telegram.ui.ActionBar.Theme;

public class VibeGramRoundedSheetDrawable extends Drawable {

    public static final int RADIUS = 38;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int drawableAlpha = 255;
    private final Paint grabberPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private final float[] radii = new float[8];

    public VibeGramRoundedSheetDrawable() {
        paint.setColor(0xFFFFFFFF);
        final float r = dp(RADIUS);
        radii[0] = radii[1] = radii[2] = radii[3] = r;
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        final Rect b = getBounds();
        rect.set(b.left, b.top, b.right, b.bottom + dp(RADIUS));
        path.rewind();
        path.addRoundRect(rect, radii, Path.Direction.CW);
        canvas.save();
        canvas.clipRect(b);
        int opacity = org.telegram.messenger.ApplicationLoader.applicationContext.getSharedPreferences("vibegram_glass", 0).getInt("sheet_opacity", 100);
        paint.setAlpha(Math.round(drawableAlpha * Math.max(50, Math.min(100, opacity)) / 100f));
        canvas.drawPath(path, paint);
        if (org.telegram.messenger.VibeGramAdvanced.enabled("alku_sheet_border")) {
            Paint outline = grabberPaint;
            outline.setStyle(Paint.Style.STROKE);
            outline.setStrokeWidth(dp(1));
            outline.setColor(Theme.isCurrentThemeDark() ? 0x55FFFFFF : 0x553C3C43);
            outline.setAlpha(Math.round(85f * drawableAlpha / 255f));
            canvas.drawPath(path, outline);
            outline.setStyle(Paint.Style.FILL);
        }
        canvas.restore();

        grabberPaint.setColor(Theme.isCurrentThemeDark() ? 0x4DFFFFFF : 0x4D3C3C43);
        grabberPaint.setAlpha(Math.round(77f * drawableAlpha / 255f));
        final float w = dp(36), h = dp(5);
        rect.set(b.centerX() - w / 2f, b.top + dp(5), b.centerX() + w / 2f, b.top + dp(5) + h);
        canvas.drawRoundRect(rect, h / 2f, h / 2f, grabberPaint);
    }

    @Override
    public boolean getPadding(@NonNull Rect padding) {
        padding.set(0, dp(6), 0, 0);
        return true;
    }

    @Override
    public int getAlpha() { return drawableAlpha; }

    @Override
    public void setAlpha(int alpha) {
        drawableAlpha = Math.max(0, Math.min(255, alpha));
        invalidateSelf();
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
        paint.setColorFilter(colorFilter);
        invalidateSelf();
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
