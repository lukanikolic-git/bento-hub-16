package io.github.bentohub.weather;

import io.github.bentohub.R;
import io.github.bentohub.util.Lang;
import io.github.bentohub.views.IconView;

/**
 * Vreme preuzima BentoBridge (Open-Meteo, HTTPS na PC-u) za lokaciju podešenu na PC-u; ovde samo WMO kodovi ->
 * tekst i ikonica. Lokacija: WeatherStore.place()/hasLocation().
 */
public final class WeatherInfo {

    private WeatherInfo() { }

    public static String describe(int code) {
        if (code < 0) return Lang.s(R.string.wx_waiting);
        if (code == 0) return Lang.s(R.string.wx_clear);
        if (code <= 2) return Lang.s(R.string.wx_partly);
        if (code == 3) return Lang.s(R.string.wx_cloudy);
        if (code <= 48) return Lang.s(R.string.wx_fog);
        if (code <= 57) return Lang.s(R.string.wx_drizzle);
        if (code <= 67) return Lang.s(R.string.wx_rain);
        if (code <= 77) return Lang.s(R.string.wx_snow);
        if (code <= 82) return Lang.s(R.string.wx_showers);
        if (code <= 86) return Lang.s(R.string.wx_snow_showers);
        return Lang.s(R.string.wx_thunder);
    }

    public static int icon(int code, boolean day) {
        if (code == 0) return day ? IconView.SUN : IconView.MOON;
        if (code < 0 || code <= 2) return IconView.PARTLY;
        if (code == 3) return IconView.CLOUD;
        if (code <= 48) return IconView.FOG;
        if (code <= 67 || (code >= 80 && code <= 82)) return IconView.RAIN;
        if (code <= 77 || code == 85 || code == 86) return IconView.SNOW;
        return IconView.STORM;
    }

    public static String deg(float v) {
        return Float.isNaN(v) ? "—" : Math.round(v) + "°";
    }
}
