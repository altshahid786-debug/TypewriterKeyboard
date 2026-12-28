package com.typewriter.keyboard;

import android.content.Context;
import android.media.AudioAttributes;
import android.os.Build;
import android.os.VibrationAttributes;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.HapticFeedbackConstants;
import android.view.View;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Low-latency mechanical-keyboard haptic engine (v2.0.1).
 * Caches Vibrator, capabilities, attributes, and predefined VibrationEffects once,
 * and dispatches binder IPCs off the UI main thread so rapid typing never stalls!
 */
public class Haptics {
    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "tw-haptic");
        t.setDaemon(true);
        t.setPriority(Thread.NORM_PRIORITY + 1);
        return t;
    });

    private static volatile boolean initialized = false;
    private static Vibrator vibrator = null;
    private static boolean hasVib = false;
    private static boolean hasAmp = false;
    private static VibrationAttributes touchAttrs = null;
    private static AudioAttributes sonifAttrs = null;
    private static boolean supTick = false, supClick = false, supHeavy = false;

    private static VibrationEffect effTick, effLp, effSoft, effSoftStrong, effCrisp, effCrispStrong, effHeavy, effHeavyStrong;

    public static void init(Context ctx) {
        if (initialized || ctx == null) return;
        initialized = true;
        try {
            Context app = ctx.getApplicationContext();
            Vibrator v = (Vibrator) app.getSystemService(Context.VIBRATOR_SERVICE);
            if (v != null && v.hasVibrator()) {
                vibrator = v;
                hasVib = true;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    hasAmp = v.hasAmplitudeControl();
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    try {
                        int[] st = v.areEffectsSupported(
                            VibrationEffect.EFFECT_TICK,
                            VibrationEffect.EFFECT_CLICK,
                            VibrationEffect.EFFECT_HEAVY_CLICK
                        );
                        if (st != null && st.length == 3) {
                            supTick = st[0] == Vibrator.VIBRATION_EFFECT_SUPPORT_YES;
                            supClick = st[1] == Vibrator.VIBRATION_EFFECT_SUPPORT_YES;
                            supHeavy = st[2] == Vibrator.VIBRATION_EFFECT_SUPPORT_YES;
                        }
                    } catch (Exception ignored) {}
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    supTick = supClick = supHeavy = true;
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    touchAttrs = new VibrationAttributes.Builder()
                        .setUsage(VibrationAttributes.USAGE_TOUCH)
                        .build();
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    sonifAttrs = new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build();
                }
                effTick        = makeEffect(11L, 75,  Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ? VibrationEffect.EFFECT_TICK : 0, supTick);
                effLp          = makeEffect(28L, 215, Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ? VibrationEffect.EFFECT_HEAVY_CLICK : 0, supHeavy);
                effSoft        = makeEffect(16L, 95,  Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ? VibrationEffect.EFFECT_TICK : 0, supTick);
                effSoftStrong  = makeEffect(20L, 120, Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ? VibrationEffect.EFFECT_TICK : 0, supTick);
                effCrisp       = makeEffect(24L, 185, Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ? VibrationEffect.EFFECT_CLICK : 0, supClick);
                effCrispStrong = makeEffect(30L, 215, Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ? VibrationEffect.EFFECT_CLICK : 0, supClick);
                effHeavy       = makeEffect(34L, 255, Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ? VibrationEffect.EFFECT_HEAVY_CLICK : 0, supHeavy);
                effHeavyStrong = makeEffect(40L, 255, Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ? VibrationEffect.EFFECT_HEAVY_CLICK : 0, supHeavy);
            }
        } catch (Exception ignored) {}
    }

    private static VibrationEffect makeEffect(long ms, int amp, int effectId, boolean supported) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && supported) {
            return VibrationEffect.createPredefined(effectId);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return VibrationEffect.createOneShot(ms, hasAmp ? Math.max(1, Math.min(255, amp)) : VibrationEffect.DEFAULT_AMPLITUDE);
        }
        return null;
    }

    public static void trigger(View view, Context ctx, Prefs prefs, String kind) {
        if (prefs == null || !prefs.isHapticEnabled()) return;
        triggerCached(view, ctx, prefs.getKeyFeel(), prefs.getHapticStrength(), kind);
    }

    public static void triggerCached(View view, Context ctx, String feel, String kind) {
        triggerCached(view, ctx, feel, 75, kind);
    }

    public static void triggerCached(View view, Context ctx, String feel, int strengthPct, String kind) {
        if (strengthPct <= 0) return;
        if (!initialized && ctx != null) init(ctx);
        final boolean isLp = "lp".equals(kind);
        final boolean isTick = "tick".equals(kind);
        final boolean strong = "enter".equals(kind) || "back".equals(kind);

        if (!hasVib || vibrator == null) {
            if (view != null) {
                try {
                    view.performHapticFeedback(isLp ? HapticFeedbackConstants.LONG_PRESS : HapticFeedbackConstants.KEYBOARD_TAP);
                } catch (Exception ignored) {}
            }
            return;
        }

        final VibrationEffect eff;
        final long legacyMs;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && hasAmp && strengthPct != 75) {
            int baseAmp;
            long baseMs;
            if (isTick) { baseMs = 11L; baseAmp = 75; }
            else if (isLp) { baseMs = 28L; baseAmp = 215; }
            else if ("soft".equals(feel)) { baseMs = strong ? 20L : 16L; baseAmp = strong ? 120 : 95; }
            else if ("heavy".equals(feel)) { baseMs = strong ? 40L : 34L; baseAmp = 255; }
            else { baseMs = strong ? 30L : 24L; baseAmp = strong ? 215 : 185; }
            int scaledAmp = Math.max(12, Math.min(255, Math.round(baseAmp * (strengthPct / 75f))));
            legacyMs = Math.max(8L, Math.round(baseMs * (0.65f + 0.35f * (strengthPct / 75f))));
            eff = VibrationEffect.createOneShot(legacyMs, scaledAmp);
        } else if (isTick) {
            eff = effTick; legacyMs = 11L;
        } else if (isLp) {
            eff = effLp; legacyMs = 28L;
        } else if ("soft".equals(feel)) {
            eff = strong ? effSoftStrong : effSoft; legacyMs = strong ? 20L : 16L;
        } else if ("heavy".equals(feel)) {
            eff = strong ? effHeavyStrong : effHeavy; legacyMs = strong ? 40L : 34L;
        } else {
            eff = strong ? effCrispStrong : effCrisp; legacyMs = strong ? 30L : 24L;
        }

        EXEC.execute(() -> {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && eff != null) {
                    vibrator.vibrate(eff, touchAttrs);
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && eff != null) {
                    vibrator.vibrate(eff, sonifAttrs);
                } else {
                    vibrator.vibrate(legacyMs);
                }
            } catch (Exception ignored) {}
        });
    }
}
