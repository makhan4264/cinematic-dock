package com.makha.cinematic;

public final class NavigationTest {
    private static int assertions;
    private static void equal(int actual,int expected) {
        assertions++; if(actual!=expected) throw new AssertionError("Expected "+expected+", got "+actual);
    }
    public static void main(String[] args) {
        equal(Navigation.next(0,0,6,1,0),-1);
        equal(Navigation.next(5,13,6,1,0),5); // right edge must not wrap
        equal(Navigation.next(6,13,6,-1,0),6); // left edge must not wrap
        equal(Navigation.next(11,13,6,0,1),12); // incomplete final row
        equal(Navigation.next(12,13,6,0,1),12);
        equal(Navigation.next(12,13,6,0,-1),6);
        for(int columns=4;columns<=7;columns++) for(int count=1;count<=150;count++) for(int i=0;i<count;i++) {
            for(int[] direction:new int[][]{{-1,0},{1,0},{0,-1},{0,1}}) {
                int next=Navigation.next(i,count,columns,direction[0],direction[1]);
                if(next<0||next>=count) throw new AssertionError("Focus escaped grid");
                assertions++;
                if(direction[0]!=0) equal(next/columns,i/columns);
            }
        }
        System.out.println("PASS: "+assertions+" navigation assertions");
    }
}
