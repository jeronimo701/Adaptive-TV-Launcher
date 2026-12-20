package app.adaptivetv.launcher;

final class StartupPolicy {
    static final String TARGET = "localStartupTarget", HANDLED_BOOT = "localStartupHandledBoot";
    static final String APP = "app:", INPUT = "input:";

    private StartupPolicy() {}

    static boolean shouldLaunch(String target, int boot, int handled, boolean homeReady) {
        return homeReady && boot >= 0 && boot != handled && (is(target, APP) || is(target, INPUT));
    }

    static boolean is(String target, String kind) {
        return target != null && target.startsWith(kind) && target.length() > kind.length();
    }
}
