package io.github.bentohub.weather;

import io.github.bentohub.views.IconView;

/** Model vremena za Beograd. Live podaci (Open-Meteo, HttpURLConnection) stižu u Fazi 2. */
public final class WeatherInfo {
    public static final String PLACE = "Beograd";
    public static final double LAT = 44.8040;
    public static final double LON = 20.4651;
    public static final String TIMEZONE = "Europe/Belgrade";

    public boolean live;
    public float tempC = Float.NaN;
    public float feelsC = Float.NaN;
    public int humidity = -1;
    public float windKmh = Float.NaN;
    public int wmoCode = -1;
    public String sunrise;

    public static WeatherInfo placeholder() {
        return new WeatherInfo();
    }

    public String tempText() {
        return Float.isNaN(tempC) ? "—" : Math.round(tempC) + "°";
    }

    public String condition() {
        if (!live) return "Čeka live podatke";
        return describe(wmoCode);
    }

    public static String describe(int code) {
        if (code == 0) return "Vedro";
        if (code <= 2) return "Delimično oblačno";
        if (code == 3) return "Oblačno";
        if (code <= 48) return "Magla";
        if (code <= 67) return "Kiša";
        if (code <= 77) return "Sneg";
        if (code <= 82) return "Pljuskovi";
        if (code <= 86) return "Snežni pljuskovi";
        return "Grmljavina";
    }

    public static int icon(int code) {
        if (code == 0) return IconView.SUN;
        if (code >= 0 && code <= 2) return IconView.PARTLY;
        return IconView.PARTLY;
    }
}
