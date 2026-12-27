package com.typewriter.keyboard;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import java.util.*;

/**
 * Ultra-sensitive, continuous, whisper-friendly Voice Dictation engine with Hinglish Flow.
 *
 * Tunes Android's SpeechRecognizer with:
 * - Voice Language Modes: Hinglish (en-IN + biasing hints + Devanagari->Roman Flow), Hindi, English, Auto
 * - Android 13+ (API 33) EXTRA_BIASING_STRINGS with Hinglish vocabulary + learned personal words
 * - Extended silence tolerances in Whisper Mode so soft/hesitant speech isn't cut off
 * - Live streaming partial results + boosted RMS level meter for visual hush feedback
 * - Multi-hypothesis top-5 candidates so users can tap an alternate if a quiet word is ambiguous
 * - Seamless continuous auto-restart on timeout/no-match until stopped by the user
 */
public class VoiceEngine {
    public interface Listener {
        void onStateChanged(boolean listening, String status);
        void onRmsLevel(float normalized0to1);
        void onPartialText(String partial);
        void onFinalText(String best, List<String> alternatives);
        void onError(String message, boolean needsPermission);
    }

    private static final Map<String, String> LOCALE_MAP = new HashMap<>();
    static {
        LOCALE_MAP.put("en", "en-IN");
        LOCALE_MAP.put("hi", "hi-IN");
        LOCALE_MAP.put("mr", "mr-IN");
        LOCALE_MAP.put("bn", "bn-IN");
        LOCALE_MAP.put("ta", "ta-IN");
        LOCALE_MAP.put("gu", "gu-IN");
        LOCALE_MAP.put("pa", "pa-IN");
        LOCALE_MAP.put("te", "te-IN");
        LOCALE_MAP.put("ur", "ur-PK");
        LOCALE_MAP.put("ar", "ar-SA");
        LOCALE_MAP.put("es", "es-ES");
        LOCALE_MAP.put("fr", "fr-FR");
        LOCALE_MAP.put("de", "de-DE");
        LOCALE_MAP.put("pt", "pt-BR");
        LOCALE_MAP.put("it", "it-IT");
        LOCALE_MAP.put("tr", "tr-TR");
        LOCALE_MAP.put("id", "id-ID");
        LOCALE_MAP.put("ru", "ru-RU");
    }

    private final Context ctx;
    private final Prefs prefs;
    private final Listener listener;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private SpeechRecognizer recognizer;
    private boolean userWantsListening = false;
    private boolean isStarting = false;

    public VoiceEngine(Context ctx, Prefs prefs, Listener listener) {
        this.ctx = ctx;
        this.prefs = prefs;
        this.listener = listener;
    }

    public static String localeFor(String langCode) {
        String loc = LOCALE_MAP.get(langCode);
        return loc != null ? loc : "en-US";
    }

    public static String modeLabel(String mode) {
        if ("hi".equals(mode)) return "हिन्दी";
        if ("en".equals(mode)) return "English";
        if ("auto".equals(mode)) return "Auto";
        return "Hinglish";
    }

    public boolean hasMicPermission() {
        return ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
    }

    public boolean isListening() { return userWantsListening; }

    public void start() {
        if (!hasMicPermission()) {
            listener.onError("Mic permission needed — tap Grant Mic", true);
            return;
        }
        if (!SpeechRecognizer.isRecognitionAvailable(ctx)) {
            listener.onError("No speech service found on device (install Google app)", false);
            return;
        }
        userWantsListening = true;
        beginSession();
    }

    public void stop() {
        userWantsListening = false;
        handler.removeCallbacks(restartRunnable);
        isStarting = false;
        try {
            if (recognizer != null) recognizer.stopListening();
        } catch (Exception ignored) {}
        listener.onRmsLevel(0f);
        listener.onStateChanged(false, "Stopped · Tap Mic to speak or whisper");
    }

    public void destroy() {
        userWantsListening = false;
        handler.removeCallbacksAndMessages(null);
        try {
            if (recognizer != null) {
                recognizer.cancel();
                recognizer.destroy();
            }
        } catch (Exception ignored) {}
        recognizer = null;
    }

    private final Runnable restartRunnable = () -> {
        if (userWantsListening) beginSession();
    };

