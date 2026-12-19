package com.makha.cinematic;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Frosted wallpaper sample aligned with the underlying photo; no real-time blur. */
final class GlassDockDrawable extends Drawable {
    private final Preferences prefs;
    private final float density;
    private final int screenWidth,screenHeight,left,top;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final RectF rectangle=new RectF(),photo=new RectF();
    private final Path clip=new Path();
    private Bitmap image;
    private Shader sheen;
    GlassDockDrawable(Preferences p,float density,int sw,int sh,int left,int top,Bitmap image) {
        prefs=p;this.density=density;screenWidth=sw;screenHeight=sh;this.left=left;this.top=top;this.image=image;
    }
    void image(Bitmap value) {image=value;invalidateSelf();}
    @Override protected void onBoundsChange(Rect bounds) {
        rectangle.set(bounds);rectangle.inset(density*.5f,density*.5f);clip.reset();
        clip.addRoundRect(rectangle,prefs.dockRadius*density,prefs.dockRadius*density,Path.Direction.CW);
        sheen=new LinearGradient(0,bounds.top,0,bounds.bottom,0x14ffffff,0x03ffffff,Shader.TileMode.CLAMP);
    }
    @Override public void draw(Canvas c) {
        float radius=prefs.dockRadius*density;int save=c.save();c.clipPath(clip);
        c.drawColor(Color.rgb(12,22,35));
        if(image!=null) {
            float sx=screenWidth/(float)image.getWidth(),sy=screenHeight/(float)image.getHeight();
            float scale=prefs.wallpaperMode.equals("Fit")?Math.min(sx,sy):Math.max(sx,sy);
            float w=image.getWidth()*scale,h=image.getHeight()*scale;
            float x=(screenWidth-w)*prefs.focalX/100f-left,y=(screenHeight-h)*prefs.focalY/100f-top;
            photo.set(x,y,x+w,y+h);paint.setColor(Color.WHITE);c.drawBitmap(image,null,photo,paint);
            c.drawColor(Color.argb(prefs.dim*255/100,0,0,0));
        }
        float opacity=prefs.dockOpacity/100f;
        c.drawColor((Math.round(255*opacity*opacity)<<24)|(prefs.surface&0xffffff));
        paint.setShader(sheen);c.drawRect(rectangle,paint);paint.setShader(null);c.restoreToCount(save);
        paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(density*.65f);paint.setColor(0x65d6e7f4);
        c.drawRoundRect(rectangle,radius,radius,paint);paint.setStyle(Paint.Style.FILL);
    }
    @Override public void getOutline(Outline outline) {outline.setRoundRect(getBounds(),prefs.dockRadius*density);}
    @Override public void setAlpha(int alpha) {}
    @Override public void setColorFilter(ColorFilter colorFilter) {}
    @Override public int getOpacity() {return PixelFormat.TRANSLUCENT;}
}
