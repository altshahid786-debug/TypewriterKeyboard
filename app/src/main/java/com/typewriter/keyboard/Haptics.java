package com.typewriter.keyboard;

import android.content.Context;
import android.media.AudioAttributes;
import android.os.Build;
import android.os.VibrationAttributes;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.HapticFeedbackConstants;
import android.view.View;

/**
 * Crisp mechanical-keyboard haptic feedback engine supporting:
 * - Android 13+ (API 33) VibrationAttributes.USAGE_TOUCH so OEMs never suppress key haptics
 * - Android 10+ (API 29) predefined hardware effects (EFFECT_TICK / CLICK / HEAVY_CLICK)
 *   verified via areAllEffectsSupported() on API 30+ (falls back to tuned one-shot amplitude on ERM motors)
 * - Soft / Crisp / Heavy key feel profiles + subtle slide tick on long-press strips
 */
public class Haptics {

    public static void trigger(View view, Context ctx, Prefs prefs, String kind) {
        if (prefs == null || !prefs.isHapticEnabled()) return;
        String feel = prefs.getKeyFeel();
        boolean isLp = "lp".equals(kind);
        boolean isTick = "tick".equals(kind);
        boolean isEnter = "enter".equals(kind);
        boolean isBack = "back".equals(kind);

        long ms;
        int amp;
        int effectId;
        if (isTick) {
            ms = 11L;
            amp = 75;
            effectId = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ? VibrationEffect.EFFECT_TICK : 0;
        } else if (isLp) {
            ms = 28L;
            amp = 215;
            effectId = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ? VibrationEffect.EFFECT_HEAVY_CLICK : 0;
        } else if ("soft".equals(feel)) {
            ms = (isEnter || isBack) ? 20L : 16L;
            amp = (isEnter || isBack) ? 120 : 95;
            effectId = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ? VibrationEffect.EFFECT_TICK : 0;
        } else if ("heavy".equals(feel)) {
            ms = (isEnter || isBack) ? 40L : 34L;
            amp = 255;
            effectId = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ? VibrationEffect.EFFECT_HEAVY_CLICK : 0;
        } else {
            // "crisp" (default)
            ms = (isEnter || isBack) ? 30L : 24L;
            amp = (isEnter || isBack) ? 215 : 185;
            effectId = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ? VibrationEffect.EFFECT_CLICK : 0;
        }

        boolean fired = false;
        try {
            Vibrator v = (Vibrator) ctx.getSystemService(Context.VIBRATOR_SERVICE);
            if (v != null && v.hasVibrator()) {
                VibrationEffect effect = buildEffect(v, ms, amp, effectId);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    VibrationAttributes attrs = new VibrationAttributes.Builder()
                        .setUsage(VibrationAttributes.USAGE_TOUCH)
                        .build();
                    v.vibrate(effect, attrs);
                    fired = true;
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    AudioAttributes attrs = new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build();
                    v.vibrate(effect, attrs);
                    fired = true;
                } else {
                    v.vibrate(ms);
                    fired = true;
                }
            }
        } catch (Exception ignored) {}

        // Guaranteed fallback using View haptic feedback if Vibrator service was unavailable/rejected
        if (!fired && view != null) {
            try {
                int hc = isLp ? HapticFeedbackConstants.LONG_PRESS : HapticFeedbackConstants.KEYBOARD_TAP;
                view.performHapticFeedback(hc);
            } catch (Exception ignored) {}
        }
    }

    private static VibrationEffect buildEffect(Vibrator v, long ms, int amp, int effectId) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            boolean supported = true;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                try {
                    int[] status = v.areEffectsSupported(effectId);
                    supported = (status != null && status.length > 0
                        && status[0] == Vibrator.VIBRATION_EFFECT_SUPPORT_YES);
                } catch (Exception ignored) {
                    supported = false;
                }
            }
            if (supported) {
                return VibrationEffect.createPredefined(effectId);
            }
        }
        int finalAmp = VibrationEffect.DEFAULT_AMPLITUDE;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && v.hasAmplitudeControl()) {
            finalAmp = Math.max(1, Math.min(255, amp));
        }
        return VibrationEffect.createOneShot(ms, finalAmp);
    }
}