    private void beginSession() {
        if (isStarting) return;
        isStarting = true;
        try {
            if (recognizer == null) {
                recognizer = SpeechRecognizer.createSpeechRecognizer(ctx);
                recognizer.setRecognitionListener(recListener);
            }
            boolean whisper = prefs.isWhisperMode();
            String mode = prefs.getVoiceLangMode();
            String locale;
            if ("hinglish".equals(mode)) {
                locale = "en-IN";
            } else if ("hi".equals(mode)) {
                locale = "hi-IN";
            } else if ("en".equals(mode)) {
                locale = "en-IN";
            } else {
                locale = LOCALE_MAP.getOrDefault(prefs.getActiveLang(), "en-US");
            }

            Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, locale);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, locale);
            if ("hinglish".equals(mode)) {
                intent.putExtra("android.speech.extra.EXTRA_ADDITIONAL_LANGUAGES", new String[]{"hi-IN", "en-IN"});
            }
            intent.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, ctx.getPackageName());
            intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
            intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5);
            // Allow cloud neural acoustic model (much stronger on hushed/quiet voices & Hinglish!)
            intent.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false);
            // Extended silence tolerances so whispered or slow words never get clipped prematurely
            intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, whisper ? 4000L : 2000L);
            intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, whisper ? 3200L : 1800L);
            intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, whisper ? 2800L : 1500L);

            // Android 13+ (API 33): bias ASR toward Hinglish vocabulary + user's personal words
            if (Build.VERSION.SDK_INT >= 33) {
                ArrayList<String> bias = new ArrayList<>();
                if ("hinglish".equals(mode) || "hi".equals(mode)) {
                    Collections.addAll(bias, HinglishFlowEngine.BIAS_PHRASES);
                }
                for (String uw : prefs.getUserWords("en")) {
                    if (bias.size() >= 100) break;
                    if (!bias.contains(uw)) bias.add(uw);
                }
                if (!bias.isEmpty()) {
                    intent.putStringArrayListExtra(RecognizerIntent.EXTRA_BIASING_STRINGS, bias);
                }
            }

            String badge = modeLabel(mode) + " · " + locale;
            listener.onStateChanged(true, whisper
                ? "Whisper + Flow ON · Listening (" + badge + ")…"
                : "Listening (" + badge + ")…");
            recognizer.startListening(intent);
        } catch (Exception e) {
            isStarting = false;
            listener.onError("Voice error: " + e.getMessage(), false);
        }
    }

    private void scheduleRestart(long delayMs) {
        if (!userWantsListening || !prefs.isContinuousVoice()) {
            userWantsListening = false;
            listener.onRmsLevel(0f);
            listener.onStateChanged(false, "Tap Mic to speak or whisper again");
            return;
        }
        handler.removeCallbacks(restartRunnable);
        handler.postDelayed(restartRunnable, delayMs);
    }

    private final RecognitionListener recListener = new RecognitionListener() {
        @Override public void onReadyForSpeech(Bundle params) {
            isStarting = false;
            listener.onStateChanged(true, prefs.isWhisperMode()
                ? "Speak or whisper softly… listening"
                : "Ready · Speak now");
        }

        @Override public void onBeginningOfSpeech() {
            listener.onStateChanged(true, "Hearing you…");
        }

        @Override public void onRmsChanged(float rmsdB) {
            // Boost quiet/whisper RMS mapping so even a tiny hush (-1..+2 dB) lights up the meter!
            float gain = prefs.isWhisperMode() ? 1.55f : 1.0f;
            float norm = ((rmsdB + 2.5f) / 10.5f) * gain;
            if (norm < 0f) norm = 0f;
            if (norm > 1f) norm = 1f;
            listener.onRmsLevel(norm);
        }

        @Override public void onBufferReceived(byte[] buffer) {}

        @Override public void onEndOfSpeech() {
            isStarting = false;
            listener.onStateChanged(true, "Transcribing…");
        }

        @Override public void onError(int error) {
            isStarting = false;
            listener.onRmsLevel(0f);
            if (!userWantsListening) return;
            switch (error) {
                case SpeechRecognizer.ERROR_NO_MATCH:
                case SpeechRecognizer.ERROR_SPEECH_TIMEOUT:
                    // Soft hush may have just missed threshold — keep seamlessly listening in Continuous mode!
                    listener.onStateChanged(true, "Too quiet — still listening closely…");
                    scheduleRestart(220L);
                    break;
                case SpeechRecognizer.ERROR_RECOGNIZER_BUSY:
                    scheduleRestart(450L);
                    break;
                case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS:
                    userWantsListening = false;
                    listener.onError("Mic permission denied — tap Grant Mic", true);
                    break;
                case SpeechRecognizer.ERROR_AUDIO:
                case SpeechRecognizer.ERROR_NETWORK:
                case SpeechRecognizer.ERROR_NETWORK_TIMEOUT:
                    listener.onStateChanged(false, "Network/audio glitch — tap Mic to retry");
                    userWantsListening = false;
                    break;
                default:
                    scheduleRestart(350L);
                    break;
            }
        }

        @Override public void onResults(Bundle results) {
            isStarting = false;
            ArrayList<String> list = results != null
                ? results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION) : null;
            if (list != null && !list.isEmpty()) {
                String best = list.get(0);
                List<String> alts = list.size() > 1 ? list.subList(1, Math.min(5, list.size())) : Collections.emptyList();
                listener.onFinalText(best, alts);
            }
            if (userWantsListening && prefs.isContinuousVoice()) {
                scheduleRestart(260L);
            } else {
                userWantsListening = false;
                listener.onRmsLevel(0f);
                listener.onStateChanged(false, "Done · Tap Mic to dictate again");
            }
        }

        @Override public void onPartialResults(Bundle partialResults) {
            ArrayList<String> list = partialResults != null
                ? partialResults.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION) : null;
            if (list != null && !list.isEmpty()) {
                listener.onPartialText(list.get(0));
            }
        }

        @Override public void onEvent(int eventType, Bundle params) {}
    };
}
