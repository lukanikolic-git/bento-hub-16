package io.github.bentohub.weather;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.Socket;
import java.net.URL;

import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

import io.github.bentohub.R;
import io.github.bentohub.util.Lang;

/**
 * Jedan izvor istine za vreme: sa PC-a (BentoBridge) ili direktno sa Open-Meteo kada PC nije dostupan > 30 min.
 * Lokaciju (place, lat, lon) šalje BentoBridge u JSON-u vremena; aplikacija pamti poslednju u prefs i koristi je
 * za naslov kartice i za direktni poziv. Bez zapamćene lokacije nema direktnog poziva ("Lokacija nije podešena").
 * Direktno: prvo običan HTTP (Android 4.1 nema moderne korene sertifikata), pa HTTPS sa uključenim TLS 1.1/1.2.
 * Mreža samo na pozadinskoj niti (poziva PcBridge worker).
 */
public final class WeatherStore {
    private static final String TAG = "BentoWeather";
    private static final String P_KEY = "weather_json", P_SRC = "weather_src";
    /** Poslednja lokacija sa PC-a (v0.9.3). */
    private static final String P_PLACE = "weather_place", P_LAT = "weather_lat", P_LON = "weather_lon";
    private static final String Q_PARAMS = "&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m,is_day"
            + "&hourly=temperature_2m,precipitation_probability,precipitation,weather_code"
            + "&daily=weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset"
            + "&timezone=auto&forecast_days=3&forecast_hours=24&wind_speed_unit=kmh";
    public static final long DIRECT_AFTER_MS = 30 * 60 * 1000L;

    private static volatile Forecast current;
    private static volatile String place;
    private static volatile double lat = Double.NaN, lon = Double.NaN;
    private static volatile boolean locLoaded;

    private WeatherStore() { }

    public static Forecast current() {
        return current;
    }

    /** Naziv mesta sa PC-a ili null dok lokacija nije podešena. */
    public static String place() {
        return place;
    }

    public static boolean hasLocation() {
        return !Double.isNaN(lat) && !Double.isNaN(lon);
    }

    /** Naslov kartice: "Vreme · <mesto>" ili samo "Vreme". */
    public static String title() {
        String pl = place;
        return pl != null ? Lang.s(R.string.weather) + " · " + pl : Lang.s(R.string.weather);
    }

    public static void load(Context c) {
        SharedPreferences sp = c.getSharedPreferences("bento", Context.MODE_PRIVATE);
        if (!locLoaded) {
            locLoaded = true;
            String pl = sp.getString(P_PLACE, null);
            place = pl != null && pl.length() > 0 ? pl : null;
            lat = parse(sp.getString(P_LAT, null));
            lon = parse(sp.getString(P_LON, null));
        }
        if (current != null) return;
        String j = sp.getString(P_KEY, null);
        if (j == null) return;
        try {
            current = new Forecast(new JSONObject(j), sp.getString(P_SRC, "PC"));
        } catch (Exception ignored) {
        }
    }

    private static double parse(String v) {
        if (v == null) return Double.NaN;
        try {
            return Double.parseDouble(v);
        } catch (NumberFormatException e) {
            return Double.NaN;
        }
    }

    /** Sa PC-a (deo /api/hub). Lokacija se pamti i kad prognoza trenutno nije dostupna. */
    public static boolean fromBridge(Context c, JSONObject w) {
        if (w != null) rememberLocation(c, w);
        if (w == null || !w.optBoolean("ok", false)) return false;
        save(c, w, "PC");
        return true;
    }

    private static void rememberLocation(Context c, JSONObject w) {
        String pl = w.optString("place", "").trim();
        double la = w.optDouble("lat", Double.NaN), lo = w.optDouble("lon", Double.NaN);
        boolean coords = !Double.isNaN(la) && !Double.isNaN(lo) && Math.abs(la) <= 90 && Math.abs(lo) <= 180;
        if (pl.length() == 0 && !coords) return; // stariji bridge bez lokacije: zadrži poslednju poznatu
        String newPlace = pl.length() > 0 ? pl : null;
        boolean same = (newPlace == null ? place == null : newPlace.equals(place))
                && (!coords || (la == lat && lo == lon));
        if (same) return;
        place = newPlace;
        SharedPreferences.Editor e = c.getSharedPreferences("bento", Context.MODE_PRIVATE).edit();
        e.putString(P_PLACE, newPlace != null ? newPlace : "");
        if (coords) {
            lat = la;
            lon = lo;
            e.putString(P_LAT, String.valueOf(la)).putString(P_LON, String.valueOf(lo));
        }
        e.apply();
        Log.i(TAG, "lokacija sa PC-a: " + (newPlace != null ? newPlace : "—"));
    }

    private static void save(Context c, JSONObject w, String src) {
        current = new Forecast(w, src);
        c.getSharedPreferences("bento", Context.MODE_PRIVATE).edit()
                .putString(P_KEY, w.toString()).putString(P_SRC, src).apply();
    }

    /** Direktno sa Open-Meteo (pozadinska nit). Vraća true ako je uspelo. */
    public static boolean fetchDirect(Context c) {
        load(c);
        if (!hasLocation()) return false; // lokacija nije podešena: nema direktnog poziva
        String q = "api.open-meteo.com/v1/forecast?latitude=" + coord(lat) + "&longitude=" + coord(lon) + Q_PARAMS;
        String body = null;
        try {
            body = get("http://" + q, false);
        } catch (Exception e) {
            Log.i(TAG, "direktno HTTP: " + e);
        }
        if (body == null) {
            try {
                body = get("https://" + q, true);
            } catch (Exception e) {
                Log.i(TAG, "direktno HTTPS (TLS 1.2): " + e);
            }
        }
        if (body == null) return false;
        try {
            save(c, normalize(new JSONObject(body)), "direktno");
            Log.i(TAG, "vreme direktno OK: " + current.temp + "C");
            return true;
        } catch (Exception e) {
            Log.w(TAG, "direktno parse: " + e);
            return false;
        }
    }

