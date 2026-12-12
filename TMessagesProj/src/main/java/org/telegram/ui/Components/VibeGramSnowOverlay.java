package org.telegram.ui.Components;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.Theme;
import java.util.Random;

/** Non-interactive falling snow, inspired by AlkuGram. No network or bitmap allocations per frame. */
public final class VibeGramSnowOverlay extends View implements SharedPreferences.OnSharedPreferenceChangeListener {
    private static final String TAG = "vibegram_snow_overlay";
    private final SharedPreferences prefs;
    private final PowerManager power;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] x = new float[100], y = new float[100], speed = new float[100], size = new float[100], phase = new float[100];
    private long last;
    public static SharedPreferences preferences(Context c) { return c.getApplicationContext().getSharedPreferences("vibegram_style", Context.MODE_PRIVATE); }
    public static void attach(Activity a) {
        View decor = a.getWindow().getDecorView();
        if (!(decor instanceof FrameLayout)) return;
        FrameLayout root = (FrameLayout) decor;
        if (root.findViewWithTag(TAG) != null) return;
        VibeGramSnowOverlay v = new VibeGramSnowOverlay(a);
        v.setTag(TAG);
        root.addView(v, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }
    private VibeGramSnowOverlay(Context c) {
        super(c);
        prefs = preferences(c);
        power = (PowerManager)c.getSystemService(Context.POWER_SERVICE);
        setClickable(false); setFocusable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        Random r = new Random();
        for (int i=0;i<x.length;i++) {
            x[i]=r.nextFloat(); y[i]=r.nextFloat(); speed[i]=.035f+r.nextFloat()*.10f;
            size[i]=1f+r.nextFloat()*2.2f; phase[i]=r.nextFloat()*6.28f;
        }
    }
    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); prefs.registerOnSharedPreferenceChangeListener(this); refresh(); }
    @Override protected void onDetachedFromWindow() { prefs.unregisterOnSharedPreferenceChangeListener(this); super.onDetachedFromWindow(); }
    @Override public void onSharedPreferenceChanged(SharedPreferences p,String key) { if (key.startsWith("snow")) post(this::refresh); }
    private void refresh() { last=0; setVisibility(prefs.getBoolean("snow",false)?VISIBLE:GONE); if (getVisibility()==VISIBLE) { bringToFront(); invalidate(); } }
    @Override public void onWindowFocusChanged(boolean focus) { super.onWindowFocusChanged(focus); last=0; if(focus && getVisibility()==VISIBLE) invalidate(); }
    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        if (!isShown() || !hasWindowFocus() || getWindowVisibility()!=VISIBLE) { last=0; return; }
        boolean saver=power!=null && power.isPowerSaveMode();
        long now=SystemClock.uptimeMillis();
        float dt=last==0?0:Math.min(.08f,(now-last)/1000f); last=now;
        int n=Math.max(15,Math.min(x.length,prefs.getInt("snow_density",55)));
        if(saver)n/=2;
        paint.setColor(Theme.isCurrentThemeDark()?0xFFFFFFFF:0xFF7E9AB8);
        float rate=prefs.getInt("snow_speed",100)/100f;
        for(int i=0;i<n;i++) {
            y[i]+=dt*speed[i]*rate; if(y[i]>1.03f)y[i]=-.03f;
            float xx=x[i]*getWidth()+AndroidUtilities.dp(12)*(float)Math.sin(now/1600.0+phase[i]);
            paint.setAlpha(100+i%120);
            c.drawCircle(xx,y[i]*getHeight(),AndroidUtilities.dp(size[i]),paint);
        }
        postInvalidateDelayed(saver?66:33);
    }
}
