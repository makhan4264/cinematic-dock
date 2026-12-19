package com.makha.cinematic;

import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import org.json.JSONException;

/** Remote-operable settings. All controls edit the Activity's detached draft. */
final class SettingsPanel {
    private final MainActivity activity;
    private final Preferences prefs;
    private final LinearLayout body;
    private final List<View> controls=new ArrayList<>();
    private final ScrollView scroll;
    private SettingsPanel(MainActivity a) {
        activity=a; prefs=a.editing();
        LinearLayout page=a.settingsSheet("Customize · "+a.settingsPage());
        LinearLayout actions=row();
        for(String label:new String[]{"Preview","Apply","Cancel"}) {
            FocusTile v=a.settingsAction(label,()->{if(label.equals("Preview")) a.settingsPreview(); else if(label.equals("Apply")) a.settingsApply(); else a.settingsCancel();});
            actions.addView(v,new LinearLayout.LayoutParams(px(140),px(52)));
        }
        page.addView(actions,new LinearLayout.LayoutParams(-1,px(56)));
        scroll=new ScrollView(a); scroll.setFillViewport(false);scroll.setClipToPadding(true);scroll.setClipChildren(true);
        scroll.addOnLayoutChangeListener((v,l,t,r,b,oldL,oldT,oldR,oldB)->v.setClipBounds(new android.graphics.Rect(0,0,r-l,b-t)));
        scroll.setPadding(px(5),px(8),px(5),px(15)); body=column(); scroll.addView(body);
        page.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        scroll.setOnScrollChangeListener((v,x,y,oldx,oldy)->a.rememberSettingsScroll(y));
    }
    static void build(MainActivity a) { SettingsPanel p=new SettingsPanel(a); p.populate(); p.restore(); }
    private int px(float n) { return activity.pixels(n); }
    private LinearLayout column() { LinearLayout v=new LinearLayout(activity); v.setOrientation(LinearLayout.VERTICAL); v.setClipChildren(false); return v; }
    private LinearLayout row() { LinearLayout v=new LinearLayout(activity); v.setOrientation(LinearLayout.HORIZONTAL); v.setClipChildren(false); return v; }
    private void note(String value) {
        TextView v=activity.settingsText(value,16); v.setPadding(px(14),px(10),px(14),px(10)); body.addView(v,new LinearLayout.LayoutParams(-1,-2));
    }
    private FocusTile button(String key,String label,Runnable action) {
        FocusTile v=activity.settingsAction(label,action); v.setTag(key);
        v.setOnFocusChangeListener((w,focus)->{ if(focus) activity.rememberSettingsFocus(key); });
        body.addView(v,new LinearLayout.LayoutParams(-1,px(54))); controls.add(v); return v;
    }
    private void bool(String key,String label,boolean value,Consumer<Boolean> change) {
        button(key,label+": "+(value?"On":"Off"),()->{change.accept(!value);activity.settingsRender();});
    }
    private void choice(String key,String label,String value,String[] choices,Consumer<String> change) {
        button(key,label+": "+value,()->activity.dialog().setTitle(label)
            .setSingleChoiceItems(choices,Arrays.asList(choices).indexOf(value),(dialog,which)->{change.accept(choices[which]);dialog.dismiss();activity.settingsRender();})
            .setNegativeButton("Cancel",null).show());
    }
    private void range(String key,String label,int value,int min,int max,int step,IntConsumer change) {
        LinearLayout group=column(); group.setPadding(px(14),px(4),px(14),px(4));
        TextView title=activity.settingsText(label+": "+value,17); group.addView(title);
        SeekBar seek=new SeekBar(activity); seek.setMax((max-min)/step); seek.setProgress((value-min)/step); seek.setKeyProgressIncrement(1);
        seek.setContentDescription(label); seek.setTag(key);
        seek.setPadding(px(14),px(8),px(14),px(8));
        android.graphics.drawable.StateListDrawable focus=new android.graphics.drawable.StateListDrawable();
        GradientDrawable focused=new GradientDrawable(); focused.setColor(Color.argb(50,120,216,197)); focused.setCornerRadius(px(8)); focused.setStroke(px(2),prefs.accent);
        focus.addState(new int[]{android.R.attr.state_focused},focused); focus.addState(new int[]{},new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT)); seek.setBackground(focus);
        seek.setOnFocusChangeListener((v,f)->{if(f) activity.rememberSettingsFocus(key);});
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar,int progress,boolean user) { if(user) {int n=min+progress*step;change.accept(n);title.setText(label+": "+n);} }
            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) {}
        });
        group.addView(seek,new LinearLayout.LayoutParams(-1,px(42))); body.addView(group); controls.add(seek);
    }
    private void color(String key,String label,int value,IntConsumer change) {
        button(key,label+": "+String.format("#%06X",value&0xffffff),()->{
            EditText input=new EditText(activity); input.setSingleLine(true); input.setText(String.format("#%06X",value&0xffffff));
            input.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS); input.setSelectAllOnFocus(true);
            AlertDialog dialog=activity.dialog().setTitle(label+" · #RRGGBB").setView(input).setPositiveButton("Use in draft",null).setNegativeButton("Cancel",null).create();
            dialog.setOnShowListener(w->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
                String text=input.getText().toString().trim();
                if(!text.matches("#[0-9a-fA-F]{6}")) { input.setError("Enter # followed by six hexadecimal digits");return; }
                change.accept(Color.parseColor(text)); prefs.theme="Custom"; dialog.dismiss(); activity.settingsRender();
            })); dialog.show();
        });
    }
    private void populate() {
        switch(activity.settingsPage()) {
            case "Wallpaper": wallpaper(); break;
            case "Dock": dock(); break;
            case "Theme": theme(); break;
            case "Focus & motion": focus(); break;
            case "Apps": apps(); break;
            default: overview();
        }
    }
    private void overview() {
        note("Changes stay in a draft. Preview shows Home; Apply saves, Cancel discards. Back returns one level.");
        button("arrange-home","Arrange Home apps",activity::settingsArrangeHome);
        for(String section:new String[]{"Wallpaper","Dock","Theme","Focus & motion","Apps"}) button(section,section,()->activity.settingsPage(section));
        button("system-settings","Fire TV system settings",activity::openSystemSettings);
        bool("clock","Clock",prefs.clock,v->prefs.clock=v); bool("date","Date",prefs.date,v->prefs.date=v);
        bool("clock24","24-hour clock",prefs.twentyFourHour,v->prefs.twentyFourHour=v);
        range("columns","All Apps columns",prefs.gridColumns,4,7,1,v->prefs.gridColumns=v);
        bool("stackedHome","Favorites + All Apps home",prefs.stackedHome,v->prefs.stackedHome=v);
        bool("chicagoWeather","Chicago weather (internet)",prefs.chicagoWeather,v->prefs.chicagoWeather=v);
        button("reset","Reset appearance in draft",()->activity.dialog().setTitle("Reset appearance?")
            .setMessage("Restore appearance defaults in this draft. Favorites, categories and hidden apps are preserved. Apply is still required.")
            .setPositiveButton("Reset draft",(d,w)->{prefs.resetAppearance();activity.settingsRender();}).setNegativeButton("Cancel",null).show());
    }
    private void wallpaper() {
        bool("adaptiveWallpaper","Adaptive bundled wallpaper",prefs.adaptiveWallpaper,v->prefs.adaptiveWallpaper=v);
        note("Bundled image changes its tone by Chicago time and weather. Custom images are not tinted.");
        bool("ambient","Idle wallpaper",prefs.ambient,v->prefs.ambient=v);
        range("ambientMinutes","Idle after (minutes)",prefs.ambientMinutes,1,15,1,v->prefs.ambientMinutes=v);
        range("ambientDim","Idle wallpaper dimming (%)",prefs.ambientDim,20,90,5,v->prefs.ambientDim=v);
        note("Home shows your dimmed wallpaper while idle. A navigation button returns to Home. Normal TV sleep remains active; other apps are unaffected.");
        note(prefs.wallpaper.isEmpty()?"Dusk Lake · bundled cinematic wallpaper":"Custom image · local document URI");
        button("choose","Choose local wallpaper…",activity::chooseWallpaper);
        button("bundled","Use Dusk Lake in draft",()->{prefs.wallpaper="";activity.settingsRender();});
        choice("fit","Image fit",prefs.wallpaperMode,new String[]{"Fill","Fit"},v->prefs.wallpaperMode=v);
        range("dim","Dimming (%)",prefs.dim,0,75,5,v->prefs.dim=v);
        range("focalX","Horizontal focal point (%)",prefs.focalX,0,100,5,v->prefs.focalX=v);
        range("focalY","Vertical focal point (%)",prefs.focalY,0,100,5,v->prefs.focalY=v);
        note("Image decoding runs off the UI thread and samples to a bounded pixel budget. On Fire OS a compatible document picker may need to be available.");
    }
    private void dock() {
        String[] positions={"Top","Middle","Bottom"};
        choice("anchor","Dock position",positions[prefs.dockAnchor],positions,v->prefs.dockAnchor=Arrays.asList(positions).indexOf(v));
        range("width","Dock width (% of screen)",prefs.dockWidth,45,90,1,v->prefs.dockWidth=v);
        range("size","Tile size (%)",prefs.dockSize,80,120,5,v->prefs.dockSize=v);
        range("slots","Maximum visible favorites",prefs.visibleApps,1,8,1,v->prefs.visibleApps=v);
        range("spacing","Tile spacing (dp)",prefs.dockSpacing,0,24,2,v->prefs.dockSpacing=v);
        range("radius","Dock corner radius (dp)",prefs.dockRadius,0,48,2,v->prefs.dockRadius=v);
        range("opacity","Dock opacity (%)",prefs.dockOpacity,15,100,5,v->prefs.dockOpacity=v);
        range("offset","Vertical offset (dp)",prefs.dockOffset,-35,35,1,v->prefs.dockOffset=v);
        note("In Favorites + All Apps mode, dock position is reserved for the gallery. Switch to the original dock layout for position controls.");
        note("The dock respects the TV safe area. When space is tight it shows fewer favorites; All Apps always remains available. Glass uses translucency, with no live blur.");
    }
    private void theme() {
        choice("theme","Theme",prefs.theme,new String[]{"Jade","Amber","Ice","High contrast"},prefs::palette);
        color("accent","Theme accent / fixed glow color",prefs.accent,v->prefs.accent=v);
        color("surface","Dock surface color",prefs.surface,v->prefs.surface=v);
        color("text","Text color",prefs.text,v->prefs.text=v);
        double contrast=contrast(prefs.text,prefs.surface);
        note(String.format(java.util.Locale.ROOT,"Text / dock contrast: %.1f:1 before transparency. %s",contrast,contrast<4.5?"Consider a darker surface, brighter text or higher opacity for readability.":"Preview with your wallpaper to check readability."));
        note("Theme changes preserve app arrangement and motion preferences.");
    }
    private void focus() {
        bool("glow","Focus glow",prefs.glow,v->prefs.glow=v);
        bool("appColoredGlow","Match glow to app icon",prefs.appColoredGlow,v->prefs.appColoredGlow=v);
        range("strength","Glow strength (%)",prefs.glowStrength,0,100,5,v->prefs.glowStrength=v);
        range("spread","Glow spread (dp)",prefs.glowSpread,0,18,1,v->prefs.glowSpread=v);
        range("outline","Focus outline (dp)",prefs.outline,1,4,1,v->prefs.outline=v);
        range("scale","Focused scale (%)",prefs.focusScale,100,106,1,v->prefs.focusScale=v);
        choice("motion","Motion",prefs.motion,new String[]{"Normal","Reduced","Off"},v->prefs.motion=v);
        range("duration","Focus duration (ms)",prefs.duration,0,300,10,v->prefs.duration=v);
        note("Default: 150 ms, 1.04× scale. Reduced mode keeps geometry still and limits the fade to 80 ms. Off is instant. System-disabled animations are respected. Focus never pulses while idle.");
    }
    private void apps() {
        note("Hold Select or press Menu on any Home/grid app for quick arrangement. Here you can also restore hidden apps and edit labels. Changes here still need Apply.");
        button("arrangement-reset","Reset app arrangement in draft",()->activity.dialog().setTitle("Reset app arrangement?")
            .setMessage("Clear favorites, grid order, hidden apps and section overrides in this draft. Appearance is preserved.")
            .setPositiveButton("Clear draft",(d,w)->{prefs.favorites.clear();prefs.gridOrder.clear();prefs.hidden.clear();prefs.categories=new org.json.JSONObject();prefs.sections=new org.json.JSONObject();prefs.labels=new org.json.JSONObject();activity.settingsRender();}).setNegativeButton("Cancel",null).show());
        if(activity.catalog().isEmpty()) note("No launchable apps discovered yet.");
        for(AppCatalog.Entry e:activity.catalog()) {
            int index=prefs.favorites.indexOf(e.id);
            String status="  · "+AppArrangement.section(e,prefs)+(index>=0?"  · Home #"+(index+1):"")+(prefs.hidden.contains(e.id)?"  · Hidden":"");
            button(e.id,e.label+status,()->editApp(e));
        }
    }
    private void editApp(AppCatalog.Entry e) {
        boolean pinned=prefs.favorites.contains(e.id),hidden=prefs.hidden.contains(e.id);
        String[] actions={pinned?"Remove from Home":"Add to Home","Move Home app…",hidden?"Show in All Apps":"Hide from All Apps","Move to section…","Custom label…"};
        activity.dialog().setTitle(e.label).setItems(actions,(d,which)->{
            switch(which) {
                case 0: if(pinned) prefs.favorites.remove(e.id); else {prefs.favorites.add(e.id);prefs.hidden.remove(e.id);} activity.settingsRender();break;
                case 1: if(pinned) move(e); else activity.dialog().setMessage("Pin this app before moving it.").setPositiveButton("OK",null).show();break;
                case 2: if(hidden) prefs.hidden.remove(e.id); else prefs.hidden.add(e.id);activity.settingsRender();break;
                case 3:
                    String[] cats=AppArrangement.SECTIONS;
                    activity.dialog().setTitle("Section for "+e.label).setItems(cats,(dialog,pos)->{
                        try {prefs.sections.put(e.id,cats[pos]);} catch(JSONException impossible) {throw new IllegalStateException(impossible);} activity.settingsRender();
                    }).setNegativeButton("Cancel",null).show(); break;
                case 4:
                    EditText input=new EditText(activity);input.setSingleLine(true);input.setText(AppCatalog.label(e,prefs));input.setSelectAllOnFocus(true);
                    input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(32)});
                    activity.dialog().setTitle("Label for "+e.label).setView(input)
                        .setMessage("Use a short label for the dock. Blank restores the installed app name. Apply is still required.")
                        .setPositiveButton("Keep in draft",(dialog,w)->{
                            String value=input.getText().toString().trim();try{if(value.isEmpty()||value.equals(e.label))prefs.labels.remove(e.id);else prefs.labels.put(e.id,value);}catch(JSONException impossible){throw new IllegalStateException(impossible);}
                            activity.settingsRender();
                        }).setNegativeButton("Cancel",null).show();break;
            }
        }).setNegativeButton("Cancel",null).show();
    }
    private void move(AppCatalog.Entry selected) {
        List<String> order=new ArrayList<>(prefs.favorites); final int[] at={order.indexOf(selected.id)};
        TextView list=activity.settingsText("",20); list.setPadding(px(24),px(18),px(24),px(18));
        Runnable update=()->{
            StringBuilder b=new StringBuilder("Use arrows to move. Select keeps this order in the draft. Back cancels.\n\n");
            for(int i=0;i<order.size();i++) {
                String label=order.get(i); for(AppCatalog.Entry e:activity.catalog()) if(e.id.equals(label)) {label=e.label;break;}
                b.append(i==at[0]?"› ":"   ").append(i+1).append(". ").append(label).append('\n');
            }
            list.setText(b.toString());
        }; update.run();
        AlertDialog dialog=activity.dialog().setTitle("Move "+selected.label).setView(list)
            .setPositiveButton("Keep in draft",(d,w)->{prefs.favorites=new ArrayList<>(order);activity.settingsRender();}).setNegativeButton("Cancel",null).create();
        dialog.setOnKeyListener((d,key,event)->{
            if(key==KeyEvent.KEYCODE_BACK) return false;
            int delta=(key==KeyEvent.KEYCODE_DPAD_LEFT||key==KeyEvent.KEYCODE_DPAD_UP)?-1:(key==KeyEvent.KEYCODE_DPAD_RIGHT||key==KeyEvent.KEYCODE_DPAD_DOWN)?1:0;
            if(delta!=0) {if(event.getAction()==KeyEvent.ACTION_DOWN) {int next=Math.max(0,Math.min(order.size()-1,at[0]+delta));java.util.Collections.swap(order,at[0],next);at[0]=next;update.run();}return true;}
            if(key==KeyEvent.KEYCODE_DPAD_CENTER||key==KeyEvent.KEYCODE_ENTER) {if(event.getAction()==KeyEvent.ACTION_UP&&!event.isCanceled()) {prefs.favorites=new ArrayList<>(order);dialog.dismiss();activity.settingsRender();}return true;}return false;
        });dialog.show();
    }
    private void restore() {
        int scrollY=activity.settingsScroll(); String key=activity.settingsFocus();
        View selected=null; for(View v:controls) if(key.equals(v.getTag())) selected=v;
        if(selected==null&&!controls.isEmpty()) selected=controls.get(0);
        if(selected!=null) {selected.requestFocus();activity.focusAfterLayout(selected);}
        scroll.post(()->scroll.scrollTo(0,scrollY));
    }
    private static double luminance(int color) {
        double[] rgb={Color.red(color)/255.0,Color.green(color)/255.0,Color.blue(color)/255.0};
        for(int i=0;i<3;i++) rgb[i]=rgb[i]<=0.04045?rgb[i]/12.92:Math.pow((rgb[i]+0.055)/1.055,2.4);
        return rgb[0]*0.2126+rgb[1]*0.7152+rgb[2]*0.0722;
    }
    private static double contrast(int a,int b) { double x=luminance(a),y=luminance(b);return (Math.max(x,y)+0.05)/(Math.min(x,y)+0.05); }
}
