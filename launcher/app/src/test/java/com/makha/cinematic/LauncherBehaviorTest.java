package com.makha.cinematic;

import static org.junit.Assert.*;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.ResolveInfo;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.GridView;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.LooperMode;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,qualifiers="w960dp-h540dp-land-television-xhdpi")
@LooperMode(LooperMode.Mode.PAUSED)
public class LauncherBehaviorTest {
    private ActivityController<MainActivity> controller;
    private MainActivity activity;
    @Before public void setup() throws Exception {
        RuntimeEnvironment.getApplication().getSharedPreferences("cinematic",0).edit().clear().commit();
        for(int i=0;i<15;i++) fixture("sample.app"+i,"App "+String.format("%02d",i));
        controller=Robolectric.buildActivity(MainActivity.class).setup();activity=controller.get();
        long deadline=System.currentTimeMillis()+12000;
        while(activity.catalog().size()!=15&&System.currentTimeMillis()<deadline) {Thread.sleep(20);idle();}
        assertEquals("All launcher activities must be discovered",15,activity.catalog().size());
        idle();
    }
    @After public void close() { if(controller!=null) controller.pause().stop().destroy(); }
    private void fixture(String pkg,String label) {
        fixture(pkg,label,null);
    }
    private void fixture(String pkg,String label,String permission) {
        ResolveInfo ri=new ResolveInfo();ri.nonLocalizedLabel=label;ri.activityInfo=new ActivityInfo();
        ri.activityInfo.packageName=pkg;ri.activityInfo.name=pkg+".Main";ri.activityInfo.exported=true;ri.activityInfo.enabled=true;
        ri.activityInfo.permission=permission;
        ri.activityInfo.applicationInfo=new ApplicationInfo();ri.activityInfo.applicationInfo.packageName=pkg;
        ri.activityInfo.applicationInfo.enabled=true;ri.activityInfo.applicationInfo.category=pkg.equals("sample.app0")?ApplicationInfo.CATEGORY_AUDIO:ApplicationInfo.CATEGORY_VIDEO;
        Shadows.shadowOf(RuntimeEnvironment.getApplication().getPackageManager()).addResolveInfoForIntent(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER),ri);
        Shadows.shadowOf(RuntimeEnvironment.getApplication().getPackageManager()).addResolveInfoForIntent(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),ri);
    }
    private void idle() {
        // Robolectric does not run a real WindowManager traversal for every setContentView.
        // Drive actual measure/layout and global-layout callbacks at the TV viewport size.
        for(int pass=0;pass<3;pass++) {
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(70));
            View decor=activity.getWindow().getDecorView();
            decor.measure(View.MeasureSpec.makeMeasureSpec(1920,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(1080,View.MeasureSpec.EXACTLY));
            decor.layout(0,0,1920,1080);decor.getViewTreeObserver().dispatchOnGlobalLayout();
        }
    }
    private View find(String label) {return find(activity.getWindow().getDecorView(),label);}
    private View find(View view,String label) {
        if(view.getContentDescription()!=null&&label.contentEquals(view.getContentDescription()))return view;
        if(view instanceof ViewGroup) for(int i=0;i<((ViewGroup)view).getChildCount();i++){View found=find(((ViewGroup)view).getChildAt(i),label);if(found!=null)return found;}
        return null;
    }
    private void key(int key) {activity.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,key));activity.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,key));idle();}
    private View currentFocus() { return activity.getWindow().getDecorView().findFocus(); }
    private void openSettings() { assertNotNull(find("Customize"));find("Customize").performClick();idle();assertNotNull(activity.editing()); }
    @Test public void appDiscoveryDeduplicatesTvAndMobileEntries() {
        assertEquals(15,activity.catalog().size());
        assertEquals("Streaming",activity.catalog().get(1).category);
        assertTrue(activity.catalog().get(0).intent().hasCategory(Intent.CATEGORY_LEANBACK_LAUNCHER));
        assertNotNull(find("All Apps"));
    }
    @Test public void protectedActivitiesAreExcludedAndSystemSettingsUsesPublicIntent() {
        fixture("protected.system.app","Protected settings","android.permission.MANAGE_USERS");
        assertEquals(15,AppCatalog.discover(activity).size());
        openSettings();find("Fire TV system settings").performClick();
        Intent intent=Shadows.shadowOf(activity).getNextStartedActivity();
        assertEquals(android.provider.Settings.ACTION_SETTINGS,intent.getAction());
        assertNull(intent.getComponent());
    }
    @Test public void initialDiscoveryDoesNotStealFocusToAllApps() {
        assertEquals("App 00",currentFocus().getContentDescription());
    }
    @Test public void twoSectionsAndEmptyToolsKeepFocusReachable() throws Exception {
        find("All Apps").requestFocus();key(KeyEvent.KEYCODE_DPAD_CENTER);key(KeyEvent.KEYCODE_DPAD_UP);
        assertEquals("Apps",currentFocus().getContentDescription());
        key(KeyEvent.KEYCODE_DPAD_RIGHT);assertEquals("Tools & Files",currentFocus().getContentDescription());key(KeyEvent.KEYCODE_DPAD_CENTER);
        assertEquals("Tools & Files",currentFocus().getContentDescription());
        key(KeyEvent.KEYCODE_DPAD_DOWN);assertNotNull(currentFocus());
        key(KeyEvent.KEYCODE_DPAD_LEFT);key(KeyEvent.KEYCODE_DPAD_CENTER);
        assertEquals("App 00",currentFocus().getContentDescription());
        assertNull(find("Streaming"));assertNull(find("Music"));assertNull(find("Games"));
    }
    @Test public void labelsAreDetachedAndAppearanceResetPreservesArrangement() throws Exception {
        openSettings();String id=activity.catalog().get(0).id;
        activity.editing().labels.put(id,"Short label");activity.editing().resetAppearance();
        assertEquals("Short label",activity.editing().labels.optString(id));assertFalse(activity.committed().labels.has(id));
        activity.settingsApply();idle();assertNotNull(find("Short label"));
        assertEquals("Short label",Preferences.load(activity).labels.optString(id));
    }
    @Test public void backFromAllAppsRestoresUtilityFocus() {
        find("All Apps").requestFocus();key(KeyEvent.KEYCODE_DPAD_CENTER);
        assertNull(find("Settings"));activity.onBackPressed();idle();
        assertEquals("All Apps",currentFocus().getContentDescription());
        key(KeyEvent.KEYCODE_DPAD_UP);assertEquals("Settings",currentFocus().getContentDescription());
        key(KeyEvent.KEYCODE_DPAD_DOWN);assertEquals("All Apps",currentFocus().getContentDescription());
    }
    @Test public void homeIntentReturnsFromAppsAndDiscardsUnappliedDraft() throws Exception {
        find("All Apps").performClick();idle();
        controller.newIntent(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME));idle();
        assertNotNull(find("All Apps"));assertNotNull(find("Settings"));
        openSettings();activity.editing().duration=290;
        activity.onBackPressed();idle();
        android.app.AlertDialog confirmation=org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
        assertTrue(confirmation.isShowing());
        controller.newIntent(new Intent().setComponent(new ComponentName(activity,MainActivity.class)));idle();
        assertFalse("Home must dismiss dialogs without committing the draft",confirmation.isShowing());
        assertNotNull(find("All Apps"));assertNull(activity.editing());
        assertEquals(150,Preferences.load(activity).duration);
        activity.onBackPressed();idle();assertFalse(activity.isFinishing());
    }
    @Test public void previewAndCancelNeverCommitDraft() throws Exception {
        openSettings();activity.editing().duration=290;activity.editing().categories.put("sample","Music");
        activity.settingsPreview();idle();assertEquals(150,activity.committed().duration);assertFalse(activity.committed().categories.has("sample"));
        activity.onBackPressed();activity.settingsCancel();idle();
        assertEquals(150,activity.committed().duration);assertFalse(Preferences.load(activity).categories.has("sample"));
    }
    @Test public void gridDpadMovesByColumnWithoutWrapping() {
        find("All Apps").requestFocus();key(KeyEvent.KEYCODE_DPAD_CENTER);
        assertEquals("App 00",currentFocus().getContentDescription());
        key(KeyEvent.KEYCODE_DPAD_RIGHT);assertEquals("App 01",currentFocus().getContentDescription());
        key(KeyEvent.KEYCODE_DPAD_DOWN);assertEquals("App 07",currentFocus().getContentDescription());
        for(int i=0;i<5;i++)key(KeyEvent.KEYCODE_DPAD_RIGHT);
        assertEquals("App 11",currentFocus().getContentDescription());
        key(KeyEvent.KEYCODE_DPAD_DOWN);assertEquals("App 14",currentFocus().getContentDescription());
        key(KeyEvent.KEYCODE_DPAD_UP);assertEquals("App 08",currentFocus().getContentDescription());
        activity.onBackPressed();idle();
        find("All Apps").requestFocus();key(KeyEvent.KEYCODE_DPAD_CENTER);
        assertEquals("App 08",currentFocus().getContentDescription());
    }
    @Test public void applySurvivesActivityRecreation() throws Exception {
        openSettings();activity.editing().duration=180;activity.editing().motion="Reduced";
        activity.editing().favorites.clear();activity.editing().favorites.add(activity.catalog().get(2).id);
        activity.editing().categories.put(activity.catalog().get(2).id,"Games");activity.settingsApply();idle();
        controller.recreate();activity=controller.get();idle();
        Preferences p=Preferences.load(activity);assertEquals(180,p.duration);assertEquals("Reduced",p.motion);
        assertEquals(1,p.favorites.size());assertEquals("Games",p.categories.optString(p.favorites.get(0)));
    }
    @Test public void emptyFavoritesPreserveAllAppsAndSettings() {
        openSettings();activity.editing().favorites.clear();activity.settingsApply();idle();
        assertNotNull(find("All Apps"));assertNotNull(find("Settings"));
        assertEquals("All Apps",currentFocus().getContentDescription());
    }
    @Test public void activationProducesOneLaunchForHeldSelect() {
        View app=find("App 00");assertNotNull(app);app.requestFocus();
        activity.dispatchKeyEvent(new KeyEvent(0,0,KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DPAD_CENTER,0));
        activity.dispatchKeyEvent(new KeyEvent(0,0,KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DPAD_CENTER,3));
        activity.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,KeyEvent.KEYCODE_DPAD_CENTER));idle();
        Intent launch=Shadows.shadowOf(activity).getNextStartedActivity();assertNotNull(launch);
        assertEquals(new ComponentName("sample.app0","sample.app0.Main"),launch.getComponent());
        assertNull(Shadows.shadowOf(activity).getNextStartedActivity());
    }
    @Test public void motionBoundsAndUnavailableHistory() throws Exception {
        JSONObject json=new JSONObject();json.put("duration",9999);json.put("dockWidth",0);json.put("motion","Reduced");
        Preferences p=Preferences.fromJson(json);assertEquals(300,p.duration);assertEquals(45,p.dockWidth);
        assertEquals(1f,p.scale(),0);assertEquals(80,p.animationDuration());
        p.continueWatching=true;ContinueWatchingRow row=new ContinueWatchingRow(activity,p,ContinueWatching.items());
        assertEquals(View.GONE,row.getVisibility());assertFalse(p.copy().continueWatching);
    }
    private void chooseAppMenu(String title) {
        android.app.AlertDialog dialog=org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
        android.widget.ListView list=dialog.getListView();
        for(int i=0;i<list.getAdapter().getCount();i++)if(title.equals(list.getAdapter().getItem(i).toString())) {
            list.performItemClick(null,i,list.getAdapter().getItemId(i));idle();return;
        }
        fail("Missing menu item: "+title);
    }
    @Test public void gridArrangementPlacesMultipleAppsAndBackSavesSession() {
        find("All Apps").performClick();idle();find("App 00").performLongClick();chooseAppMenu("Move in grid");
        key(KeyEvent.KEYCODE_DPAD_RIGHT);key(KeyEvent.KEYCODE_DPAD_CENTER);
        assertNotNull("Placing an app keeps the arrangement session open",activity.editing());
        key(KeyEvent.KEYCODE_DPAD_RIGHT);key(KeyEvent.KEYCODE_DPAD_CENTER);
        key(KeyEvent.KEYCODE_DPAD_RIGHT);key(KeyEvent.KEYCODE_DPAD_CENTER);
        assertTrue("Session stays detached until Back",Preferences.load(activity).gridOrder.isEmpty());
        activity.onBackPressed();idle();
        java.util.List<String> order=Preferences.load(activity).gridOrder;
        assertEquals(activity.catalog().get(1).id,order.get(0));assertEquals(activity.catalog().get(0).id,order.get(1));
        assertEquals(activity.catalog().get(3).id,order.get(2));assertEquals(activity.catalog().get(2).id,order.get(3));
        assertNull(activity.editing());assertNull(Shadows.shadowOf(activity).getNextStartedActivity());
    }
    @Test public void homeArrangementPlacesMultipleAppsAndBackSavesSession() {
        find("App 00").performLongClick();chooseAppMenu("Arrange Home apps");
        key(KeyEvent.KEYCODE_DPAD_RIGHT);key(KeyEvent.KEYCODE_DPAD_CENTER);
        assertNotNull(activity.editing());
        key(KeyEvent.KEYCODE_DPAD_RIGHT);key(KeyEvent.KEYCODE_DPAD_CENTER);
        key(KeyEvent.KEYCODE_DPAD_RIGHT);key(KeyEvent.KEYCODE_DPAD_CENTER);
        activity.onBackPressed();idle();
        java.util.List<String> order=Preferences.load(activity).favorites;
        assertEquals(activity.catalog().get(1).id,order.get(0));assertEquals(activity.catalog().get(0).id,order.get(1));
        assertEquals(activity.catalog().get(3).id,order.get(2));assertEquals(activity.catalog().get(2).id,order.get(3));
        assertNull(activity.editing());assertNull(Shadows.shadowOf(activity).getNextStartedActivity());assertNotNull(find("All Apps"));
    }
    @Test public void idleWallpaperDismissConsumesSelectAndPreservesSleep() {
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMinutes(3));idle();
        assertNotNull(find("Idle wallpaper"));
        assertEquals(0,activity.getWindow().getAttributes().flags&android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        key(KeyEvent.KEYCODE_DPAD_CENTER);
        assertNull(find("Idle wallpaper"));assertNull("Wake key must not launch the focused app",Shadows.shadowOf(activity).getNextStartedActivity());
        assertNotNull(find("All Apps"));assertEquals(View.VISIBLE,find("Settings").getParent() instanceof View?((View)find("Settings").getParent()).getVisibility():-1);
    }
    @Test public void idleWallpaperDoesNotCoverAppsOrArrangement() {
        find("All Apps").performClick();idle();
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMinutes(3));idle();assertNull(find("Idle wallpaper"));
        activity.onBackPressed();idle();find("App 00").performLongClick();chooseAppMenu("Arrange Home apps");
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMinutes(3));idle();assertNull(find("Idle wallpaper"));
    }
}
