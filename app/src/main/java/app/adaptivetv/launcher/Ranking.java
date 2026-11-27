package app.adaptivetv.launcher;

/** Sliding windows: a recent event belongs to both windows and earns 3 points. */
public final class Ranking {
    public static final long DAY = 86_400_000L;
    private Ranking() {}

    public static int score(Iterable<Long> events, long now) {
        int score = 0;
        for (long at : events) {
            if (at > now || at < now - 30 * DAY) continue;
            score += at >= now - 7 * DAY ? 3 : 1;
        }
        return score;
    }
}

