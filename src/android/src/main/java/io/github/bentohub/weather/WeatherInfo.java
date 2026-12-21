package io.github.bentohub.weather;

import io.github.bentohub.views.IconView;

/** Vreme za Beograd: preuzima BentoBridge (Open-Meteo, HTTPS na PC-u), ovde samo WMO kodovi -> tekst i ikonica. */
public final class WeatherInfo {
    public static final String PLACE = "Beograd";
    public static final double LAT = 44.8040;
    public static final double LON = 20.4651;

    private WeatherInfo() { }

    public static String describe(int code) {
        if (code < 0) return "Čeka podatke";
        if (code == 0) return "Vedro";
        if (code <= 2) return "Delimično oblačno";
        if (code == 3) return "Oblačno";
        if (code <= 48) return "Magla";
        if (code <= 57) return "Rosulja";
        if (code <= 67) return "Kiša";
        if (code <= 77) return "Sneg";
        if (code <= 82) return "Pljuskovi";
        if (code <= 86) return "Snežni pljuskovi";
        return "Grmljavina";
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
