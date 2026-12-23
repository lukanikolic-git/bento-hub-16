package io.github.bentohub.weather;

import io.github.bentohub.R;
import io.github.bentohub.util.Lang;

/** Short, human advice from the 24 h forecast, in the app language. */
public final class WeatherAdvice {
    private WeatherAdvice() { }

    public static String of(Forecast f) {
        if (f == null || !f.ok()) return "";
        int n = f.hours;
        // padavine u naredna 3 h (prvi sat sa >=50% i >0.1 mm)
        for (int i = 0; i < Math.min(n, 4); i++) {
            if (f.hPp[i] >= 50 && f.hMm[i] >= 0.1f) {
                boolean snow = isSnow(f.hCode[i]);
                String what = Lang.s(snow ? R.string.adv_snow : R.string.adv_rain);
                String tip = Lang.s(snow ? R.string.adv_dress_warm : R.string.adv_take_jacket);
                if (i == 0) return Lang.f(R.string.adv_precip_now, what, tip);
                int min = i * 60 - minuteNow();
                if (min < 10) min = 10;
                return Lang.f(R.string.adv_precip_in, what, min >= 90 ? Lang.f(R.string.n_h, min / 60) : Lang.f(R.string.n_min, min), tip);
            }
        }
        if (f.wind >= 40) return Lang.s(R.string.adv_wind);
        if (f.temp >= 30) return Lang.s(R.string.adv_heat);
        if (!Float.isNaN(f.tmin) && f.tmin <= 0 && isEvening()) return Lang.s(R.string.adv_frost);
        if (f.temp >= 12 && f.temp <= 26 && f.wind < 20 && dryNext(f, 3)) return Lang.s(R.string.adv_air_out);
        if (f.temp < 3) return Lang.s(R.string.adv_cold);
        if (dryNext(f, 6)) return Lang.s(R.string.adv_dry);
        return Lang.s(R.string.adv_changeable);
    }

    private static boolean isSnow(int code) {
        return (code >= 71 && code <= 77) || code == 85 || code == 86;
    }

    private static boolean dryNext(Forecast f, int h) {
        for (int i = 0; i < Math.min(h, f.hours); i++) if (f.hPp[i] >= 40 && f.hMm[i] >= 0.1f) return false;
        return true;
    }

    private static int minuteNow() {
        return io.github.bentohub.ui.TimeFmt.now().get(java.util.Calendar.MINUTE);
    }

    private static boolean isEvening() {
        int h = io.github.bentohub.ui.TimeFmt.now().get(java.util.Calendar.HOUR_OF_DAY);
        return h >= 16 || h < 6;
    }
}
