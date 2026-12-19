package com.makha.cinematic;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.LruCache;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import java.io.IOException;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONException;
import org.json.JSONObject;

public final class MainActivity extends Activity {
    private static final int PICK_WALLPAPER=41;
    private static final String ALL_APPS="@all-apps";
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final LruCache<String,Drawable> icons=new LruCache<>(48);
    private final LruCache<String,Integer> iconColors=new LruCache<>(48);
    private final Map<String,Integer> gridFocus=new HashMap<>();
    private final Map<String,String> gridAppFocus=new HashMap<>();
    private final List<android.view.ViewTreeObserver.OnGlobalLayoutListener> layoutCallbacks=new ArrayList<>();
    private final List<AlertDialog> dialogs=new ArrayList<>();
    private Preferences saved,draft;
    private List<AppCatalog.Entry> apps=new ArrayList<>();
    private FrameLayout root;
    private WallpaperView wallpaperView;
    private Bitmap wallpaperBitmap;
    private Bitmap wallpaperGlass;
    private GlassDockDrawable dockGlass;
    private String loadedWallpaper=null;
    private int wallpaperGeneration;
    private String screen="home",homeFocus="",category=AppArrangement.APPS,settingsOrigin="home",settingsPage="Appearance";
    private String movingId="";
    private boolean arranging;
    private View ambientShade,ambientFocus;
    private int ambientWakeKey=KeyEvent.KEYCODE_UNKNOWN;
    private final Runnable ambientTimeout=this::onAmbientTimeout;
    private void onAmbientTimeout() {
        if(!visible||!screen.equals("home")||preview||arranging||draft!=null)return;
        if(!dialogs.isEmpty()){armAmbient();return;}
        enterAmbient();
    }
    private boolean preview=false,visible=false;
    private TextView clockText,dateText,weatherText;
    private final ExecutorService weatherWorker=Executors.newSingleThreadExecutor();
    private ChicagoWeather.Snapshot weather;
    private long weatherAttempt=-1800000L;
    private boolean weatherLoading;
    private boolean stacked() {return prefs().stackedHome&&!arranging;}
    private void refreshWeather() {
        if(!visible||!saved.chicagoWeather||weatherLoading||android.os.SystemClock.elapsedRealtime()-weatherAttempt<1800000L)return;
        weatherAttempt=android.os.SystemClock.elapsedRealtime();weatherLoading=true;
        weatherWorker.execute(()->{ChicagoWeather.Snapshot result=ChicagoWeather.fetch();handler.post(()->{weatherLoading=false;if(isDestroyed())return;if(result!=null)weather=result;if(visible)updateAtmosphere();});});
    }
    private void updateAtmosphere() {
        ChicagoWeather.Snapshot fresh=weather!=null&&System.currentTimeMillis()-weather.received<7200000L&&prefs().chicagoWeather?weather:null;
        if(weatherText!=null){weatherText.setVisibility(prefs().chicagoWeather?View.VISIBLE:View.GONE);weatherText.setText(fresh==null?"Chicago · Weather unavailable":fresh.label());}
        if(wallpaperView!=null)wallpaperView.atmosphere(ChicagoWeather.tint(fresh));
    }
    private GridView grid;
    private View settingsButton,allAppsTile;
    private final List<View> dockTiles=new ArrayList<>();
    private final List<View> categoryTiles=new ArrayList<>();
    private long lastLaunch;
    private String settingsFocus="";
    private int settingsScroll;
    private final Runnable clockTick=new Runnable() {
        @Override public void run() { updateClock(); updateAtmosphere(); refreshWeather(); if(visible) handler.postDelayed(this,60000-System.currentTimeMillis()%60000); }
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,WindowManager.LayoutParams.FLAG_FULLSCREEN);
        immersive(); saved=Preferences.load(this);
        if(state!=null) {
            homeFocus=state.getString("homeFocus",""); category=state.getString("category",AppArrangement.APPS);
            if(!Arrays.asList(AppArrangement.SECTIONS).contains(category))category=AppArrangement.APPS;
            movingId=state.getString("movingId","");
            arranging=state.getBoolean("arranging",!movingId.isEmpty());
            screen=state.getString("screen","home"); settingsOrigin=state.getString("settingsOrigin","home");
            settingsPage=state.getString("settingsPage","Appearance"); preview=state.getBoolean("preview",false);
            settingsFocus=state.getString("settingsFocus",""); settingsScroll=state.getInt("settingsScroll",0);
            try { if(state.containsKey("draft")) draft=Preferences.fromJson(new JSONObject(state.getString("draft"))); }
            catch(JSONException ignored) { screen="home"; preview=false;movingId=""; }
            if(draft==null){movingId="";arranging=false;}
            for(String c:AppArrangement.SECTIONS) { gridFocus.put(c,state.getInt("grid-"+c,0));gridAppFocus.put(c,state.getString("grid-app-"+c,"")); }
        }
        render(); refreshCatalog();
    }
    @Override protected void onStart() { super.onStart(); visible=true;handler.removeCallbacks(clockTick); clockTick.run(); refreshCatalog();armAmbient(); }
    @Override protected void onStop() { visible=false;handler.removeCallbacks(ambientTimeout);leaveAmbient(false);ambientWakeKey=KeyEvent.KEYCODE_UNKNOWN;handler.removeCallbacks(clockTick);super.onStop(); }
    @Override protected void onResume() { super.onResume(); immersive(); }
    @Override protected void onDestroy() {
        dismissDialogs();
        wallpaperGeneration++;worker.shutdownNow();weatherWorker.shutdownNow();handler.removeCallbacksAndMessages(null);icons.evictAll();iconColors.evictAll();cancelLayoutCallbacks();
        if(wallpaperView!=null)wallpaperView.image(null);wallpaperBitmap=null;wallpaperGlass=null;dockGlass=null;
        if(root!=null)root.removeAllViews();dockTiles.clear();categoryTiles.clear();
        super.onDestroy();
    }
    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent); setIntent(intent);
        dismissDialogs();
        if(arranging)commitArrangement();
        // Both Android HOME and Launcher Manager's explicit activity launch return
        // to the committed Home screen. Never apply an unfinished customization.
        draft=null;movingId="";arranging=false; preview=false; screen="home"; settingsPage="Appearance";
        settingsFocus=""; settingsScroll=0;
        render();refreshCatalog();
    }
    AlertDialog.Builder dialog() {
        return new AlertDialog.Builder(this) {
            @Override public AlertDialog create() {
                AlertDialog dialog=super.create();dialogs.add(dialog);
                dialog.setOnDismissListener(d->dialogs.remove(dialog));
                return dialog;
            }
        };
    }
    private void dismissDialogs() {
        for(AlertDialog dialog:new ArrayList<>(dialogs))dialog.dismiss();
        dialogs.clear();
    }
    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out); out.putString("homeFocus",homeFocus); out.putString("category",category);
        out.putString("movingId",movingId);
        out.putBoolean("arranging",arranging);
        out.putString("screen",screen); out.putString("settingsOrigin",settingsOrigin); out.putString("settingsPage",settingsPage);
        out.putBoolean("preview",preview); if(draft!=null) out.putString("draft",draft.toJson().toString());
        out.putString("settingsFocus",settingsFocus); out.putInt("settingsScroll",settingsScroll);
        for(String c:gridFocus.keySet()) out.putInt("grid-"+c,gridFocus.get(c));
        for(String c:gridAppFocus.keySet()) out.putString("grid-app-"+c,gridAppFocus.get(c));
    }
    private void immersive() { getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY); }
    private Preferences prefs() { return draft!=null?draft:saved; }
    private int dp(float v) { return Math.round(v*getResources().getDisplayMetrics().density); }
    private int screenWidth() { return getResources().getDisplayMetrics().widthPixels; }
    private int screenHeight() { return getResources().getDisplayMetrics().heightPixels; }
    private void refreshCatalog() {
        worker.execute(()->{
            List<AppCatalog.Entry> found;
            try { found=AppCatalog.discover(this); } catch(RuntimeException failure) { return; }
            handler.post(()->{
                if(isFinishing()||isDestroyed()) return;
                String before=signature(apps),after=signature(found);
                if(!before.equals(after)) { apps=found; icons.evictAll();iconColors.evictAll(); render(); }
            });
        });
    }
    private String signature(List<AppCatalog.Entry> entries) { StringBuilder b=new StringBuilder(); for(AppCatalog.Entry e:entries) b.append(e.id).append(e.label); return b.toString(); }
    private void render() {
        if(isFinishing()||isDestroyed()) return;
        leaveAmbient(false);handler.removeCallbacks(ambientTimeout);
        cancelLayoutCallbacks();
        dockGlass=null;
        root=new FrameLayout(this); root.setClipChildren(false); root.setBackgroundColor(Color.rgb(12,22,35));
        wallpaperView=new WallpaperView(this,prefs()); wallpaperView.image(wallpaperBitmap);
        root.addView(wallpaperView,new FrameLayout.LayoutParams(-1,-1)); setContentView(root);
        clockText=null; dateText=null; weatherText=null; grid=null; dockTiles.clear(); categoryTiles.clear();
        loadWallpaper();
        if(preview) { buildHome(); previewBar(); }
        else if(screen.equals("apps")) buildApps();
        else if(screen.equals("settings")) buildSettings();
        else buildHome();
        updateAtmosphere();refreshWeather();armAmbient();
    }
    private void armAmbient() {
        handler.removeCallbacks(ambientTimeout);
        if(visible&&saved.ambient&&screen.equals("home")&&!preview&&!arranging&&draft==null&&ambientShade==null)
            handler.postDelayed(ambientTimeout,saved.ambientMinutes*60000L);
    }
    private void enterAmbient() {
        if(ambientShade!=null||root==null||!visible||!screen.equals("home")||draft!=null||arranging||preview)return;
        ambientFocus=getCurrentFocus();
        for(int i=1;i<root.getChildCount();i++)root.getChildAt(i).setVisibility(View.INVISIBLE);
        ambientShade=new View(this);ambientShade.setBackgroundColor(Color.argb(saved.ambientDim*255/100,0,0,0));
        ambientShade.setContentDescription("Idle wallpaper");
        ambientShade.setOnTouchListener((v,event)->{leaveAmbient(true);return true;});
        root.addView(ambientShade,new FrameLayout.LayoutParams(-1,-1));
        // No KEEP_SCREEN_ON, wake lock, animation loop or system sleep modification.
    }
    private void leaveAmbient(boolean rearm) {
        if(ambientShade!=null&&root!=null) {
            root.removeView(ambientShade);ambientShade=null;
            for(int i=1;i<root.getChildCount();i++)root.getChildAt(i).setVisibility(View.VISIBLE);
            if(ambientFocus!=null&&ambientFocus.isAttachedToWindow())ambientFocus.requestFocus();ambientFocus=null;
        }
        if(rearm)armAmbient();
    }
    @Override public void onUserInteraction() {super.onUserInteraction();armAmbient();}
    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        int key=event.getKeyCode();
        if(ambientWakeKey==key&&key!=KeyEvent.KEYCODE_UNKNOWN) {
            if(event.getAction()==KeyEvent.ACTION_UP)ambientWakeKey=KeyEvent.KEYCODE_UNKNOWN;
            return true;
        }
        if(ambientShade!=null&&event.getAction()==KeyEvent.ACTION_DOWN) {
            leaveAmbient(true);
            if(key==KeyEvent.KEYCODE_BACK||key==KeyEvent.KEYCODE_MENU||key==KeyEvent.KEYCODE_ENTER||
                    key==KeyEvent.KEYCODE_DPAD_CENTER||key==KeyEvent.KEYCODE_DPAD_UP||key==KeyEvent.KEYCODE_DPAD_DOWN||
                    key==KeyEvent.KEYCODE_DPAD_LEFT||key==KeyEvent.KEYCODE_DPAD_RIGHT) {ambientWakeKey=key;return true;}
        }
        return super.dispatchKeyEvent(event);
    }
    private void afterLayout(Runnable action) {
        final FrameLayout owner=root;
        android.view.ViewTreeObserver.OnGlobalLayoutListener listener=new android.view.ViewTreeObserver.OnGlobalLayoutListener() {
            @Override public void onGlobalLayout() {
                if(root==owner&&!isDestroyed()&&(owner.getWidth()==0||owner.getHeight()==0))return;
                android.view.ViewTreeObserver observer=getWindow().getDecorView().getViewTreeObserver();
                if(observer.isAlive())observer.removeOnGlobalLayoutListener(this);layoutCallbacks.remove(this);
                if(root==owner) action.run();
            }
        };
        layoutCallbacks.add(listener);getWindow().getDecorView().getViewTreeObserver().addOnGlobalLayoutListener(listener);
    }
    private void cancelLayoutCallbacks() {
        android.view.ViewTreeObserver observer=getWindow().getDecorView().getViewTreeObserver();
        if(observer.isAlive())for(android.view.ViewTreeObserver.OnGlobalLayoutListener callback:layoutCallbacks)observer.removeOnGlobalLayoutListener(callback);
        layoutCallbacks.clear();
    }
    private void loadWallpaper() {
        final String uri=prefs().wallpaper;
        if(uri.equals(loadedWallpaper)&&wallpaperBitmap!=null) return;
        final int generation=++wallpaperGeneration;
        worker.execute(()->{
            Bitmap decoded=null; boolean fallback=false;
            try { decoded=decodeWallpaper(uri); }
            catch(IOException|RuntimeException e) { fallback=true; try { decoded=decodeWallpaper(""); } catch(IOException|RuntimeException ignored) {} }
            final Bitmap bitmap=decoded, glass=GlassTexture.wallpaper(decoded); final boolean usedFallback=fallback;
            handler.post(()->{
                if(isDestroyed()||generation!=wallpaperGeneration) return;
                wallpaperBitmap=bitmap;wallpaperGlass=glass; loadedWallpaper=uri; wallpaperView.image(bitmap);
                if(dockGlass!=null)dockGlass.image(glass);
                if(usedFallback&&visible) toast("Wallpaper unavailable. Showing Dusk Lake; choose another image in Settings.");
            });
        });
    }
    private InputStream imageStream(String uri) throws IOException {
        if(uri.isEmpty()) return getResources().openRawResource(R.raw.dusk_lake);
        InputStream in=getContentResolver().openInputStream(Uri.parse(uri)); if(in==null) throw new IOException("No image stream"); return in;
    }
    private Bitmap decodeWallpaper(String uri) throws IOException {
        BitmapFactory.Options options=new BitmapFactory.Options(); options.inJustDecodeBounds=true;
        try(InputStream in=imageStream(uri)) { BitmapFactory.decodeStream(in,null,options); }
        if(options.outWidth<=0||options.outHeight<=0) throw new IOException("Not a supported image");
        options.inSampleSize=1;
        while((long)options.outWidth*options.outHeight/(options.inSampleSize*(long)options.inSampleSize)>2300000L) options.inSampleSize*=2;
        options.inJustDecodeBounds=false; options.inPreferredConfig=Bitmap.Config.ARGB_8888;
        try(InputStream in=imageStream(uri)) { Bitmap result=BitmapFactory.decodeStream(in,null,options); if(result==null) throw new IOException("Image decode failed"); return result; }
    }
    private GradientDrawable panel(int color,int opacity,float radius) {
        GradientDrawable d=new GradientDrawable(); d.setColor((opacity*255/100<<24)|(color&0xffffff));
        d.setCornerRadius(dp(radius)); d.setStroke(dp(1),Color.argb(65,225,240,250)); return d;
    }
    private TextView text(String value,float size) {
        TextView v=new TextView(this); v.setText(value); v.setTextColor(prefs().text); v.setTextSize(size);
        v.setFontFeatureSettings("tnum"); v.setFocusable(false); return v;
    }
    private FocusTile action(String label,Runnable onClick) {
        FocusTile v=new FocusTile(this,prefs(),label,null,true); v.setOnClickListener(w->onClick.run()); return v;
    }
    private LinearLayout vertical() { LinearLayout l=new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setClipChildren(false); return l; }
    private LinearLayout horizontal() { LinearLayout l=new LinearLayout(this); l.setOrientation(LinearLayout.HORIZONTAL); l.setClipChildren(false); return l; }
    private void addAction(LinearLayout parent,String label,Runnable click) {
        FocusTile v=action(label,click); LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(54));
        lp.bottomMargin=dp(3); parent.addView(v,lp);
    }
    private void icon(FocusTile tile,AppCatalog.Entry app) {
        tile.setTag(app.id); Drawable cached=icons.get(app.id); if(cached!=null) {Integer color=iconColors.get(app.id);tile.icon(cached,color==null?0:color); return; }
        worker.execute(()->{
            Drawable loaded; try { loaded=app.icon(getPackageManager()); } catch(RuntimeException e) { return; }
            int extracted;try {extracted=AppIconColor.extract(loaded);}catch(RuntimeException e){extracted=0;}
            final int color=extracted;
            handler.post(()->{ if(isDestroyed()) return; icons.put(app.id,loaded);iconColors.put(app.id,color); if(app.id.equals(tile.getTag())&&tile.isAttachedToWindow()) tile.icon(loaded,color); });
        });
    }
    private List<AppCatalog.Entry> favorites() {
        List<AppCatalog.Entry> result=new ArrayList<>();
        if(prefs().favorites.isEmpty()) {
            // Empty stored list means deliberately empty; defaults apply only on the first run.
            boolean initialized=getSharedPreferences("cinematic",MODE_PRIVATE).contains("preferences")||draft!=null;
            if(!initialized) {
                for(String name:new String[]{"stremio","plex","kodi","netflix","smarttube","youtube","music"})
                    for(AppCatalog.Entry e:apps) if(e.component.getPackageName().toLowerCase(Locale.ROOT).contains(name)&&!result.contains(e)&&!prefs().hidden.contains(e.id)) result.add(e);
                for(AppCatalog.Entry e:apps) if(result.size()<6&&!result.contains(e)&&!prefs().hidden.contains(e.id)) result.add(e);
            }
        } else for(String id:prefs().favorites) for(AppCatalog.Entry e:apps) if(e.id.equals(id)&&!prefs().hidden.contains(id)) result.add(e);
        return result;
    }
    private void buildHome() {
        Preferences p=prefs();
        int marginX=screenWidth()/20,marginY=screenHeight()/20;
        LinearLayout clock=vertical();
        clockText=text("",46); clockText.setTypeface(Typeface.create("sans-serif-light",Typeface.NORMAL));
        dateText=text("",16);dateText.setAlpha(0.8f);clock.addView(clockText);clock.addView(dateText);
        FrameLayout.LayoutParams clp=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.START); clp.leftMargin=marginX; clp.topMargin=marginY;
        root.addView(clock,clp); updateClock();
        weatherText=text("",15);weatherText.setGravity(Gravity.END);
        FrameLayout.LayoutParams wlp=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.END);wlp.rightMargin=marginX;wlp.topMargin=marginY+dp(47);root.addView(weatherText,wlp);updateAtmosphere();
        FocusTile customize=action("Customize",()->{if(arranging)commitArrangement();openSettings();}).inlineUtility();settingsButton=customize;
        FocusTile settings=action("Settings",()->{if(arranging){commitArrangement();render();}openSystemSettings();}).inlineUtility();
        Drawable gear=getDrawable(R.drawable.ic_settings).mutate();gear.setTint(p.text);settings.icon(gear);
        LinearLayout utilities=horizontal();utilities.setGravity(Gravity.CENTER_VERTICAL);
        utilities.addView(customize,new LinearLayout.LayoutParams(dp(120),dp(44)));
        utilities.addView(settings,new LinearLayout.LayoutParams(dp(126),dp(44)));
        FrameLayout.LayoutParams slp=new FrameLayout.LayoutParams(-2,dp(44),Gravity.TOP|Gravity.END);slp.rightMargin=marginX;slp.topMargin=marginY;
        root.addView(utilities,slp);
        boolean stacked=stacked();
        int width=screenWidth()*(stacked?90:p.dockWidth)/100;
        int tileWidth=stacked?Math.min(dp(180*p.dockSize/100f),(width-dp(30))/Math.min(6,p.visibleApps+1)-dp(p.dockSpacing)):dp(100*p.dockSize/100f),tileHeight=stacked?Math.min(dp(110*p.dockSize/100f),Math.round(tileWidth*9f/16)):dp(88*p.dockSize/100f);
        int spacing=dp(p.dockSpacing);
        int capacity=Math.max(0,(width-dp(30))/(tileWidth+spacing)-1);
        List<AppCatalog.Entry> favorites=favorites(); int count=Math.min(favorites.size(),Math.min(p.visibleApps,capacity));
        int focusIndex=AppArrangement.ids(favorites).indexOf(homeFocus);
        int start=arranging?Math.max(0,focusIndex-count+1):0;
        LinearLayout dock=horizontal(); dock.setGravity(Gravity.CENTER); dock.setPadding(dp(14),dp(12),dp(14),dp(12));
        dock.setElevation(dp(6)); dock.setClipToPadding(false);
        int height=tileHeight+dp(24);
        // Top dock clears the clock. Middle/bottom remain within the TV safe area.
        int y=stacked?Math.max(marginY+dp(100),screenHeight()*40/100):p.dockAnchor==0?Math.max(marginY+dp(105),screenHeight()/4):p.dockAnchor==1?(screenHeight()-height)/2:screenHeight()-marginY-height-dp(18);
        y=Math.max(marginY,Math.min(screenHeight()-marginY-height,y+dp(p.dockOffset)));
        if(stacked){y=Math.min(y,screenHeight()-marginY-height-dp(145));TextView title=text("Favorites",19);FrameLayout.LayoutParams titleLp=new FrameLayout.LayoutParams(width,dp(28),Gravity.TOP|Gravity.CENTER_HORIZONTAL);titleLp.topMargin=y-dp(30);root.addView(title,titleLp);}
        dockGlass=new GlassDockDrawable(p,getResources().getDisplayMetrics().density,screenWidth(),screenHeight(),(screenWidth()-width)/2,y,wallpaperGlass);
        dock.setBackground(dockGlass);
        DockReflectionView reflection=new DockReflectionView(this,dock,p);
        FrameLayout.LayoutParams rlp=new FrameLayout.LayoutParams(width,Math.min(dp(38),screenHeight()-y-height),Gravity.TOP|Gravity.CENTER_HORIZONTAL);
        rlp.topMargin=y+height-dp(1);root.addView(reflection,rlp);
        FrameLayout.LayoutParams dlp=new FrameLayout.LayoutParams(width,height,Gravity.TOP|Gravity.CENTER_HORIZONTAL); dlp.topMargin=y; root.addView(dock,dlp);
        List<String> ids=new ArrayList<>();
        for(int i=0;i<count;i++) {
            AppCatalog.Entry e=favorites.get(i+start); FocusTile tile=new FocusTile(this,p,AppCatalog.label(e,p),null,false); icon(tile,e);
            if(stacked){tile.wide();worker.execute(()->{Drawable b=null;try{b=e.banner(getPackageManager());}catch(RuntimeException ignored){}final Drawable banner=b;handler.post(()->{if(tile.isAttachedToWindow())tile.banner(banner);});});}
            tile.arrangement(arranging,e.id.equals(movingId));
            tile.setOnClickListener(v->{if(arranging)selectArrangementApp(e.id);else launch(e);}); ids.add(e.id); dockTiles.add(tile);
            tile.setOnLongClickListener(v->{if(!arranging)showAppMenu(e,true);return true;});
        }
        FocusTile all=new FocusTile(this,p,arranging?"Done":"All Apps",null,false); all.setOnClickListener(v->{if(arranging){commitArrangement();render();return;}homeFocus=ALL_APPS;category=AppArrangement.APPS; screen="apps"; render(); });
        all.setOnLongClickListener(v->{if(!arranging)beginHomeArrangement("");return true;});
        ids.add(ALL_APPS); dockTiles.add(all); allAppsTile=all;
        for(int i=0;i<dockTiles.size();i++) {
            View tile=dockTiles.get(i); final String id=ids.get(i); final int index=i;
            ((FocusTile)tile).reflect(reflection::invalidate);
            tile.setOnFocusChangeListener((v,focused)->{ if(focused&&!(id.equals(ALL_APPS)&&apps.isEmpty())) homeFocus=id; });
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(tileWidth,tileHeight); lp.leftMargin=spacing/2; lp.rightMargin=spacing/2; dock.addView(tile,lp);
            tile.setOnKeyListener((v,key,event)->{
                if(event.getAction()!=KeyEvent.ACTION_DOWN) return false;
                if(key==KeyEvent.KEYCODE_MENU){if(event.getRepeatCount()==0&&!arranging){if(index<count)showAppMenu(favorites.get(index+start),true);else beginHomeArrangement("");}return true;}
                if(arranging&&index<count&&(key==KeyEvent.KEYCODE_DPAD_LEFT||key==KeyEvent.KEYCODE_DPAD_RIGHT)) {moveHomeSelection(id,key==KeyEvent.KEYCODE_DPAD_LEFT?-1:1);return true;}
                if(key==KeyEvent.KEYCODE_DPAD_UP) { settings.requestFocus(); return true; }
                if(key==KeyEvent.KEYCODE_DPAD_DOWN) {if(stacked&&!categoryTiles.isEmpty())categoryTiles.get(Math.max(0,Arrays.asList(AppArrangement.SECTIONS).indexOf(category))).requestFocus();return true;}
                if(key==KeyEvent.KEYCODE_DPAD_LEFT||key==KeyEvent.KEYCODE_DPAD_RIGHT) { int next=Math.max(0,Math.min(dockTiles.size()-1,index+(key==KeyEvent.KEYCODE_DPAD_LEFT?-1:1))); dockTiles.get(next).requestFocus(); return true; }
                return false;
            });
        }
        View[] top={customize,settings};
        for(int i=0;i<top.length;i++){final int at=i;top[i].setOnKeyListener((v,key,event)->{
            if(event.getAction()!=KeyEvent.ACTION_DOWN)return false;
            if(key==KeyEvent.KEYCODE_DPAD_DOWN){dockTiles.get(Math.max(0,ids.indexOf(homeFocus))).requestFocus();return true;}
            if(key==KeyEvent.KEYCODE_DPAD_LEFT||key==KeyEvent.KEYCODE_DPAD_RIGHT){top[Math.max(0,Math.min(1,at+(key==KeyEvent.KEYCODE_DPAD_LEFT?-1:1)))].requestFocus();return true;}
            return key==KeyEvent.KEYCODE_DPAD_UP;
        });}
        if(stacked){
            LinearLayout page=vertical();int galleryTop=y+height+dp(16);
            FrameLayout.LayoutParams glp=new FrameLayout.LayoutParams(width,Math.max(dp(80),screenHeight()-marginY-galleryTop),Gravity.TOP|Gravity.CENTER_HORIZONTAL);glp.topMargin=galleryTop;root.addView(page,glp);
            TextView galleryTitle=text("All Apps",19);page.addView(galleryTitle,new LinearLayout.LayoutParams(-1,dp(25)));
            populateApps(page,true);
        }
        int selected=ids.indexOf(homeFocus); View initial=dockTiles.get(selected<0?0:selected); initial.requestFocus();afterLayout(initial::requestFocus);
    }
    private void updateClock() {
        if(clockText==null) return; Preferences p=prefs(); Date now=new Date();
        clockText.setVisibility(p.clock?View.VISIBLE:View.GONE); dateText.setVisibility(p.date?View.VISIBLE:View.GONE);
        clockText.setText(new SimpleDateFormat(p.twentyFourHour?"HH:mm":"h:mm",Locale.getDefault()).format(now));
        dateText.setText(new SimpleDateFormat("EEEE, MMMM d",Locale.getDefault()).format(now));
    }
    private void launch(AppCatalog.Entry app) {
        long now=android.os.SystemClock.elapsedRealtime(); if(now-lastLaunch<700) return; lastLaunch=now;
        try { startActivity(app.intent()); }
        catch(ActivityNotFoundException|SecurityException e) { android.util.Log.w("CinematicDock","Cannot launch "+app.id,e);toast("This app cannot be opened. It may be restricted or no longer installed."); refreshCatalog(); }
    }
    void openSystemSettings() {
        try {startActivity(new Intent(Settings.ACTION_SETTINGS));}
        catch(ActivityNotFoundException|SecurityException e) {android.util.Log.w("CinematicDock","System settings unavailable",e);toast("Fire TV system settings are unavailable through the standard settings shortcut.");}
    }
    private LinearLayout sheet(String title) {return sheet(title,190);}
    private LinearLayout sheet(String title,int darkness) {
        View scrim=new View(this); scrim.setBackgroundColor(Color.argb(darkness,5,12,22)); root.addView(scrim,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout page=vertical(); page.setPadding(dp(12),dp(8),dp(12),dp(8));
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(screenWidth()*90/100,screenHeight()*90/100,Gravity.CENTER); root.addView(page,lp);
        TextView heading=text(title,28); heading.setTypeface(Typeface.create("sans-serif-light",Typeface.NORMAL));
        page.addView(heading,new LinearLayout.LayoutParams(-1,dp(48))); return page;
    }
    private List<AppCatalog.Entry> filteredApps() {
        return AppArrangement.entries(apps,prefs(),category);
    }
    private void buildApps() {
        LinearLayout page=sheet(arranging?"All Apps · Arrange":"All Apps",145);
        populateApps(page,false);
    }
    private void populateApps(LinearLayout page,boolean embedded) {
        LinearLayout categories=horizontal();
        page.addView(categories,new LinearLayout.LayoutParams(-1,dp(48)));
        for(String c:AppArrangement.SECTIONS) {
            final int categoryIndex=categoryTiles.size();
            FocusTile tile=action(c,()->{if(!movingId.isEmpty())return;category=c;render();if(embedded&&!categoryTiles.isEmpty())afterLayout(()->categoryTiles.get(Math.max(0,Arrays.asList(AppArrangement.SECTIONS).indexOf(category))).requestFocus());}).navigation(c.equals(category));
            categories.addView(tile,new LinearLayout.LayoutParams(dp(c.equals(AppArrangement.APPS)?100:170),dp(44))); categoryTiles.add(tile);
            tile.setOnKeyListener((v,key,event)->{
                if(event.getAction()!=KeyEvent.ACTION_DOWN)return false;
                if(key==KeyEvent.KEYCODE_DPAD_DOWN) {if(grid!=null&&grid.getCount()>0)focusGrid(gridFocus.getOrDefault(category,0));return true;}
                if(key==KeyEvent.KEYCODE_DPAD_UP){if(embedded&&!dockTiles.isEmpty())dockTiles.get(0).requestFocus();return true;}
                if(key==KeyEvent.KEYCODE_DPAD_LEFT||key==KeyEvent.KEYCODE_DPAD_RIGHT) {
                    int next=Math.max(0,Math.min(categoryTiles.size()-1,categoryIndex+(key==KeyEvent.KEYCODE_DPAD_LEFT?-1:1)));
                    categoryTiles.get(next).requestFocus();return true;
                }
                return false;
            });
        }
        List<AppCatalog.Entry> entries=filteredApps();
        if(entries.isEmpty()) {
            TextView empty=text(apps.isEmpty()?"Discovering installed apps…":"No apps here. Hidden apps are available in Customize.",20);
            empty.setPadding(dp(16),dp(32),dp(16),dp(20)); page.addView(empty);
            View initial=categoryTiles.get(Math.max(0,Arrays.asList(AppArrangement.SECTIONS).indexOf(category)));
            if(!embedded){initial.requestFocus();afterLayout(initial::requestFocus);}return;
        }
        int available=screenHeight()*90/100-dp(16+48+48+20);
        int rows=Math.max(2,(available+dp(12))/dp(110));
        final int cellHeight=embedded?dp(88):Math.max(dp(86),(available-dp(12)*(rows-1))/rows);
        grid=new GridView(this); grid.setNumColumns(prefs().gridColumns); grid.setVerticalSpacing(dp(12)); grid.setHorizontalSpacing(dp(12));
        // Focus belongs to a visible tile, never to the grid's transparent selector.
        grid.setFocusable(false);grid.setFocusableInTouchMode(false);
        grid.setPadding(dp(8),dp(8),dp(8),dp(12)); grid.setClipToPadding(false); grid.setClipChildren(false);
        grid.setSelector(android.R.color.transparent); grid.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH); grid.setAdapter(new BaseAdapter() {
            @Override public int getCount() { return entries.size(); }
            @Override public Object getItem(int pos) { return entries.get(pos); }
            @Override public long getItemId(int pos) { return entries.get(pos).id.hashCode(); }
            @Override public View getView(int pos,View recycled,ViewGroup parent) {
                AppCatalog.Entry e=entries.get(pos);
                FocusTile tile=recycled instanceof FocusTile?(FocusTile)recycled:new FocusTile(MainActivity.this,prefs(),e.label,null,false);
                tile.bind(AppCatalog.label(e,prefs())); icon(tile,e);
                tile.arrangement(arranging,e.id.equals(movingId));
                tile.setLayoutParams(new android.widget.AbsListView.LayoutParams(-1,cellHeight));
                tile.setOnClickListener(v->{if(arranging)selectArrangementApp(e.id);else launch(e);});
                tile.setOnLongClickListener(v->{if(!arranging)showAppMenu(e,false);return true;});
                tile.setOnFocusChangeListener((v,focused)->{ if(focused) { gridFocus.put(category,pos);gridAppFocus.put(category,e.id); } });
                tile.setOnKeyListener((v,key,event)->{
                    if(event.getAction()!=KeyEvent.ACTION_DOWN) return false;
                    if(key==KeyEvent.KEYCODE_MENU){if(event.getRepeatCount()==0&&!arranging)showAppMenu(e,false);return true;}
                    int dx=key==KeyEvent.KEYCODE_DPAD_LEFT?-1:key==KeyEvent.KEYCODE_DPAD_RIGHT?1:0;
                    int dy=key==KeyEvent.KEYCODE_DPAD_UP?-1:key==KeyEvent.KEYCODE_DPAD_DOWN?1:0;
                    if(dx==0&&dy==0) return false;
                    if(!movingId.isEmpty()) {
                        int source=-1;for(int i=0;i<entries.size();i++)if(entries.get(i).id.equals(movingId)){source=i;break;}
                        if(source<0){movingId="";render();return true;}
                        int target=Navigation.next(source,entries.size(),prefs().gridColumns,dx,dy);
                        if(target!=source){AppCatalog.Entry moved=entries.remove(source);entries.add(target,moved);draft.gridOrder=AppArrangement.merge(AppArrangement.ids(entries),draft.gridOrder);gridFocus.put(category,target);gridAppFocus.put(category,movingId);((BaseAdapter)grid.getAdapter()).notifyDataSetChanged();afterLayout(()->focusGrid(target));}
                        return true;
                    }
                    if(dy<0&&pos<prefs().gridColumns) { categoryTiles.get(Math.max(0,Arrays.asList(AppArrangement.SECTIONS).indexOf(category))).requestFocus(); return true; }
                    int target=Navigation.next(pos,entries.size(),prefs().gridColumns,dx,dy); if(target!=pos) focusGrid(target); return true;
                });
                return tile;
            }
        });
        page.addView(grid,new LinearLayout.LayoutParams(-1,0,1));
        int restore=Math.min(entries.size()-1,gridFocus.getOrDefault(category,0));
        for(int i=0;i<entries.size();i++) if(entries.get(i).id.equals(gridAppFocus.get(category))) {restore=i;break;}
        final int position=restore;grid.setSelection(position);if(!embedded)afterLayout(()->focusGrid(position));
    }
    private void focusGrid(int index) {
        if(grid==null||grid.getCount()==0) return;
        final GridView target=grid; final int position=Math.max(0,Math.min(grid.getCount()-1,index));
        gridFocus.put(category,position);
        gridAppFocus.put(category,((AppCatalog.Entry)target.getAdapter().getItem(position)).id);
        View child=target.getChildAt(position-target.getFirstVisiblePosition());
        if(child!=null) { child.requestFocus(); target.requestChildRectangleOnScreen(child,new android.graphics.Rect(0,0,child.getWidth(),child.getHeight()),true); }
        else { target.setSelection(position);afterLayout(()->{ if(grid!=target) return; View v=target.getChildAt(position-target.getFirstVisiblePosition()); if(v!=null) v.requestFocus(); }); }
    }
    private Preferences arrangementCopy() {
        Preferences p=saved.copy();
        if(!getSharedPreferences("cinematic",MODE_PRIVATE).contains("preferences"))p.favorites=AppArrangement.ids(favorites());
        return p;
    }
    private void saveArrangement(Preferences p,String message) {
        saved=p;saved.save(this);render();toast(message);
    }
    private void showAppMenu(AppCatalog.Entry app,boolean fromHome) {
        if(draft!=null){toast("Apply or cancel your current draft before arranging apps");return;}
        boolean pinned=AppArrangement.ids(favorites()).contains(app.id);
        List<String> titles=new ArrayList<>();List<Runnable> actions=new ArrayList<>();
        if(!fromHome) {
            titles.add("Move in grid");actions.add(()->{
                draft=arrangementCopy();arranging=true;movingId=app.id;screen="apps";gridAppFocus.put(category,app.id);render();
            });
            titles.add("Move to front of "+category);actions.add(()->{
                Preferences p=arrangementCopy();List<String> order=AppArrangement.ids(AppArrangement.entries(apps,p,category));
                order.remove(app.id);order.add(0,app.id);p.gridOrder=AppArrangement.merge(order,p.gridOrder);
                gridAppFocus.put(category,app.id);saveArrangement(p,"Moved to front");
            });
        }
        titles.add(pinned?"Remove from Home":"Add to Home");actions.add(()->{
            Preferences p=arrangementCopy();if(pinned)p.favorites.remove(app.id);else{p.favorites.remove(app.id);p.favorites.add(0,app.id);p.hidden.remove(app.id);}
            saveArrangement(p,pinned?"Removed from Home":"Added to Home");
        });
        if(pinned) {
            titles.add("Arrange Home apps");actions.add(()->beginHomeArrangement(app.id));
            titles.add("Move to front of Home");actions.add(()->{
                Preferences p=arrangementCopy();p.favorites.remove(app.id);p.favorites.add(0,app.id);homeFocus=app.id;saveArrangement(p,"Moved to front of Home");
            });
        }
        String destination=AppArrangement.section(app,saved).equals(AppArrangement.APPS)?AppArrangement.TOOLS:AppArrangement.APPS;
        titles.add("Move to "+destination);actions.add(()->{
            Preferences p=arrangementCopy();try{p.sections.put(app.id,destination);}catch(JSONException e){throw new IllegalStateException(e);}
            saveArrangement(p,"Moved to "+destination);
        });
        titles.add("Hide app");actions.add(()->dialog().setTitle("Hide "+AppCatalog.label(app,saved)+"?")
            .setMessage("Hide this app from the grid and Home. You can show it again in Customize → Apps. It stays installed.")
            .setPositiveButton("Hide",(d,w)->{Preferences p=arrangementCopy();if(!p.hidden.contains(app.id))p.hidden.add(app.id);saveArrangement(p,"App hidden");})
            .setNegativeButton("Cancel",null).show());
        dialog().setTitle(AppCatalog.label(app,saved)).setItems(titles.toArray(new String[0]),(d,which)->actions.get(which).run())
            .setNegativeButton("Cancel",null).show();
    }
    private void beginHomeArrangement(String id) {
        if(draft!=null)return;
        draft=arrangementCopy();arranging=true;movingId=id;screen="home";
        List<String> ids=AppArrangement.ids(favorites());homeFocus=ids.contains(id)?id:ids.isEmpty()?ALL_APPS:ids.get(0);render();
    }
    private void selectArrangementApp(String id) {
        if(!arranging||draft==null)return;
        movingId=movingId.isEmpty()?id:"";render();
    }
    private void moveHomeSelection(String id,int delta) {
        List<String> order=AppArrangement.ids(favorites());int source=order.indexOf(movingId.isEmpty()?id:movingId);
        if(source<0)return;
        int target=Math.max(0,Math.min(order.size()-1,source+delta));
        if(movingId.isEmpty()) {
            if(delta>0&&source==order.size()-1){allAppsTile.requestFocus();return;}
            homeFocus=order.get(target);
        } else {
            String moved=order.remove(source);order.add(target,moved);draft.favorites=AppArrangement.merge(order,draft.favorites);homeFocus=movingId;
        }
        render();
    }
    private void commitArrangement() {
        if(arranging&&draft!=null){saved=draft.copy();saved.save(this);}
        arranging=false;movingId="";draft=null;
    }
    private void openSettings() {
        if(draft==null) {
            List<AppCatalog.Entry> initial=favorites(); draft=saved.copy();
            if(!getSharedPreferences("cinematic",MODE_PRIVATE).contains("preferences")) { draft.favorites.clear(); for(AppCatalog.Entry e:initial) draft.favorites.add(e.id); }
        }
        settingsOrigin=screen.equals("apps")?"apps":"home"; screen="settings"; settingsPage="Appearance"; settingsScroll=0; settingsFocus=""; render();
    }
    private void applyDraft() {
        if(draft==null) return;
        if(!draft.wallpaper.isEmpty()&&!draft.wallpaper.equals(saved.wallpaper)) {
            try { getContentResolver().takePersistableUriPermission(Uri.parse(draft.wallpaper),Intent.FLAG_GRANT_READ_URI_PERMISSION); }
            catch(SecurityException e) { toast("This image provider does not grant lasting access. Choose a local document image."); return; }
        }
        saved=draft.copy(); saved.save(this); draft=null; preview=false; screen=settingsOrigin; render(); toast("Preferences applied");
    }
    private void cancelDraft() { draft=null; preview=false; screen=settingsOrigin; render(); if(screen.equals("home")&&settingsButton!=null) afterLayout(()->settingsButton.requestFocus()); }
    private void previewBar() {
        LinearLayout actions=horizontal(); actions.setBackground(panel(Color.BLACK,95,12));
        for(String name:new String[]{"Apply","Edit","Cancel"}) {
            FocusTile b=action(name,()->{if(name.equals("Apply")) applyDraft(); else if(name.equals("Cancel")) cancelDraft(); else {preview=false;screen="settings";render();}});
            actions.addView(b,new LinearLayout.LayoutParams(dp(115),dp(52)));
        }
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-2,dp(56),Gravity.TOP|Gravity.CENTER_HORIZONTAL); lp.topMargin=screenHeight()/20; root.addView(actions,lp);
        actions.getChildAt(1).requestFocus();
        afterLayout(()->actions.getChildAt(1).requestFocus());
        // Preview controls are reachable with Up from any dock tile and Down restores the dock.
        for(View tile:dockTiles) tile.setNextFocusUpId(actions.getChildAt(1).getId());
        for(View tile:dockTiles) tile.setOnKeyListener((v,key,event)->{if(event.getAction()==KeyEvent.ACTION_DOWN&&key==KeyEvent.KEYCODE_DPAD_UP){actions.getChildAt(1).requestFocus();return true;}return false;});
    }
    @Override public void onBackPressed() {
        if(ambientShade!=null){leaveAmbient(true);return;}
        if(arranging){commitArrangement();render();toast("App order saved");return;}
        if(preview) { preview=false;screen="settings";render(); }
        else if(screen.equals("settings")&&!settingsPage.equals("Appearance")) { settingsPage="Appearance";settingsScroll=0;settingsFocus="";render(); }
        else if(screen.equals("settings")) {
            dialog().setTitle("Leave customization?").setMessage("Apply your draft, discard it, or keep editing.")
                .setPositiveButton("Apply",(d,w)->applyDraft()).setNegativeButton("Discard",(d,w)->cancelDraft()).setNeutralButton("Keep editing",null).show();
        } else if(screen.equals("apps")) { screen="home";homeFocus=ALL_APPS;render(); }
        // A launcher is the root destination. Back at Home must not finish it
        // and reveal the previous launcher or create a Home relaunch loop.
    }
    private void toast(String message) { Toast.makeText(this,message,Toast.LENGTH_LONG).show(); }

    // Settings controls and app arrangement editor follow below.
    private void buildSettings() {
        if(draft==null) draft=saved.copy();
        SettingsPanel.build(this);
    }

    /** Settings is split out to keep rendering and editing responsibilities easy to inspect. */
    Preferences editing() { return draft; }
    Preferences committed() { return saved; }
    List<AppCatalog.Entry> catalog() { return apps; }
    void settingsRender() { render(); }
    void settingsPage(String name) { settingsPage=name; settingsScroll=0;settingsFocus="";render(); }
    String settingsPage() { return settingsPage; }
    void settingsPreview() { preview=true;render(); }
    void settingsApply() { applyDraft(); }
    void settingsCancel() { cancelDraft(); }
    void settingsArrangeHome() {
        if(draft==null)return;
        if(draft.toJson().toString().equals(saved.toJson().toString())) {draft=null;beginHomeArrangement("");return;}
        dialog().setTitle("Arrange Home apps?").setMessage("Save or discard your customization draft first.")
            .setPositiveButton("Apply and arrange",(d,w)->{applyDraft();if(draft==null)beginHomeArrangement("");})
            .setNegativeButton("Discard and arrange",(d,w)->{cancelDraft();beginHomeArrangement("");})
            .setNeutralButton("Keep editing",null).show();
    }
    LinearLayout settingsSheet(String title) { return sheet(title); }
    FocusTile settingsAction(String label,Runnable click) { return action(label,click); }
    TextView settingsText(String value,float size) { return text(value,size); }
    int pixels(float value) { return dp(value); }
    String settingsFocus() { return settingsFocus; }
    void rememberSettingsFocus(String key) { settingsFocus=key; }
    int settingsScroll() { return settingsScroll; }
    void rememberSettingsScroll(int value) { settingsScroll=value; }
    void focusAfterLayout(View view) { afterLayout(view::requestFocus); }
    void chooseWallpaper() {
        try { startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION),PICK_WALLPAPER); }
        catch(ActivityNotFoundException e) { toast("No document picker is installed. Dusk Lake is available; importing wallpapers needs a document provider."); }
    }
    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if(request==PICK_WALLPAPER&&result==RESULT_OK&&data!=null&&data.getData()!=null&&draft!=null) { draft.wallpaper=data.getData().toString(); render(); }
    }
}
