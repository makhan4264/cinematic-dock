package com.makha.cinematic;

import android.content.Intent;
import android.net.Uri;
import java.util.Collections;
import java.util.List;

/** Capability boundary: only opt-in, authorized source adapters may supply data. */
public final class ContinueWatching {
    public static final class Item {
        public final String id,title,source;
        public final Uri poster;
        public final float progress;
        public final Intent resume;
        public Item(String id,String title,String source,Uri poster,float progress,Intent resume) {
            this.id=id; this.title=title; this.source=source; this.poster=poster;
            this.progress=Math.max(0,Math.min(1,progress)); this.resume=resume;
        }
    }
    public interface Source {
        String name();
        boolean supported();
        // Called off the UI thread by a future integration host.
        List<Item> loadAuthorizedHistory() throws Exception;
    }
    public static boolean supported() { return false; }
    public static List<Item> items() { return Collections.emptyList(); }
    private ContinueWatching() {}
}
