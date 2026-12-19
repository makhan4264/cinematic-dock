package com.makha.cinematic;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import android.view.ViewGroup;

/** Decorative cached reflections and a focus pool. Redraws only when the dock changes. */
final class DockReflectionView extends View {
    private final ViewGroup dock;
    private final Preferences prefs;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final RectF destination=new RectF();
    DockReflectionView(Context context,ViewGroup dock,Preferences prefs) {
        super(context);this.dock=dock;this.prefs=prefs;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);setFocusable(false);
    }
    @Override protected void onDraw(Canvas canvas) {
        for(int i=0;i<dock.getChildCount();i++) {
            if(!(dock.getChildAt(i) instanceof FocusTile))continue;
            FocusTile tile=(FocusTile)dock.getChildAt(i);Bitmap reflected=tile.reflection();
            if(reflected!=null) {
                paint.setAlpha(150);destination.set(tile.getLeft(),0,tile.getRight(),getHeight());
                canvas.drawBitmap(reflected,null,destination,paint);paint.setAlpha(255);
            }
            if(prefs.glow&&tile.focusAmount()>0) {
                int save=canvas.save();canvas.translate(tile.getLeft()+tile.getWidth()/2f,0);
                canvas.scale(tile.getWidth()*.65f,Math.max(1,getHeight()*.95f));
                paint.setShader(tile.focusPool());paint.setAlpha(Math.round(220*tile.focusAmount()*Math.min(1,prefs.glowStrength/100f*1.8f)));
                canvas.drawCircle(0,0,1,paint);paint.setShader(null);paint.setAlpha(255);canvas.restoreToCount(save);
            }
        }
    }
}
