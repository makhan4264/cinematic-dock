package com.makha.cinematic;

import android.content.Context;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import java.util.List;

/** Empty/disabled/unavailable data collapses the entire row, including its heading. */
public final class ContinueWatchingRow extends LinearLayout {
    public ContinueWatchingRow(Context context,Preferences prefs,List<ContinueWatching.Item> items) {
        super(context); setOrientation(VERTICAL);
        if(!prefs.continueWatching||!ContinueWatching.supported()||items.isEmpty()) { setVisibility(View.GONE); return; }
        // Reserved rendering path. No source adapter or network request ships in V1.
        TextView heading=new TextView(context); heading.setText("Continue Watching"); heading.setTextColor(prefs.text); heading.setTextSize(18); addView(heading);
        HorizontalScrollView scroll=new HorizontalScrollView(context); LinearLayout cards=new LinearLayout(context);
        for(ContinueWatching.Item item:items.subList(0,Math.min(5,items.size()))) {
            LinearLayout card=new LinearLayout(context); card.setOrientation(VERTICAL);
            FocusTile title=new FocusTile(context,prefs,item.title+" · "+item.source,null,true);
            title.setOnClickListener(v->{if(item.resume!=null) try {context.startActivity(item.resume);} catch(RuntimeException ignored) {}});
            card.addView(title,new LayoutParams(220,80));
            ProgressBar progress=new ProgressBar(context,null,android.R.attr.progressBarStyleHorizontal); progress.setMax(1000); progress.setProgress((int)(item.progress*1000)); card.addView(progress);
            cards.addView(card);
        }
        scroll.addView(cards); addView(scroll);
    }
}
