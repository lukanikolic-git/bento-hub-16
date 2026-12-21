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

/**
 * Jedan izvor istine za vreme: sa PC-a (BentoBridge) ili direktno sa Open-Meteo kada PC nije dostupan > 30 min.
 * Direktno: prvo običan HTTP (Android 4.1 nema moderne korene sertifikata), pa HTTPS sa uključenim TLS 1.1/1.2.
 * Mreža samo na pozadinskoj niti (poziva PcBridge worker).
 */
public final class WeatherStore {
    private static final String TAG = "BentoWeather";
    private static final String P_KEY = "weather_json", P_SRC = "weather_src";
    private static final String Q = "api.open-meteo.com/v1/forecast?latitude=44.8040&longitude=20.4651"
            + "&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m,is_day"
            + "&hourly=temperature_2m,precipitation_probability,precipitation,weather_code"
            + "&daily=weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset"
            + "&timezone=Europe%2FBelgrade&forecast_days=3&forecast_hours=24&wind_speed_unit=kmh";
    public static final long DIRECT_AFTER_MS = 30 * 60 * 1000L;

    private static volatile Forecast current;

    private WeatherStore() { }

    public static Forecast current() {
        return current;
    }

    public static void load(Context c) {
        if (current != null) return;
        SharedPreferences sp = c.getSharedPreferences("bento", Context.MODE_PRIVATE);
        String j = sp.getString(P_KEY, null);
        if (j == null) return;
        try {
            current = new Forecast(new JSONObject(j), sp.getString(P_SRC, "PC"));
        } catch (Exception ignored) {
        }
    }

    /** Sa PC-a (deo /api/hub). */
    public static boolean fromBridge(Context c, JSONObject w) {
        if (w == null || !w.optBoolean("ok", false)) return false;
        save(c, w, "PC");
        return true;
    }

    private static void save(Context c, JSONObject w, String src) {
        current = new Forecast(w, src);
        c.getSharedPreferences("bento", Context.MODE_PRIVATE).edit()
                .putString(P_KEY, w.toString()).putString(P_SRC, src).apply();
    }

    /** Direktno sa Open-Meteo (pozadinska nit). Vraća true ako je uspelo. */
    public static boolean fetchDirect(Context c) {
        String body = null;
        try {
            body = get("http://" + Q, false);
        } catch (Exception e) {
            Log.i(TAG, "direktno HTTP: " + e);
        }
        if (body == null) {
            try {
                body = get("https://" + Q, true);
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
