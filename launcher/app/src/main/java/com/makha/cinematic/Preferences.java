package com.makha.cinematic;

import android.content.Context;
import android.graphics.Color;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

/** A detached editing transaction. Only save() changes persisted preferences. */
public final class Preferences {
    public String wallpaper = "", wallpaperMode = "Fill", theme = "Jade", motion = "Normal";
    public int dim = 15, focalX = 50, focalY = 50;
    public int dockAnchor = 2, dockWidth = 72, dockSize = 100, dockSpacing = 6, dockRadius = 22;
    public int dockOpacity = 76, dockOffset = 0, visibleApps = 6, gridColumns = 6;
    public int accent = Color.rgb(120,216,197), surface = Color.rgb(15,25,35), text = Color.WHITE;
    public boolean glow = true, clock = true, date = true, twentyFourHour = false;
    public boolean appColoredGlow = true;
    public boolean stackedHome = true, chicagoWeather = true, adaptiveWallpaper = true;
    public boolean ambient=true;
    public int ambientMinutes=2,ambientDim=55;
    public int glowStrength = 40, glowSpread = 10, outline = 2, focusScale = 104, duration = 150;
    public List<String> favorites = new ArrayList<>(), hidden = new ArrayList<>();
    public List<String> gridOrder = new ArrayList<>();
    public JSONObject sections = new JSONObject();
    public JSONObject categories = new JSONObject();
    public JSONObject labels = new JSONObject();
    // No integration is certified for this version. Never persist simulated viewing history.
    public boolean continueWatching = false;

