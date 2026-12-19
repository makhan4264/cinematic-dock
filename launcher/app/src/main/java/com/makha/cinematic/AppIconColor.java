package com.makha.cinematic;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

/** Dominant chromatic icon color, sampled once on the icon-loading worker. */
final class AppIconColor {
    static int extract(Drawable icon) {
        Bitmap sample=Bitmap.createBitmap(32,32,Bitmap.Config.ARGB_8888);
        Rect previous=new Rect(icon.getBounds());
        try {
            icon.setBounds(0,0,32,32);icon.draw(new Canvas(sample));
            float[] votes=new float[24],red=new float[24],green=new float[24],blue=new float[24];
            int[] pixels=new int[1024];sample.getPixels(pixels,0,32,0,0,32,32);float[] hsv=new float[3];
            for(int color:pixels) {
                Color.colorToHSV(color,hsv);
                // Ignore transparent padding, white logos/backplates and near-black backgrounds.
                if(Color.alpha(color)<128||hsv[1]<.25f||hsv[2]<.28f)continue;
                int bucket=Math.round(hsv[0]/15f)%24;
                float weight=(Color.alpha(color)/255f)*hsv[1]*hsv[2]*hsv[2];
                votes[bucket]+=weight;red[bucket]+=Color.red(color)*weight;
                green[bucket]+=Color.green(color)*weight;blue[bucket]+=Color.blue(color)*weight;
            }
            int best=0;for(int i=1;i<24;i++)if(votes[i]>votes[best])best=i;
            if(votes[best]<2)return 0;
            Color.RGBToHSV(Math.round(red[best]/votes[best]),Math.round(green[best]/votes[best]),Math.round(blue[best]/votes[best]),hsv);
            // Keep the icon hue while lifting dark colors enough to read as emitted light.
            hsv[1]=Math.max(.55f,Math.min(.85f,hsv[1]));hsv[2]=Math.max(.88f,hsv[2]);
            return Color.HSVToColor(hsv);
        } finally {icon.setBounds(previous);sample.recycle();}
    }
    private AppIconColor() {}
}
