package com.makha.cinematic;

import android.graphics.Bitmap;

/** Small, static box-blur textures. Never process the full-resolution wallpaper. */
final class GlassTexture {
    static Bitmap wallpaper(Bitmap source) {
        if(source==null)return null;
        int w=Math.min(192,source.getWidth()),h=Math.max(1,Math.round(source.getHeight()*w/(float)source.getWidth()));
        // Extreme panoramas/portraits stay bounded too.
        if(h>192){w=Math.max(1,Math.round(w*192f/h));h=192;}
        Bitmap small=Bitmap.createScaledBitmap(source,w,h,true);
        Bitmap result=blur(small,3);
        if(small!=source)small.recycle();return result;
    }
    static Bitmap blur(Bitmap source,int radius) {
        int w=source.getWidth(),h=source.getHeight();int[] input=new int[w*h],temp=new int[w*h],out=new int[w*h];
        source.getPixels(input,0,w,0,0,w,h);
        for(int pass=0;pass<2;pass++) {
            for(int y=0;y<h;y++)for(int x=0;x<w;x++)temp[y*w+x]=average(input,w,h,x,y,radius,true);
            for(int y=0;y<h;y++)for(int x=0;x<w;x++)out[y*w+x]=average(temp,w,h,x,y,radius,false);
            int[] swap=input;input=out;out=swap;
        }
        return Bitmap.createBitmap(input,w,h,Bitmap.Config.ARGB_8888);
    }
    private static int average(int[] pixels,int w,int h,int x,int y,int radius,boolean horizontal) {
        int a=0,r=0,g=0,b=0,n=radius*2+1;
        for(int d=-radius;d<=radius;d++) {
            int xx=horizontal?Math.max(0,Math.min(w-1,x+d)):x,yy=horizontal?y:Math.max(0,Math.min(h-1,y+d));
            int c=pixels[yy*w+xx],alpha=c>>>24;
            // Premultiplied averaging prevents dark fringes around transparent reflections.
            a+=alpha;r+=((c>>>16)&255)*alpha;g+=((c>>>8)&255)*alpha;b+=(c&255)*alpha;
        }
        return a==0?0:((a/n)<<24)|((r/a)<<16)|((g/a)<<8)|(b/a);
    }
    private GlassTexture() {}
}
