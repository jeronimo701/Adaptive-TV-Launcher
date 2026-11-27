package app.adaptivetv.launcher;

/** A horizontal intent must be deliberate; vertical scrolling and taps stay native. */
final class SwipeDirection {
    static final int NONE = 0, NEXT = 1, BACK = -1;
    private SwipeDirection() {}
    static int detect(float dx, float dy, float threshold) {
        if (Math.abs(dx) < threshold || Math.abs(dx) < Math.abs(dy) * 1.5f) return NONE;
        return dx < 0 ? NEXT : BACK;
    }
}
