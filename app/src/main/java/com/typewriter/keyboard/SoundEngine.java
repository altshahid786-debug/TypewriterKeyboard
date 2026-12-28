package com.typewriter.keyboard;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * Pure-Java PCM WAV synthesizer loaded asynchronously into SoundPool.
 * Supports 5 distinct mechanical switch sound packs + volume levels:
 *  - typewriter : vintage metal hammer clack + carriage bell
 *  - blue       : crisp clicky mechanical Blue switch
 *  - linear     : deep creamy "thock" linear switch
 *  - membrane   : soft quiet hushed office tap
 *  - bell       : punchy classic typewriter + loud brass bell
 */
public class SoundEngine {
    public static final String[] PACK_IDS = {"typewriter", "blue", "linear", "membrane", "bell"};
    public static final String[] PACK_NAMES = {"Typewriter", "Blue Click", "Thock", "Soft", "Bell+"};

    private static final int SAMPLE_RATE = 22050;
    private final Prefs prefs;
    private final Random rng = new Random();
    private SoundPool pool;
    private int bellId = 0;
    private final Map<String, int[]> packIds = new HashMap<>(); // [key, space, back]

    private volatile boolean cachedEnabled = true;
    private volatile String cachedPack = "typewriter";
    private volatile float cachedVol = 0.58f;
    private volatile float cachedBellGain = 0.65f;
    private volatile boolean cachedPitchVary = true;
    private volatile boolean cachedBellEnabled = true;

    public SoundEngine(Context context, Prefs prefs) {
        this.prefs = prefs;
        refreshPrefs();
        final Context app = context.getApplicationContext();
        try {
            AudioAttributes attrs = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build();
            pool = new SoundPool.Builder().setMaxStreams(8).setAudioAttributes(attrs).build();
            // Synthesize WAVs off main thread so keyboard opens instantaneously!
            new Thread(() -> buildAllPacks(app), "tw-sfx-synth").start();
        } catch (Exception ignored) {}
    }

    public void refreshPrefs() {
        cachedEnabled = prefs.isSoundEnabled();
        cachedPack = prefs.getSoundPack();
        String f = prefs.getKeyFeel();
        float base = "soft".equals(f) ? 0.65f : ("heavy".equals(f) ? 1.0f : 0.85f);
        float mult = prefs.getSoundVolumePct() / 100f;
        cachedVol = Math.max(0f, Math.min(1.0f, base * mult));
        cachedPitchVary = prefs.isSoundPitchVary();
        cachedBellEnabled = prefs.isEnterBellEnabled();
        cachedBellGain = !cachedBellEnabled ? 0f
            : ("bell".equals(cachedPack) ? 1.0f : ("typewriter".equals(cachedPack) ? 0.65f : 0.30f));
    }

    private void buildAllPacks(Context ctx) {
        try {
            File dir = new File(ctx.getCacheDir(), "tw_sfx_v2");
            if (!dir.exists()) dir.mkdirs();
            if (pool == null) return;

            File bellF = new File(dir, "bell.wav");
            if (!bellF.exists()) writeWav(bellF, synthBell(0.58));
            if (pool != null) bellId = pool.load(bellF.getAbsolutePath(), 1);

            registerPack(dir, "typewriter", 0.046, 2200, 310, 0.72, 0.28, 0.48,  0.068, 920, 175,  0.052, 1380, 240);
            registerPack(dir, "blue",       0.032, 3600, 520, 0.85, 0.45, 0.25,  0.048, 2200, 280, 0.036, 2900, 420);
            registerPack(dir, "linear",     0.052, 540,  145, 0.28, 0.16, 0.92,  0.072, 340, 105,  0.054, 460,  130);
            registerPack(dir, "membrane",   0.030, 820,  185, 0.30, 0.08, 0.45,  0.044, 520, 140,  0.032, 680,  160);
            registerPack(dir, "bell",       0.050, 2500, 330, 0.76, 0.34, 0.52,  0.072, 980, 180,  0.055, 1520, 255);
        } catch (Exception ignored) {}
    }

    private void registerPack(
            File dir, String id,
            double kd, double kf, double kt, double nh, double nr, double nt,
            double sd, double sf, double st,
            double bd, double bf, double bt
    ) throws Exception {
        if (pool == null) return;
        File fk = new File(dir, id + "_k.wav");
        File fs = new File(dir, id + "_s.wav");
        File fb = new File(dir, id + "_b.wav");
        if (!fk.exists()) writeWav(fk, synthClack(kd, kf, kt, nh, nr, nt));
        if (!fs.exists()) writeWav(fs, synthClack(sd, sf, st, nh * 0.8, nr * 0.7, nt * 1.1));
        if (!fb.exists()) writeWav(fb, synthClack(bd, bf, bt, nh * 0.9, nr * 0.8, nt));
        if (pool != null) {
            packIds.put(id, new int[]{
                pool.load(fk.getAbsolutePath(), 1),
                pool.load(fs.getAbsolutePath(), 1),
                pool.load(fb.getAbsolutePath(), 1)
            });
        }
    }

