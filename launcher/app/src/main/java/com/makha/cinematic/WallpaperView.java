package com.makha.cinematic;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** Static photo, a single bitmap, and a cheap contrast scrim. No render loop. */
public final class WallpaperView extends View {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final RectF destination=new RectF();
    private Bitmap bitmap;
    private Preferences prefs;
    private int atmosphere;
    public void atmosphere(int color) {if(atmosphere!=color){atmosphere=color;invalidate();}}
    public WallpaperView(Context context,Preferences p) { super(context); prefs=p; setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); }
    public void update(Preferences p) { prefs=p; invalidate(); }
    public void image(Bitmap b) { bitmap=b; invalidate(); }
    @Override protected void onDraw(Canvas c) {
        c.drawColor(Color.rgb(12,22,35));
        if(bitmap!=null&&!bitmap.isRecycled()) {
            float sx=getWidth()/(float)bitmap.getWidth(), sy=getHeight()/(float)bitmap.getHeight();
            float scale=prefs.wallpaperMode.equals("Fit")?Math.min(sx,sy):Math.max(sx,sy);
            float w=bitmap.getWidth()*scale,h=bitmap.getHeight()*scale;
            float x=(getWidth()-w)*prefs.focalX/100f, y=(getHeight()-h)*prefs.focalY/100f;
            destination.set(x,y,x+w,y+h); paint.setColor(Color.WHITE); c.drawBitmap(bitmap,null,destination,paint);
        }
        if(prefs.adaptiveWallpaper&&prefs.wallpaper.isEmpty()) c.drawColor(atmosphere);
        c.drawColor(Color.argb(prefs.dim*255/100,0,0,0));
    }
}
