package io.github.bentohub.weather;

import org.json.JSONArray;
import org.json.JSONObject;

/** Nepromenljiva prognoza (isti JSON oblik sa PC-a i iz direktnog Open-Meteo poziva). */
public final class Forecast {
    public final float temp, feels, wind, tmax, tmin;
    public final int humidity, code;
    public final boolean isDay;
    public final String sunrise, sunset, src;
    public final long updated;
    public final int hours;
    public final String[] hLabel = new String[24];
    public final float[] hTemp = new float[24], hPp = new float[24], hMm = new float[24];
    public final int[] hCode = new int[24];
    public final String json;

    public Forecast(JSONObject w, String source) {
        json = w.toString();
        temp = (float) w.optDouble("temp", Double.NaN);
        feels = (float) w.optDouble("feels", Double.NaN);
        wind = (float) w.optDouble("wind", Double.NaN);
        humidity = w.optInt("humidity", -1);
        code = w.optInt("code", -1);
        isDay = w.optInt("is_day", 1) == 1;
        sunrise = w.optString("sunrise", "");
        sunset = w.optString("sunset", "");
        updated = w.optLong("updated", 0);
        src = source != null ? source : w.optString("src", "PC");
        JSONArray days = w.optJSONArray("days");
        JSONObject d0 = days != null && days.length() > 0 ? days.optJSONObject(0) : null;
        tmax = d0 != null ? (float) d0.optDouble("tmax", Double.NaN) : Float.NaN;
        tmin = d0 != null ? (float) d0.optDouble("tmin", Double.NaN) : Float.NaN;
        JSONObject h = w.optJSONObject("hourly");
        int n = 0;
        if (h != null) {
            JSONArray hl = h.optJSONArray("h"), t = h.optJSONArray("t"), pp = h.optJSONArray("pp"),
                    mm = h.optJSONArray("mm"), cd = h.optJSONArray("code");
            n = t == null ? 0 : Math.min(24, t.length());
            for (int i = 0; i < n; i++) {
                hLabel[i] = hl != null ? hl.optString(i, "") : "";
                hTemp[i] = (float) t.optDouble(i, 0);
                hPp[i] = pp != null ? (float) pp.optDouble(i, 0) : 0;
                hMm[i] = mm != null ? (float) mm.optDouble(i, 0) : 0;
                hCode[i] = cd != null ? cd.optInt(i, -1) : -1;
            }
        }
        hours = n;
    }

    public boolean ok() {
        return !Float.isNaN(temp);
    }

    public long ageMin() {
        return updated <= 0 ? -1 : (System.currentTimeMillis() / 1000 - updated) / 60;
    }
}