    private int[] currentIds() {
        int[] ids = packIds.get(cachedPack);
        return ids != null ? ids : packIds.get("typewriter");
    }

    public void playKey() {
        if (!cachedEnabled || pool == null || cachedVol <= 0.001f) return;
        int[] ids = currentIds();
        if (ids == null || ids[0] == 0) return;
        float v = cachedVol;
        float rate = cachedPitchVary ? (0.92f + rng.nextFloat() * 0.16f) : 1.0f;
        pool.play(ids[0], v, v, 1, 0, rate);
    }

    public void playPreviewClick() {
        if (pool == null) return;
        refreshPrefs();
        if (!cachedEnabled || cachedVol <= 0.001f) return;
        int[] ids = currentIds();
        if (ids == null || ids[0] == 0) return;
        pool.play(ids[0], cachedVol, cachedVol, 1, 0, 1.0f);
    }

    public void playSpace() {
        if (!cachedEnabled || pool == null || cachedVol <= 0.001f) return;
        int[] ids = currentIds();
        if (ids == null || ids[1] == 0) return;
        float v = cachedVol * 0.95f;
        float rate = cachedPitchVary ? (0.95f + rng.nextFloat() * 0.10f) : 1.0f;
        pool.play(ids[1], v, v, 1, 0, rate);
    }

    public void playBackspace() {
        if (!cachedEnabled || pool == null || cachedVol <= 0.001f) return;
        int[] ids = currentIds();
        if (ids == null || ids[2] == 0) return;
        float v = cachedVol * 0.92f;
        pool.play(ids[2], v, v, 1, 0, 1.0f);
    }

    public void playEnterBell() {
        if (!cachedEnabled || pool == null || cachedVol <= 0.001f) return;
        int[] ids = currentIds();
        float v = cachedVol;
        if (ids != null && ids[0] != 0) pool.play(ids[0], v, v, 1, 0, 0.85f);
        if (cachedBellEnabled && bellId != 0 && cachedBellGain > 0f) {
            pool.play(bellId, v * cachedBellGain, v * cachedBellGain, 1, 0, 1.0f);
        }
    }

    public void playBellOnly() {
        if (pool != null && bellId != 0 && cachedVol > 0.001f) {
            float bv = Math.max(0.1f, cachedVol * 0.85f);
            pool.play(bellId, bv, bv, 1, 0, 1.0f);
        }
    }

    public void playIntroClack(float gain) {
        if (!cachedEnabled || pool == null) return;
        int[] ids = packIds.get("typewriter");
        if (ids == null || ids[0] == 0) return;
        float v = Math.min(0.45f, cachedVol * gain);
        pool.play(ids[0], v, v, 0, 0, 0.90f + rng.nextFloat() * 0.22f);
    }

    public void playIntroBell() {
        if (!cachedEnabled || pool == null || bellId == 0) return;
        float v = Math.min(0.48f, cachedVol * 0.62f);
        pool.play(bellId, v, v, 0, 0, 1.02f);
    }

    public void release() {
        if (pool != null) {
            try { pool.release(); } catch (Exception ignored) {}
            pool = null;
        }
    }

    private short[] synthClack(double durSec, double noiseFreq, double thudFreq, double nGain, double rGain, double tGain) {
        int n = (int) (SAMPLE_RATE * durSec);
        short[] out = new short[n];
        double prev = 0.0;
        Random r = new Random(42);
        for (int i = 0; i < n; i++) {
            double t = (double) i / SAMPLE_RATE;
            double envN = Math.exp(-t * 100.0);
            double envT = Math.exp(-t * 68.0);
            double raw = r.nextDouble() * 2.0 - 1.0;
            double hp = raw - prev * 0.62;
            prev = raw;
            double ring = Math.sin(2.0 * Math.PI * noiseFreq * t) * Math.exp(-t * 145.0) * rGain;
            double thud = Math.sin(2.0 * Math.PI * Math.max(60.0, thudFreq - t * 880.0) * t) * envT * tGain;
            double s = (hp * envN * nGain + ring + thud) * 23000.0;
            out[i] = (short) Math.max(-32767.0, Math.min(32767.0, s));
        }
        return out;
    }

    private short[] synthBell(double durSec) {
        int n = (int) (SAMPLE_RATE * durSec);
        short[] out = new short[n];
        for (int i = 0; i < n; i++) {
            double t = (double) i / SAMPLE_RATE;
            double env = Math.exp(-t * 6.5);
            double f1 = Math.sin(2.0 * Math.PI * 2093.0 * t) * 0.58;
            double f2 = Math.sin(2.0 * Math.PI * 4186.0 * t) * 0.25 * Math.exp(-t * 10.0);
            double f3 = Math.sin(2.0 * Math.PI * 6279.0 * t) * 0.10 * Math.exp(-t * 14.0);
            double s = (f1 + f2 + f3) * env * 22500.0;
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
