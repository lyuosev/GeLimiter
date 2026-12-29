package app.geelimiter;

/** A separate latch for each speed. All times are monotonic milliseconds. */
final class Threshold {
    private static final class Level {
        final int limit;
        long belowSince = -1;
        boolean armed = true;

        Level(int limit) { this.limit = limit; }

        boolean reached(int kmh, long time) {
            if (kmh <= limit - 3) {
                if (belowSince < 0) belowSince = time;
                if (time - belowSince >= 3000) armed = true;
            } else {
                belowSince = -1;
            }
            if (!armed || kmh < limit) return false;
            armed = false;
            return true;
        }
    }

    private Level[] levels = new Level[0];

    void configure(int[] limits) {
        // Retain the state of unchanged thresholds even if the order changed.
        Level[] next = new Level[limits.length];
        for (int i = 0; i < limits.length; i++) {
            for (Level level : levels) {
                if (level.limit == limits[i]) {
                    next[i] = level;
                    break;
                }
            }
            if (next[i] == null) next[i] = new Level(limits[i]);
        }
        levels = next;
    }

    int accept(int kmh, long time) {
        int highest = 0;
        // A single GPS update may cross several limits. Consume all, announce one.
        for (Level level : levels) {
            if (level.reached(kmh, time)) highest = Math.max(highest, level.limit);
        }
        return highest;
    }

    void lostFix() {
        for (Level level : levels) level.belowSince = -1;
    }
}
