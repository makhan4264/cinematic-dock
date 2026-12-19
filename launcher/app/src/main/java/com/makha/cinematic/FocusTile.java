package com.makha.cinematic;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.LinearGradient;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.animation.DecelerateInterpolator;

/** Reused native focus surface. Geometry is fixed; only focus amount and scale animate. */
public final class FocusTile extends View {
    private final Preferences prefs;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint textPaint=new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF bounds=new RectF(),ring=new RectF();
    private String label;
    private Drawable icon;
    private boolean wide;
    private Drawable banner;
    public FocusTile wide() {wide=true;return this;}
    public void banner(Drawable value) {banner=value;reflectionDirty=true;redraw();}
    private final boolean compact;
    private float amount;
    private float pressAmount;
    private ValueAnimator animator;
    private ValueAnimator pressAnimator;
    private boolean centerDown;
    private boolean inlineUtility, navigation;
    private boolean arranging,picked;
    public void arrangement(boolean enabled,boolean moving) {
        arranging=enabled;picked=moving;
        setContentDescription(label+(enabled?(moving?", moving":", arrange app"):""));invalidate();
    }
    private Shader glass, wash;
    private Shader pool;
    private int iconColor;
    int focusColor() {return !compact&&prefs.appColoredGlow&&!prefs.theme.equals("High contrast")&&iconColor!=0?iconColor:prefs.accent;}
    Shader focusPool() {return pool;}
    private void updateLighting() {
        int color=focusColor();
        wash=new RadialGradient(getWidth()/2f,getHeight()*.9f,Math.max(1,getWidth()*.8f),alpha(color,90),alpha(color,0),Shader.TileMode.CLAMP);
        pool=new RadialGradient(0,0,1,new int[]{color,color&0xffffff},null,Shader.TileMode.CLAMP);
    }
    private Runnable reflectionChanged;
    private Bitmap reflection;
    private boolean reflectionDirty=true;
    public FocusTile inlineUtility() {inlineUtility=true;return this;}
    public FocusTile navigation(boolean selected) {navigation=true;setSelected(selected);return this;}
    public void reflect(Runnable changed) {reflectionChanged=changed;}
    float focusAmount() {return amount;}
    Bitmap reflection() {
        if(!reflectionDirty)return reflection;
        reflectionDirty=false;
        if(getWidth()==0||getHeight()==0)return null;
        // A tiny static mirrored card, softened once, never a live blur operation.
        int w=128,h=Math.max(1,Math.round(getHeight()*128f/getWidth()));
        Bitmap card=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        Canvas source=new Canvas(card);source.scale(w/(float)getWidth(),h/(float)getHeight());
        drawCard(source,false);
        int rh=Math.max(1,h/3);Bitmap strip=Bitmap.createBitmap(w,rh,Bitmap.Config.ARGB_8888);
        Canvas mirror=new Canvas(strip);mirror.scale(1,-1);mirror.translate(0,-rh);
        mirror.drawBitmap(card,null,new RectF(0,0,w,rh),paint);
        paint.setShader(new LinearGradient(0,0,0,rh,0x8cffffff,0x00ffffff,Shader.TileMode.CLAMP));
        paint.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_IN));
        new Canvas(strip).drawRect(0,0,w,rh,paint);paint.setXfermode(null);paint.setShader(null);
        card.recycle();reflection=GlassTexture.blur(strip,2);strip.recycle();return reflection;
    }
    private void redraw() {invalidate();if(reflectionChanged!=null)reflectionChanged.run();}
    private final Runnable heldSelect=()->{
        if(centerDown&&isLongClickable()) {centerDown=false;setPressed(false);performLongClick();}
    };
    public FocusTile(Context c,Preferences p,String label,Drawable icon,boolean compact) {
        super(c); this.prefs=p; this.label=label; this.icon=icon; this.compact=compact;
        setFocusable(true); setFocusableInTouchMode(true); setClickable(true); setId(View.generateViewId()); setContentDescription(label);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }
    private float dp(float n) { return n*getResources().getDisplayMetrics().density; }
    public void icon(Drawable drawable) {icon(drawable,0);}
    public void icon(Drawable drawable,int color) {icon=drawable;iconColor=color;updateLighting();reflectionDirty=true;redraw();}
    public void bind(String value) {
        removeCallbacks(heldSelect);
        if(animator!=null)animator.cancel();if(pressAnimator!=null)pressAnimator.cancel();
        label=value;icon=null;iconColor=0;updateLighting();centerDown=false;pressAmount=0;amount=isFocused()?1:0;
        reflectionDirty=true;setContentDescription(value);updateScale();redraw();
    }
    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();amount=isFocused()?1:0;updateScale();invalidate();
    }
    @Override protected void onFocusChanged(boolean focused,int direction,android.graphics.Rect old) {
        super.onFocusChanged(focused,direction,old);
        if(!focused){removeCallbacks(heldSelect);centerDown=false;setPressed(false);}
        if(animator!=null) animator.cancel();
        animate().cancel();
        float target=focused?1:0;
        if(prefs.animationDuration()==0 || !ValueAnimator.areAnimatorsEnabled()) { amount=target; updateScale(); redraw(); return; }
        animator=ValueAnimator.ofFloat(amount,target); animator.setDuration(prefs.animationDuration());
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(a->{ amount=(float)a.getAnimatedValue(); updateScale(); redraw(); });
        animator.start();
    }
    private void updateScale() {
        float s=compact?1:(1+(prefs.scale()-1)*amount)*(prefs.motion.equals("Normal")?1-0.02f*pressAmount:1);
        setScaleX(s); setScaleY(s);
    }
    @Override protected void drawableStateChanged() {
        super.drawableStateChanged();
        // Called during View construction before our preferences field is assigned.
        if(prefs==null) return;
        if(pressAnimator!=null) pressAnimator.cancel();
        float target=isPressed()?1:0;
        if(!prefs.motion.equals("Normal")||prefs.duration==0||!ValueAnimator.areAnimatorsEnabled()) {pressAmount=target;updateScale();return;}
        pressAnimator=ValueAnimator.ofFloat(pressAmount,target);pressAnimator.setDuration(80);
        pressAnimator.addUpdateListener(a->{pressAmount=(float)a.getAnimatedValue();updateScale();});pressAnimator.start();
    }
    @Override public boolean onKeyDown(int key,KeyEvent event) {
        if(key==KeyEvent.KEYCODE_DPAD_CENTER||key==KeyEvent.KEYCODE_ENTER||key==KeyEvent.KEYCODE_NUMPAD_ENTER) {
            if(event.getRepeatCount()==0) {
                centerDown=true; setPressed(true); invalidate();
                if(isLongClickable())postDelayed(heldSelect,android.view.ViewConfiguration.getLongPressTimeout());
            }
            return true;
        }
        return super.onKeyDown(key,event);
    }
    @Override public boolean onKeyUp(int key,KeyEvent event) {
        if(key==KeyEvent.KEYCODE_DPAD_CENTER||key==KeyEvent.KEYCODE_ENTER||key==KeyEvent.KEYCODE_NUMPAD_ENTER) {
            boolean activate=centerDown&&!event.isCanceled(); centerDown=false; setPressed(false); invalidate();
            removeCallbacks(heldSelect);
            if(activate) performClick(); return true;
        }
        return super.onKeyUp(key,event);
    }
    @Override public boolean performClick() { return super.performClick(); }
    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) { super.onInitializeAccessibilityNodeInfo(info); info.setClassName("android.widget.Button"); info.setText(label); }
    @Override protected void onSizeChanged(int w,int h,int oldw,int oldh) {
        super.onSizeChanged(w,h,oldw,oldh);reflectionDirty=true;
        glass=new LinearGradient(0,0,0,Math.max(1,h),new int[]{0x253b4554,0x35101b2a,0x44101a28},null,Shader.TileMode.CLAMP);
        updateLighting();
    }
    @Override protected void onDraw(Canvas c) {drawCard(c,true);}
    private void drawCard(Canvas c,boolean focusedEffects) {
        float focus=focusedEffects?amount:0;
        float pad=dp(compact?5:6), radius=dp(compact?10:13);
        bounds.set(pad,pad,getWidth()-pad,getHeight()-pad);
        if(!compact&&prefs.glow&&prefs.glowSpread>0&&focus>0&&bounds.width()>0&&bounds.height()>0) {
            int blur=Math.max(1,Math.round(dp(prefs.glowSpread)*0.75f)),stroke=Math.max(1,Math.round(dp(prefs.outline)));
            int inset=blur*3+stroke;
            Bitmap glow=FocusGlow.texture(Math.round(bounds.width()),Math.round(bounds.height()),Math.round(radius),stroke,blur,focusColor());
            paint.setAlpha(Math.round(255*focus*Math.min(1,prefs.glowStrength/100f*1.6f)));paint.setFilterBitmap(true);
            c.drawBitmap(glow,bounds.left-inset,bounds.top-inset,paint);paint.setAlpha(255);
        }
        paint.setStyle(Paint.Style.FILL);paint.setColor(Color.WHITE);
        boolean flat=inlineUtility||navigation;
        if(!flat) {paint.setShader(glass);c.drawRoundRect(bounds,radius,radius,paint);paint.setShader(null);}
        if(focus>0) {
            paint.setShader(wash);paint.setAlpha(Math.round(255*focus));c.drawRoundRect(bounds,radius,radius,paint);paint.setShader(null);paint.setAlpha(255);
        }
        if(!flat) {
            paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(.6f));paint.setColor(Color.argb(62,225,240,255));c.drawRoundRect(bounds,radius,radius,paint);
        }
        if(focus>0) {paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(flat?1:prefs.outline));paint.setColor(alpha(focusColor(),(int)(255*focus)));c.drawRoundRect(bounds,radius,radius,paint);}
        paint.setStyle(Paint.Style.FILL);
        if(arranging&&!compact) {
            paint.setColor(focusColor());paint.setStrokeWidth(dp(1.4f));paint.setStyle(picked?Paint.Style.FILL:Paint.Style.STROKE);
            c.drawCircle(bounds.right-dp(9),bounds.top+dp(9),dp(2.5f),paint);paint.setStyle(Paint.Style.FILL);
        }
        if(compact) {
            if(icon!=null) {
                if(inlineUtility) {
                    int size=Math.round(dp(19)),x=Math.round(bounds.left+dp(11)),y=Math.round(bounds.centerY()-size/2f);
                    icon.setBounds(x,y,x+size,y+size);icon.draw(c);
                    textPaint.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));textPaint.setTextSize(dp(14));textPaint.setColor(prefs.text);textPaint.setTextAlign(Paint.Align.LEFT);
                    c.drawText(label,x+size+dp(9),bounds.centerY()-(textPaint.ascent()+textPaint.descent())/2,textPaint);return;
                }
                int size=Math.round(dp(20));int x=Math.round(bounds.centerX())-size/2,y=Math.round(bounds.top+dp(5));
                icon.setBounds(x,y,x+size,y+size);icon.draw(c);
                textPaint.setTextSize(12*getResources().getDisplayMetrics().scaledDensity);textPaint.setColor(prefs.text);textPaint.setTextAlign(Paint.Align.CENTER);
                c.drawText(label,bounds.centerX(),bounds.bottom-dp(5),textPaint);return;
            }
            textPaint.setTextSize(dp(inlineUtility?14:16)*getResources().getConfiguration().fontScale); textPaint.setColor(prefs.text);
            textPaint.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL)); textPaint.setTextAlign(Paint.Align.CENTER);
            CharSequence fitted=TextUtils.ellipsize(label,textPaint,bounds.width()-dp(20),TextUtils.TruncateAt.END);
            c.drawText(fitted.toString(),bounds.centerX(),bounds.centerY()-(textPaint.ascent()+textPaint.descent())/2,textPaint);
            if(navigation&&isSelected()) {paint.setColor(prefs.accent);c.drawRoundRect(bounds.centerX()-dp(13),bounds.bottom-dp(3),bounds.centerX()+dp(13),bounds.bottom-dp(1),dp(1),dp(1),paint);}
        } else {
            if(wide&&banner!=null&&banner.getIntrinsicWidth()>0&&banner.getIntrinsicHeight()>0) {
                float bw=bounds.width()-dp(10),bh=bounds.height()-dp(10);
                float scale=Math.min(bw/banner.getIntrinsicWidth(),bh/banner.getIntrinsicHeight());
                int ww=Math.round(banner.getIntrinsicWidth()*scale),hh=Math.round(banner.getIntrinsicHeight()*scale);
                int bx=Math.round(bounds.centerX()-ww/2f),by=Math.round(bounds.centerY()-hh/2f);
                banner.setBounds(bx,by,bx+ww,by+hh);banner.draw(c);return;
            }
            int size=(int)Math.min(bounds.width()*0.46f,bounds.height()*0.48f);
            float iconY=bounds.top+bounds.height()*.39f;
            int x=(int)bounds.centerX()-size/2, y=(int)iconY-size/2;
            if(icon!=null) { icon.setBounds(x,y,x+size,y+size); icon.draw(c); }
            else {
                paint.setColor(prefs.text);
                float step=size/2f,cell=step*.78f;
                for(int row=0;row<2;row++) for(int col=0;col<2;col++) {
                    float left=x+col*step,top=y+row*step;c.drawRoundRect(left,top,left+cell,top+cell,dp(2),dp(2),paint);
                }
            }
            textPaint.setTextSize(13*getResources().getDisplayMetrics().scaledDensity); textPaint.setColor(prefs.text);
            textPaint.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL)); textPaint.setTextAlign(Paint.Align.CENTER);
            // Keep common TV app names readable in the seven-item dock without
            // making every label small. Very long names still ellipsize.
            float density=getResources().getDisplayMetrics().scaledDensity;
            float available=bounds.width()-dp(12);
            float measured=textPaint.measureText(label);
            if(measured>available)textPaint.setTextSize(Math.max(12*density,13*density*available/measured));
            String fitted=TextUtils.ellipsize(label,textPaint,available,TextUtils.TruncateAt.END).toString();
            c.drawText(fitted,bounds.centerX(),bounds.bottom-dp(10),textPaint);
        }
    }
    private static int alpha(int color,int a) { return (Math.max(0,Math.min(255,a))<<24)|(color&0x00ffffff); }
    @Override protected void onDetachedFromWindow() { removeCallbacks(heldSelect);if(animator!=null) animator.cancel(); if(pressAnimator!=null)pressAnimator.cancel();centerDown=false;super.onDetachedFromWindow(); }
}
