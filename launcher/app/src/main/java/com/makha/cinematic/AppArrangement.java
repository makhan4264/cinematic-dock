package com.makha.cinematic;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** User order and two sections; never changes installed packages. */
final class AppArrangement {
    static final String APPS="Apps",TOOLS="Tools & Files";
    static final String[] SECTIONS={APPS,TOOLS};
    static String section(AppCatalog.Entry app,Preferences p) {
        String chosen=p.sections.optString(app.id,"");
        if(chosen.equals(APPS)||chosen.equals(TOOLS))return chosen;
        String name=(app.component.getPackageName()+" "+app.label).toLowerCase(Locale.ROOT);
        boolean utility=AppCatalog.category(app,p).equals("Tools")||name.matches(".*(documentsui|downloads|commandcraft|obtainium|troubleshooting|file manager|file explorer).*" );
        return utility?TOOLS:APPS;
    }
    static List<AppCatalog.Entry> entries(List<AppCatalog.Entry> catalog,Preferences p,String section) {
        List<AppCatalog.Entry> result=new ArrayList<>();
        for(AppCatalog.Entry app:catalog)if(!p.hidden.contains(app.id)&&section(app,p).equals(section))result.add(app);
        Map<String,Integer> rank=new HashMap<>();
        for(int i=0;i<p.gridOrder.size();i++)rank.put(p.gridOrder.get(i),i);
        result.sort((a,b)->Integer.compare(rank.getOrDefault(a.id,Integer.MAX_VALUE),rank.getOrDefault(b.id,Integer.MAX_VALUE)));
        return result;
    }
    static List<String> ids(List<AppCatalog.Entry> entries) {
        List<String> ids=new ArrayList<>();for(AppCatalog.Entry app:entries)ids.add(app.id);return ids;
    }
    static List<String> merge(List<String> visible,List<String> previous) {
        List<String> result=new ArrayList<>(visible);
        for(String id:previous)if(!result.contains(id))result.add(id);
        return result;
    }
}
