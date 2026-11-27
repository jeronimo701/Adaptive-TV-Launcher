package app.adaptivetv.launcher;

final class HomeAssistPolicy {
    static boolean launch(boolean enabled,java.util.Set<String> homes,String pkg,String window,long now,long previous){if(!enabled||pkg==null||window==null||now<previous||now-previous<3000)return false;String name=window.startsWith(".")?pkg+window:window;return homes.contains(pkg+"/"+name);}
}
