package com.makha.cinematic;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class AppCatalog {
    public static final String[] CATEGORIES={"All","Streaming","Music","Games","Tools","Other"};
    public static final class Entry {
        public final String id,label,category;
        public final ComponentName component;
        private final String launchCategory;
        private final ResolveInfo info;
        Entry(ResolveInfo ri,PackageManager pm,String launchCategory) {
            info=ri;this.launchCategory=launchCategory;component=new ComponentName(ri.activityInfo.packageName,ri.activityInfo.name);
            id=component.flattenToString(); label=String.valueOf(ri.loadLabel(pm));
            category=classify(ri.activityInfo.applicationInfo,label);
        }
        public Drawable icon(PackageManager pm) { return info.loadIcon(pm); }
        public Drawable banner(PackageManager pm) { return info.activityInfo.loadBanner(pm); }
        public Intent intent() { return new Intent(Intent.ACTION_MAIN).addCategory(launchCategory).setComponent(component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED); }
    }
    public static List<Entry> discover(Context c) {
        PackageManager pm=c.getPackageManager(); Map<String,Entry> apps=new LinkedHashMap<>();
        for(String category:new String[]{Intent.CATEGORY_LEANBACK_LAUNCHER,Intent.CATEGORY_LAUNCHER}) {
            for(ResolveInfo ri:pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(category),0)) {
                if(ri.activityInfo==null||!ri.activityInfo.enabled||!ri.activityInfo.exported||ri.activityInfo.packageName.equals(c.getPackageName())) continue;
                String requiredPermission=ri.activityInfo.permission;
                if(requiredPermission!=null&&!requiredPermission.isEmpty()&&pm.checkPermission(requiredPermission,c.getPackageName())!=PackageManager.PERMISSION_GRANTED)continue;
                // Prefer the TV entry point and avoid duplicate mobile/TV tiles for the same app.
                if(!apps.containsKey(ri.activityInfo.packageName)) {
                    try {apps.put(ri.activityInfo.packageName,new Entry(ri,pm,category));}
                    catch(RuntimeException packageChangedDuringDiscovery) { /* Retry at the next Activity entry. */ }
                }
            }
        }
        List<Entry> result=new ArrayList<>(apps.values());
        Collections.sort(result,Comparator.comparing(e->e.label.toLowerCase(Locale.ROOT)));
        return result;
    }
    static String classify(ApplicationInfo info,String label) {
        if(info.category==ApplicationInfo.CATEGORY_GAME || (info.flags&ApplicationInfo.FLAG_IS_GAME)!=0) return "Games";
        if(info.category==ApplicationInfo.CATEGORY_AUDIO) return "Music";
        if(info.category==ApplicationInfo.CATEGORY_VIDEO) return "Streaming";
        String n=(info.packageName+" "+label).toLowerCase(Locale.ROOT);
        if(n.matches(".*(netflix|stremio|plex|kodi|youtube|smarttube|primevideo|disney|hulu|twitch|jellyfin|emby|vlc).*")) return "Streaming";
        if(n.matches(".*(spotify|music|tidal|deezer|pandora).*")) return "Music";
        if(n.matches(".*(settings|launcher|manager|browser|explorer|downloader|magisk|vpn).*")) return "Tools";
        return "Other";
    }
    public static String category(Entry e,Preferences p) { return p.categories.optString(e.id,e.category); }
    public static String label(Entry e,Preferences p) {String value=p.labels.optString(e.id,e.label).trim();return value.isEmpty()?e.label:value;}
}
