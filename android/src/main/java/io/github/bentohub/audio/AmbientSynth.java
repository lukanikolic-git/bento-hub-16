package io.github.bentohub.audio;

import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.util.Log;

/**
 * Ambijent bez fajlova: AudioTrack PCM 16-bit mono 22050 Hz (6-arg API 16 konstruktor).
 * Kiša (filtriran šum + kapi), braon šum (integrisani šum), vetar (niskopropusni šum + spori LFO).
 * Bafer se alocira jednom; petlja ne alocira.
 */
public final class AmbientSynth implements Runnable {
    private static final int RATE = 22050, BLOCK = 1024;
    public volatile float rain, brown, wind;
    public volatile float master = 1f;
    private volatile boolean running;
    private Thread thread;
    private int seed = 0x2545F491;

    public boolean isRunning() {
        return running;
    }

    public boolean audible() {
        return rain + brown + wind > 0.001f;
    }

    public synchronized void start() {
        if (running) return;
        running = true;
        thread = new Thread(this, "bento-ambient");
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

    private float white() {
        seed ^= seed << 13;
        seed ^= seed >>> 17;
        seed ^= seed << 5;
        return (seed & 0xFFFF) / 32768f - 1f;
    }

    @Override
    public void run() {
        int min = AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
        AudioTrack t;
        try {
            t = new AudioTrack(AudioManager.STREAM_MUSIC, RATE, AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT, Math.max(min, BLOCK * 4), AudioTrack.MODE_STREAM);
            t.play();
        } catch (RuntimeException e) {
            Log.w("BentoHub", "ambient AudioTrack: " + e);
            running = false;
            return;
        }
        Log.i("BentoHub", "ambient start");
        short[] buf = new short[BLOCK];
        float b = 0, rLp = 0, rHpPrev = 0, wLp = 0, wLp2 = 0, drop = 0, dropPh = 0, dropF = 0, gain = 0;
        double lfo = 0;
        while (running) {
            float r = rain, br = brown, wi = wind, m = master;
            for (int i = 0; i < BLOCK; i++) {
                float w = white();
                // braon šum
                b = (b + 0.02f * w) / 1.02f;
                float sBrown = b * 3.5f;
                // kiša: visokopropusni šum (šuštanje) + povremene kapi
                rLp += 0.35f * (w - rLp);
                float hiss = w - rLp - rHpPrev * 0.2f;
                rHpPrev = hiss;
                if (drop < 0.001f && white() > 0.9993f) {
                    drop = 0.25f + 0.25f * Math.abs(white());
                    dropF = 0.12f + 0.08f * Math.abs(white());
                }
                dropPh += dropF;
                float sDrop = drop * (float) Math.sin(dropPh);
                drop *= 0.9975f;
                float sRain = hiss * 0.45f + sDrop;
                // vetar: dvostruko filtriran šum, amplituda prati spori LFO (udari)
                lfo += 2 * Math.PI * 0.07 / RATE;
                float env = 0.55f + 0.45f * (float) Math.sin(lfo) * (float) Math.sin(lfo * 0.37 + 1.3);
                wLp += 0.02f * (w - wLp);
                wLp2 += 0.05f * (wLp - wLp2);
                float sWind = wLp2 * 6f * env;
                // mekan ulaz/izlaz glasnoće (bez pucketanja)
                float target = m;
                gain += (target - gain) * 0.0005f;
                float s = (sBrown * br + sRain * r + sWind * wi) * gain * 0.6f;
                if (s > 1f) s = 1f;
                if (s < -1f) s = -1f;
                buf[i] = (short) (s * 32000);
            }
            t.write(buf, 0, BLOCK);
        }
        try {
            t.stop();
        } catch (IllegalStateException ignored) {
        }
        t.release();
        Log.i("BentoHub", "ambient stop");
    }
}