    public static Preferences load(Context context) {
        String raw = context.getSharedPreferences("cinematic", Context.MODE_PRIVATE).getString("preferences", "{}");
        try { return fromJson(new JSONObject(raw)); } catch (JSONException e) { return new Preferences(); }
    }
    public Preferences copy() {
        try { return fromJson(new JSONObject(toJson().toString())); }
        catch(JSONException impossible) { throw new IllegalStateException(impossible); }
    }
    public void save(Context context) {
        context.getSharedPreferences("cinematic", Context.MODE_PRIVATE).edit()
            .putString("preferences", toJson().toString()).apply();
    }
    public int animationDuration() { return motion.equals("Off") ? 0 : motion.equals("Reduced") ? Math.min(duration,80) : duration; }
    public float scale() { return motion.equals("Normal") ? focusScale / 100f : 1f; }
    public void palette(String name) {
        theme = name;
        if (name.equals("Amber")) { accent = Color.rgb(244,194,120); surface = Color.rgb(35,26,20); text = Color.rgb(255,247,235); }
        else if (name.equals("Ice")) { accent = Color.rgb(146,193,255); surface = Color.rgb(17,25,42); text = Color.rgb(237,245,255); }
        else if (name.equals("High contrast")) { accent = Color.WHITE; surface = Color.BLACK; text = Color.WHITE; }
        else { accent = Color.rgb(120,216,197); surface = Color.rgb(15,25,35); text = Color.WHITE; }
    }
    public void resetAppearance() {
        Preferences fresh = new Preferences(); fresh.favorites = new ArrayList<>(favorites);
        fresh.hidden = new ArrayList<>(hidden); fresh.categories = categories;
        copyFrom(fresh);
    }
    private void copyFrom(Preferences p) {
        wallpaper=p.wallpaper; wallpaperMode=p.wallpaperMode; theme=p.theme; motion=p.motion;
        dim=p.dim; focalX=p.focalX; focalY=p.focalY; dockAnchor=p.dockAnchor; dockWidth=p.dockWidth;
        dockSize=p.dockSize; dockSpacing=p.dockSpacing; dockRadius=p.dockRadius; dockOpacity=p.dockOpacity;
        dockOffset=p.dockOffset; visibleApps=p.visibleApps; gridColumns=p.gridColumns;
        accent=p.accent; surface=p.surface; text=p.text; glow=p.glow; appColoredGlow=p.appColoredGlow; clock=p.clock; date=p.date;
        twentyFourHour=p.twentyFourHour; glowStrength=p.glowStrength; glowSpread=p.glowSpread;
        outline=p.outline; focusScale=p.focusScale; duration=p.duration; continueWatching=false;
        stackedHome=p.stackedHome;chicagoWeather=p.chicagoWeather;adaptiveWallpaper=p.adaptiveWallpaper;
        ambient=p.ambient;ambientMinutes=p.ambientMinutes;ambientDim=p.ambientDim;
    }
    public JSONObject toJson() {
        JSONObject j = new JSONObject();
        try {
            j.put("schema",1); j.put("wallpaper",wallpaper); j.put("wallpaperMode",wallpaperMode);
            j.put("theme",theme); j.put("motion",motion); j.put("dim",dim); j.put("focalX",focalX); j.put("focalY",focalY);
            j.put("dockAnchor",dockAnchor); j.put("dockWidth",dockWidth); j.put("dockSize",dockSize);
            j.put("dockSpacing",dockSpacing); j.put("dockRadius",dockRadius); j.put("dockOpacity",dockOpacity);
            j.put("dockOffset",dockOffset); j.put("visibleApps",visibleApps); j.put("gridColumns",gridColumns);
            j.put("accent",accent); j.put("surface",surface); j.put("text",text); j.put("glow",glow);j.put("appColoredGlow",appColoredGlow);
            j.put("clock",clock); j.put("date",date); j.put("twentyFourHour",twentyFourHour);
            j.put("glowStrength",glowStrength); j.put("glowSpread",glowSpread); j.put("outline",outline);
            j.put("focusScale",focusScale); j.put("duration",duration);
            j.put("favorites",new JSONArray(favorites)); j.put("hidden",new JSONArray(hidden)); j.put("categories",categories);j.put("labels",labels);
            j.put("gridOrder",new JSONArray(gridOrder));j.put("sections",sections);
            j.put("stackedHome",stackedHome);j.put("chicagoWeather",chicagoWeather);j.put("adaptiveWallpaper",adaptiveWallpaper);
            j.put("ambient",ambient);j.put("ambientMinutes",ambientMinutes);j.put("ambientDim",ambientDim);
        } catch (JSONException impossible) { throw new IllegalStateException(impossible); }
        return j;
    }
    static Preferences fromJson(JSONObject j) {
        Preferences p = new Preferences();
        p.wallpaper=j.optString("wallpaper",p.wallpaper); p.wallpaperMode=j.optString("wallpaperMode",p.wallpaperMode);
        p.theme=j.optString("theme",p.theme); p.motion=j.optString("motion",p.motion);
        if (!p.motion.equals("Normal") && !p.motion.equals("Reduced") && !p.motion.equals("Off")) p.motion="Normal";
        p.dim=bounded(j,"dim",p.dim,0,75); p.focalX=bounded(j,"focalX",50,0,100); p.focalY=bounded(j,"focalY",50,0,100);
        p.dockAnchor=bounded(j,"dockAnchor",p.dockAnchor,0,2); p.dockWidth=bounded(j,"dockWidth",p.dockWidth,45,90);
        p.dockSize=bounded(j,"dockSize",p.dockSize,80,120); p.dockSpacing=bounded(j,"dockSpacing",p.dockSpacing,0,24);
        p.dockRadius=bounded(j,"dockRadius",p.dockRadius,0,48); p.dockOpacity=bounded(j,"dockOpacity",p.dockOpacity,15,100);
        p.dockOffset=bounded(j,"dockOffset",p.dockOffset,-35,35); p.visibleApps=bounded(j,"visibleApps",p.visibleApps,1,8);
        p.gridColumns=bounded(j,"gridColumns",p.gridColumns,4,7);
        p.accent=j.optInt("accent",p.accent)|0xff000000; p.surface=j.optInt("surface",p.surface)|0xff000000; p.text=j.optInt("text",p.text)|0xff000000;
        p.glow=j.optBoolean("glow",true);p.appColoredGlow=j.optBoolean("appColoredGlow",true); p.clock=j.optBoolean("clock",true); p.date=j.optBoolean("date",true);
        p.twentyFourHour=j.optBoolean("twentyFourHour",false);
        p.stackedHome=j.optBoolean("stackedHome",true);p.chicagoWeather=j.optBoolean("chicagoWeather",true);p.adaptiveWallpaper=j.optBoolean("adaptiveWallpaper",true);
        p.glowStrength=bounded(j,"glowStrength",p.glowStrength,0,100); p.glowSpread=bounded(j,"glowSpread",p.glowSpread,0,18);
        p.outline=bounded(j,"outline",p.outline,1,4); p.focusScale=bounded(j,"focusScale",p.focusScale,100,106);
        p.duration=bounded(j,"duration",p.duration,0,300);
        p.ambient=j.optBoolean("ambient",true);p.ambientMinutes=bounded(j,"ambientMinutes",2,1,15);p.ambientDim=bounded(j,"ambientDim",55,20,90);
        p.favorites=strings(j.optJSONArray("favorites")); p.hidden=strings(j.optJSONArray("hidden"));
        p.gridOrder=strings(j.optJSONArray("gridOrder"));
        JSONObject sections=j.optJSONObject("sections");if(sections!=null)p.sections=sections;
        JSONObject c=j.optJSONObject("categories"); if(c!=null) p.categories=c;
        JSONObject labels=j.optJSONObject("labels");if(labels!=null)p.labels=labels;
        return p;
    }
    private static int bounded(JSONObject j,String key,int fallback,int min,int max) { return Math.max(min,Math.min(max,j.optInt(key,fallback))); }
    private static List<String> strings(JSONArray a) {
        List<String> result=new ArrayList<>();
        if(a!=null) for(int i=0;i<a.length();i++) { String s=a.optString(i,""); if(!s.isEmpty()&&!result.contains(s)) result.add(s); }
        return result;
    }
}