    /** Koordinata sa 4 decimale (~10 m), tačka kao decimalni znak bez obzira na jezik uređaja. */
    private static String coord(double v) {
        long r = Math.round(v * 10000);
        String sign = r < 0 ? "-" : "";
        r = Math.abs(r);
        long frac = r % 10000;
        String f = String.valueOf(frac);
        while (f.length() < 4) f = "0" + f;
        return sign + (r / 10000) + "." + f;
    }

    private static String get(String url, boolean tls) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        try {
            if (tls && c instanceof HttpsURLConnection) ((HttpsURLConnection) c).setSSLSocketFactory(Tls12.get());
            c.setConnectTimeout(8000);
            c.setReadTimeout(12000);
            c.setInstanceFollowRedirects(false);
            c.setRequestProperty("Connection", "close");
            int code = c.getResponseCode();
            if (code != 200) throw new Exception("HTTP " + code);
            BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) sb.append(line);
            r.close();
            return sb.toString();
        } finally {
            c.disconnect();
        }
    }

    /** Open-Meteo sirovi JSON -> isti oblik kao bento_weather.normalize na PC-u. */
    static JSONObject normalize(JSONObject j) throws Exception {
        JSONObject cur = j.getJSONObject("current"), d = j.getJSONObject("daily");
        JSONObject h = j.optJSONObject("hourly");
        JSONObject o = new JSONObject();
        o.put("ok", true);
        o.put("updated", System.currentTimeMillis() / 1000);
        o.put("src", "direktno");
        o.put("temp", cur.getDouble("temperature_2m"));
        o.put("feels", cur.optDouble("apparent_temperature", cur.getDouble("temperature_2m")));
        o.put("humidity", cur.optInt("relative_humidity_2m", -1));
        o.put("wind", cur.optDouble("wind_speed_10m", 0));
        o.put("code", cur.optInt("weather_code", -1));
        o.put("is_day", cur.optInt("is_day", 1));
        String sr = d.getJSONArray("sunrise").getString(0), ss = d.getJSONArray("sunset").getString(0);
        o.put("sunrise", sr.substring(sr.length() - 5));
        o.put("sunset", ss.substring(ss.length() - 5));
        JSONArray days = new JSONArray();
        JSONArray dt = d.getJSONArray("time");
        for (int i = 0; i < Math.min(3, dt.length()); i++) {
            JSONObject x = new JSONObject();
            x.put("date", dt.getString(i));
            x.put("code", d.getJSONArray("weather_code").optInt(i));
            x.put("tmax", d.getJSONArray("temperature_2m_max").optDouble(i));
            x.put("tmin", d.getJSONArray("temperature_2m_min").optDouble(i));
            days.put(x);
        }
        o.put("days", days);
        if (h != null) {
            JSONArray t = h.getJSONArray("time"), hl = new JSONArray();
            for (int i = 0; i < Math.min(24, t.length()); i++) hl.put(t.getString(i).substring(11, 13));
            JSONObject hh = new JSONObject();
            hh.put("h", hl);
            hh.put("t", h.optJSONArray("temperature_2m"));
            hh.put("pp", h.optJSONArray("precipitation_probability"));
            hh.put("mm", h.optJSONArray("precipitation"));
            hh.put("code", h.optJSONArray("weather_code"));
            o.put("hourly", hh);
        }
        return o;
    }

    /** SSLSocketFactory koji na API 16 uključuje TLSv1.1/1.2 (podržani, ali podrazumevano isključeni). */
    static final class Tls12 extends SSLSocketFactory {
        private static Tls12 inst;
        private final SSLSocketFactory d;

        private Tls12(SSLSocketFactory d) {
            this.d = d;
        }

        static synchronized Tls12 get() throws Exception {
            if (inst == null) {
                SSLContext ctx = SSLContext.getInstance("TLSv1.2");
                ctx.init(null, null, null);
                inst = new Tls12(ctx.getSocketFactory());
            }
            return inst;
        }

        private Socket on(Socket s) {
            if (s instanceof SSLSocket) ((SSLSocket) s).setEnabledProtocols(new String[]{"TLSv1", "TLSv1.1", "TLSv1.2"});
            return s;
        }

        @Override
        public String[] getDefaultCipherSuites() {
            return d.getDefaultCipherSuites();
        }

        @Override
        public String[] getSupportedCipherSuites() {
            return d.getSupportedCipherSuites();
        }

        @Override
        public Socket createSocket(Socket s, String host, int port, boolean autoClose) throws java.io.IOException {
            return on(d.createSocket(s, host, port, autoClose));
        }

        @Override
        public Socket createSocket(String host, int port) throws java.io.IOException {
            return on(d.createSocket(host, port));
        }

        @Override
        public Socket createSocket(String host, int port, InetAddress lh, int lp) throws java.io.IOException {
            return on(d.createSocket(host, port, lh, lp));
        }

        @Override
        public Socket createSocket(InetAddress host, int port) throws java.io.IOException {
            return on(d.createSocket(host, port));
        }

        @Override
        public Socket createSocket(InetAddress a, int port, InetAddress la, int lp) throws java.io.IOException {
            return on(d.createSocket(a, port, la, lp));
        }
    }
}
