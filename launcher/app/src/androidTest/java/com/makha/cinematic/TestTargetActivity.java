package com.makha.cinematic;
import android.app.Activity;
import android.os.Bundle;
import android.widget.TextView;

/** A local emulator test fixture, never included in the launcher APK. */
public final class TestTargetActivity extends Activity {
    @Override public void onCreate(Bundle state) { super.onCreate(state); TextView t=new TextView(this);t.setText("App launch fixture");setContentView(t); }
}
