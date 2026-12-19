package com.makha.cinematic;

import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.LruCache;

/** Small, shared, preblurred outline textures; no blur filter runs during animation. */
final class FocusGlow {
    private static final LruCache<String,Bitmap> CACHE=new LruCache<String,Bitmap>(2*1024*1024) {
        @Override protected int sizeOf(String key,Bitmap value) {return value.getAllocationByteCount();}
    };
    static Bitmap texture(int width,int height,int radius,int stroke,int blur,int color) {
        String key=width+":"+height+":"+radius+":"+stroke+":"+blur+":"+color;
        Bitmap image=CACHE.get(key);if(image!=null)return image;
        int inset=blur*3+stroke;
        image=Bitmap.createBitmap(width+2*inset,height+2*inset,Bitmap.Config.ARGB_8888);
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.DITHER_FLAG);p.setColor(color);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(stroke);
        Canvas canvas=new Canvas(image);
        p.setStrokeWidth(stroke*2f);p.setMaskFilter(new BlurMaskFilter(Math.max(1,blur),BlurMaskFilter.Blur.NORMAL));
        canvas.drawRoundRect(inset,inset,inset+width,inset+height,radius,radius,p);
        p.setStrokeWidth(stroke);p.setMaskFilter(new BlurMaskFilter(Math.max(1,blur/3f),BlurMaskFilter.Blur.NORMAL));
        canvas.drawRoundRect(inset,inset,inset+width,inset+height,radius,radius,p);
        CACHE.put(key,image);return image;
    }
    private FocusGlow() {}
}
