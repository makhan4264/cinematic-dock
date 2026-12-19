package com.makha.cinematic;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.ComponentName;
import android.content.Intent;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import java.util.concurrent.atomic.AtomicReference;
import org.json.JSONObject;

/** Dependency-free instrumented behavioral tests for a disposable local emulator only. */
public final class LauncherSmokeInstrumentation extends Instrumentation {
    private int assertions;
    private MainActivity activity;
    @Override public void onCreate(Bundle arguments) { super.onCreate(arguments); start(); }
    private void check(boolean truth,String message) { assertions++;if(!truth) throw new AssertionError(message); }
    @Override public void onStart() {
        Bundle result=new Bundle();
        try {
            // Reset this test instance's own preferences, never any other app's data.
            getTargetContext().getSharedPreferences("cinematic",0).edit().clear().commit();
            activity=(MainActivity)startActivitySync(new Intent(Intent.ACTION_MAIN).setComponent(new ComponentName(getTargetContext(),MainActivity.class)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            waitForIdleSync();
            long deadline=System.currentTimeMillis()+12000;
            while(System.currentTimeMillis()<deadline) {
                AtomicReference<Integer> count=new AtomicReference<>(0);runOnMainSync(()->count.set(activity.catalog().size()));
                if(count.get()>0) break;android.os.SystemClock.sleep(100);
            }
            runOnMainSync(()->{
                check(!activity.catalog().isEmpty(),"Installed app discovery returned no launchable apps");
                check(!ContinueWatching.supported()&&ContinueWatching.items().isEmpty(),"Continue Watching must stay unavailable");
                Preferences p=new Preferences();p.motion="Reduced";p.duration=250;
                check(p.scale()==1f&&p.animationDuration()==80,"Reduced motion geometry/duration");
                Preferences copy=p.copy();copy.favorites.add("test");check(p.favorites.isEmpty(),"Draft must be detached");
                try{copy.categories.put("test","Games");}catch(Exception failure){throw new RuntimeException(failure);}
                check(!p.categories.has("test"),"Category draft must be deeply detached");
                JSONObject corrupt=new JSONObject();try{corrupt.put("duration",9999);corrupt.put("dockWidth",1);}catch(Exception e){throw new RuntimeException(e);}
                Preferences bounded=Preferences.fromJson(corrupt);check(bounded.duration==300&&bounded.dockWidth==45,"Unsafe preferences must be clamped");
                View all=find(activity.getWindow().getDecorView(),"All Apps");check(all!=null,"All Apps utility exists");all.requestFocus();
            });
            key(KeyEvent.KEYCODE_DPAD_CENTER);
            runOnMainSync(()->check(findText(activity.getWindow().getDecorView(),"All Apps")!=null,"Grid screen heading"));
            key(KeyEvent.KEYCODE_BACK);
            runOnMainSync(()->check(activity.getCurrentFocus()!=null&&"All Apps".contentEquals(activity.getCurrentFocus().getContentDescription()),"Back restores All Apps focus"));
            key(KeyEvent.KEYCODE_DPAD_UP);key(KeyEvent.KEYCODE_DPAD_CENTER);
            runOnMainSync(()->{
                check(activity.editing()!=null,"Settings opens a draft");activity.editing().duration=220;
                activity.settingsPreview();check(activity.committed().duration==150,"Preview must not save");
            });
            key(KeyEvent.KEYCODE_BACK);
            runOnMainSync(()->{activity.settingsCancel();check(activity.committed().duration==150,"Cancel must restore saved preferences");});
            runOnMainSync(()->{View settings=find(activity.getWindow().getDecorView(),"Settings");settings.performClick();activity.editing().duration=170;activity.settingsApply();check(Preferences.load(activity).duration==170,"Apply persists preferences");});
            // App launch and actual Back return, using a harmless test-only Activity.
            runOnMainSync(()->{
                AppCatalog.Entry target=null;for(AppCatalog.Entry e:activity.catalog()) if(e.label.equals("Launcher test target"))target=e;
                check(target!=null,"Fixture discovered");activity.startActivity(target.intent());
            });
            long launchDeadline=System.currentTimeMillis()+12000;boolean fixtureVisible=false;
            while(System.currentTimeMillis()<launchDeadline) {
                android.view.accessibility.AccessibilityNodeInfo node=getUiAutomation().getRootInActiveWindow();
                if(node!=null&&!node.findAccessibilityNodeInfosByText("App launch fixture").isEmpty()){fixtureVisible=true;break;}
                android.os.SystemClock.sleep(150);
            }
            check(fixtureVisible,"App activation opens fixture");
            key(KeyEvent.KEYCODE_BACK);runOnMainSync(()->check(!activity.isFinishing(),"Launcher survives app Back return"));
            result.putString("stream","PASS: "+assertions+" instrumented assertions\n");result.putInt("assertions",assertions);finish(Activity.RESULT_OK,result);
        } catch(Throwable failure) {
            result.putString("stream","FAIL: "+android.util.Log.getStackTraceString(failure));finish(Activity.RESULT_CANCELED,result);
        }
    }
    private void key(int code) { sendKeyDownUpSync(code);waitForIdleSync();android.os.SystemClock.sleep(60); }
    private static View find(View v,String label) {
        if(v.getContentDescription()!=null&&label.contentEquals(v.getContentDescription())) return v;
        if(v instanceof ViewGroup) for(int i=0;i<((ViewGroup)v).getChildCount();i++) {View child=find(((ViewGroup)v).getChildAt(i),label);if(child!=null)return child;}
        return null;
    }
    private static View findText(View v,String label) {
        if(v instanceof android.widget.TextView&&label.contentEquals(((android.widget.TextView)v).getText()))return v;
        if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++){View child=findText(((ViewGroup)v).getChildAt(i),label);if(child!=null)return child;}
        return null;
    }
}
