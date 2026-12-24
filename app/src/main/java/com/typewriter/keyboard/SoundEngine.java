package com.typewriter.keyboard;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Random;

/**
 * Pure-Java PCM WAV synthesizer loaded into SoundPool for zero-latency
 * mechanical typewriter clack, spacebar thud, backspace snap, and carriage bell.
 */
public class SoundEngine {
    private static final int SAMPLE_RATE = 22050;
    private final Prefs prefs;
    private final Random rng = new Random();
    private SoundPool pool;
    private int clackId = 0, spaceId = 0, backId = 0, bellId = 0;

    public SoundEngine(Context context, Prefs prefs) {
        this.prefs = prefs;
        try {
            AudioAttributes attrs = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build();
            pool = new SoundPool.Builder().setMaxStreams(6).setAudioAttributes(attrs).build();
            File dir = new File(context.getCacheDir(), "tw_sfx");
            if (!dir.exists()) dir.mkdirs();
            clackId = pool.load(writeWav(new File(dir, "clack.wav"), synthClack(0.048, 2200.0, 310.0)).getAbsolutePath(), 1);
            spaceId = pool.load(writeWav(new File(dir, "space.wav"), synthClack(0.068, 920.0, 175.0)).getAbsolutePath(), 1);
            backId  = pool.load(writeWav(new File(dir, "back.wav"),  synthClack(0.052, 1380.0, 240.0)).getAbsolutePath(), 1);
            bellId  = pool.load(writeWav(new File(dir, "bell.wav"),  synthBell(0.55)).getAbsolutePath(), 1);
        } catch (Exception ignored) {}
    }

    private float feelVol() {
        String f = prefs.getKeyFeel();
        if ("soft".equals(f)) return 0.48f;
        if ("heavy".equals(f)) return 1.0f;
        return 0.78f;
    }

    public void playKey() {
        if (!prefs.isSoundEnabled() || pool == null || clackId == 0) return;
        float v = feelVol();
        pool.play(clackId, v, v, 1, 0, 0.91f + rng.nextFloat() * 0.18f);
    }

    public void playSpace() {
        if (!prefs.isSoundEnabled() || pool == null || spaceId == 0) return;
        float v = feelVol() * 0.95f;
        pool.play(spaceId, v, v, 1, 0, 0.95f + rng.nextFloat() * 0.10f);
    }

    public void playBackspace() {
        if (!prefs.isSoundEnabled() || pool == null || backId == 0) return;
        float v = feelVol() * 0.90f;
        pool.play(backId, v, v, 1, 0, 1.0f);
    }

    public void playEnterBell() {
        if (!prefs.isSoundEnabled() || pool == null) return;
        float v = feelVol();
        if (clackId != 0) pool.play(clackId, v, v, 1, 0, 0.86f);
        if (bellId != 0) pool.play(bellId, v * 0.65f, v * 0.65f, 1, 0, 1.0f);
    }

    public void playBellOnly() {
        if (pool != null && bellId != 0) pool.play(bellId, 0.72f, 0.72f, 1, 0, 1.0f);
    }

    public void release() {
        if (pool != null) {
            try { pool.release(); } catch (Exception ignored) {}
            pool = null;
        }
    }

    private short[] synthClack(double durSec, double noiseFreq, double thudFreq) {
        int n = (int) (SAMPLE_RATE * durSec);
        short[] out = new short[n];
        double prev = 0.0;
        Random r = new Random(42);
        for (int i = 0; i < n; i++) {
            double t = (double) i / SAMPLE_RATE;
            double envN = Math.exp(-t * 95.0);
            double envT = Math.exp(-t * 68.0);
            double raw = r.nextDouble() * 2.0 - 1.0;
            double hp = raw - prev * 0.62;
            prev = raw;
            double ring = Math.sin(2.0 * Math.PI * noiseFreq * t) * Math.exp(-t * 140.0) * 0.28;
            double thud = Math.sin(2.0 * Math.PI * Math.max(65.0, thudFreq - t * 900.0) * t) * envT * 0.48;
            double s = (hp * envN * 0.72 + ring + thud) * 22000.0;
            out[i] = (short) Math.max(-32767.0, Math.min(32767.0, s));
        }
        return out;
    }

    private short[] synthBell(double durSec) {
        int n = (int) (SAMPLE_RATE * durSec);
        short[] out = new short[n];
        for (int i = 0; i < n; i++) {
            double t = (double) i / SAMPLE_RATE;
            double env = Math.exp(-t * 6.8);
            double f1 = Math.sin(2.0 * Math.PI * 2093.0 * t) * 0.55;
            double f2 = Math.sin(2.0 * Math.PI * 4186.0 * t) * 0.25 * Math.exp(-t * 10.0);
            double f3 = Math.sin(2.0 * Math.PI * 6279.0 * t) * 0.10 * Math.exp(-t * 14.0);
            double s = (f1 + f2 + f3) * env * 22000.0;
            out[i] = (short) Math.max(-32767.0, Math.min(32767.0, s));
        }
        return out;
    }

    private File writeWav(File file, short[] pcm) throws Exception {
        int dataLen = pcm.length * 2;
        ByteBuffer b = ByteBuffer.allocate(44 + dataLen).order(ByteOrder.LITTLE_ENDIAN);
        b.put("RIFF".getBytes());
        b.putInt(36 + dataLen);
        b.put("WAVE".getBytes());
        b.put("fmt ".getBytes());
        b.putInt(16);
        b.putShort((short) 1);
        b.putShort((short) 1);
        b.putInt(SAMPLE_RATE);
        b.putInt(SAMPLE_RATE * 2);
        b.putShort((short) 2);
        b.putShort((short) 16);
        b.put("data".getBytes());
        b.putInt(dataLen);
        for (short s : pcm) b.putShort(s);
        try (FileOutputStream fos = new FileOutputStream(file)) {
            fos.write(b.array());
        }
        return file;
    }
}
