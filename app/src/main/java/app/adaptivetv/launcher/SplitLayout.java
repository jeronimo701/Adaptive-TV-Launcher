package app.adaptivetv.launcher;

/** Deterministic navigation and proportions for the categories + horizontal apps layout. */
final class SplitLayout {
    static float categoryRatio(float configured,float phase){float base=Math.max(.20f,Math.min(.34f,configured));return base-.08f*Math.max(0,Math.min(1,phase));}
    static int right(boolean active,int selected,int count){return count==0?-1:active?Math.min(selected+1,count-1):0;}
    static int left(int selected){return selected-1;}
    private SplitLayout(){}
}
