package io.github.bentohub.data;

import java.util.Calendar;

import io.github.bentohub.ui.TimeFmt;

/** Obsidian dnevna beleška (sinhronizacija preko PC Bridge-a stiže u kasnijoj fazi). */
public final class DailyNote {
    private DailyNote() { }

    public static String fileName(Calendar c) {
        return TimeFmt.isoDate(c) + ".md";
    }
}
