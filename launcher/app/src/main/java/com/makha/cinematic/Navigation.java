package com.makha.cinematic;

/** Pure geometry: no wrap, no category change from a direction key. */
public final class Navigation {
    public static int next(int current,int count,int columns,int dx,int dy) {
        if(count<=0) return -1;
        current=Math.max(0,Math.min(count-1,current));
        if(dx!=0) {
            int candidate=current+dx;
            return candidate>=0 && candidate<count && candidate/columns==current/columns ? candidate : current;
        }
        if(dy>0 && current/columns < (count-1)/columns) return Math.min(count-1,current+columns);
        if(dy<0 && current>=columns) return current-columns;
        return current;
    }
    private Navigation() {}
}
