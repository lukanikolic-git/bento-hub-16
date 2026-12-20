package io.github.bentohub.data;

import android.os.SystemClock;

/** Stanje FOKUS tajmera (preživljava ponovno građenje UI-ja, npr. promenu noćnog režima). */
public final class FocusTimer {
    private static long duration = 25 * 60000L;
    private static long remainingPaused = duration;
    private static long endAt;
    private static boolean running;
    /** "SADA" zadatak vezan za blok (ide u Obsidian log). */
    public static String task;

    private FocusTimer() { }

    public static boolean isRunning() {
        return running;
    }

    public static void start() {
        if (running) return;
        if (remainingPaused <= 0) remainingPaused = duration;
        endAt = SystemClock.elapsedRealtime() + remainingPaused;
        running = true;
    }

    public static void pause() {
        if (!running) return;
        remainingPaused = remaining();
        running = false;
    }

    public static void reset() {
        running = false;
        remainingPaused = duration;
    }

    public static void setMinutes(int m) {
        duration = m * 60000L;
        reset();
    }

    public static int minutes() {
        return (int) (duration / 60000L);
    }

    public static long duration() {
        return duration;
    }

    public static long remaining() {
        return running ? Math.max(0, endAt - SystemClock.elapsedRealtime()) : remainingPaused;
    }

    public static float progress() {
        return 1f - remaining() / (float) duration;
    }

    /** true tačno jednom, kada tajmer stigne do nule. */
    public static boolean checkFinished() {
        if (running && remaining() == 0) {
            running = false;
            remainingPaused = 0;
            return true;
        }
        return false;
    }
}
