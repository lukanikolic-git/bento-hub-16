package io.github.bentohub.audio;

import android.content.Context;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.util.Log;

import java.io.IOException;
import java.io.InputStream;

import io.github.bentohub.R;
import io.github.bentohub.util.Lang;

/**
 * Zvuci budilnika bez interneta (v0.8.0): sirovi PCM petlje iz assets/alarm (generiše scripts/tools/gen-alarm-tones.py),
 * puštaju se kroz AudioTrack na STREAM_MUSIC (ista jačina kao klizač u aplikaciji i radio; v0.8.1 — na nekim
 * Android 4.1 tabletima je jačina alarma sistema praktično nečujna). Jedna nit, blokovi od 1024 uzorka;
 * jačina se menja glatko (master → gain) da se čuje postepeno pojačavanje budilnika bez pucketanja.
 */
public final class AlarmTone implements Runnable {
    public static final String[] IDS = {"marimba", "digital", "bell", "sunrise"};
    /** Display names (string resources), same order as IDS. */
    private static final int[] NAMES = {R.string.tone_marimba, R.string.tone_digital, R.string.tone_bell, R.string.tone_sunrise};

    public static String name(int i) {
        return Lang.s(NAMES[i]);
    }
    private static final int RATE = 22050, BLOCK = 1024;

    private final Context app;
    public volatile float master = 1f;
    private volatile boolean running;
    private volatile int tone;
    private volatile long stopAt;
    private Thread thread;

    public AlarmTone(Context c) {
        app = c.getApplicationContext();
    }

    public boolean isRunning() {
        return running;
    }

    /** Pušta ton (indeks u IDS) u petlji; previewMs > 0 = samo proba toliko ms. */
    public synchronized void start(int idx, long previewMs) {
        stop();
        tone = idx < 0 || idx >= IDS.length ? 0 : idx;
        stopAt = previewMs > 0 ? System.currentTimeMillis() + previewMs : 0;
        running = true;
        thread = new Thread(this, "bento-alarmtone");
        thread.setPriority(Thread.MAX_PRIORITY);
        thread.start();
    }

    public synchronized void stop() {
        running = false;
        if (thread != null) {
            try {
                thread.join(400);
            } catch (InterruptedException ignored) {
            }
            thread = null;
        }
    }

    private short[] load(String id) {
        InputStream in = null;
        try {
            in = app.getAssets().open("alarm/" + id + ".pcm");
            byte[] b = new byte[300 * 1024];
            int n = 0, r;
            while ((r = in.read(b, n, b.length - n)) > 0) n += r;
            short[] s = new short[n / 2];
            for (int i = 0; i < s.length; i++) s[i] = (short) ((b[2 * i] & 0xFF) | (b[2 * i + 1] << 8));
            return s;
        } catch (IOException e) {
            Log.w("BentoHub", "alarm ton " + id + ": " + e);
            return null;
        } finally {
            if (in != null) try {
                in.close();
            } catch (IOException ignored) {
            }
        }
    }

    @Override
    public void run() {
        short[] pcm = load(IDS[tone]);
        if (pcm == null || pcm.length == 0) {
            running = false;
            return;
        }
        int min = AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
        AudioTrack t;
        try {
            t = new AudioTrack(AudioManager.STREAM_MUSIC, RATE, AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT, Math.max(min, BLOCK * 4), AudioTrack.MODE_STREAM);
            t.play();
        } catch (RuntimeException e) {
            Log.w("BentoHub", "alarm AudioTrack: " + e);
            running = false;
            return;
        }
        try {
            AudioManager am = (AudioManager) app.getSystemService(Context.AUDIO_SERVICE);
            Log.i("BentoHub", "alarm ton start " + IDS[tone] + " jačina muzike " + am.getStreamVolume(AudioManager.STREAM_MUSIC)
                    + "/" + am.getStreamMaxVolume(AudioManager.STREAM_MUSIC) + " master " + master);
        } catch (RuntimeException e) {
            Log.i("BentoHub", "alarm ton start " + IDS[tone]);
        }
        short[] buf = new short[BLOCK];
        int pos = 0;
        float gain = master;
        while (running) {
            if (stopAt > 0 && System.currentTimeMillis() > stopAt) break;
            float target = master;
            for (int i = 0; i < BLOCK; i++) {
                gain += (target - gain) * 0.0008f;
                buf[i] = (short) (pcm[pos] * gain);
                if (++pos >= pcm.length) pos = 0;
            }
            t.write(buf, 0, BLOCK);
        }
        try {
            t.stop();
        } catch (IllegalStateException ignored) {
        }
        t.release();
        running = false;
        Log.i("BentoHub", "alarm ton stop");
    }
}
