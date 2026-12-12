package org.telegram.ui.Components;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import org.telegram.ui.ActionBar.Theme;

/** Translucent native section cards; no additional bitmap or blur allocation. */
public final class VibeGramGlassSections {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final float[] radii = new float[8];

    public void draw(Canvas canvas, RectF rect, float top, float bottom, float alpha) {
        if (rect.width() <= 0 || rect.height() <= 0 || alpha <= 0) return;
        float opacity = Math.min(1f, alpha);
        boolean dark = Theme.isCurrentThemeDark();
        for (int i = 0; i < 8; i++) radii[i] = Math.max(0, i < 4 ? top : bottom);
        path.reset();
        path.addRoundRect(rect, radii, Path.Direction.CW);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(dark ? 0xFF777F89 : 0xFFFFFFFF);
        paint.setAlpha(Math.round((dark ? 49 : 220) * opacity));
        canvas.drawPath(path, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, org.telegram.messenger.AndroidUtilities.dpf2(0.65f)));
        paint.setColor(dark ? 0xFFE6E9EE : 0xFF8495AA);
        paint.setAlpha(Math.round((dark ? 25 : 65) * opacity));
        canvas.drawPath(path, paint);
        paint.setStyle(Paint.Style.FILL);
    }
}
