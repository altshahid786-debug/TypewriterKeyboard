package com.typewriter.keyboard;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.media.audiofx.AcousticEchoCanceler;
import android.media.audiofx.AutomaticGainControl;
import android.media.audiofx.NoiseSuppressor;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import java.io.OutputStream;
import java.util.*;

/**
 * Voice Engine 2.0: Continuous, whisper-friendly dictation with full-utterance
 * partial preservation and real hardware + software DSP noise cancellation.
 *
 * Key fixes over v1:
 *  - Preserves `pendingPartial` across empty onResults, NO_MATCH, SPEECH_TIMEOUT,
 *    network glitches, and manual Stop so spoken words are never silently dropped.
 *  - Recreates SpeechRecognizer cleanly on busy/failed restarts (prevents session-2
 *    silent cutoff bugs common across Samsung/Xiaomi/Oppo/Realme speech services).
 *  - Generous speech & silence windows so natural pauses mid-sentence don't chop audio.
 *  - Real DSP Noise Cancellation pipeline on Android 13+ (API 33+) piped via
 *    EXTRA_AUDIO_SOURCE: VOICE_COMMUNICATION mic + HAL NoiseSuppressor / EchoCanceler /
 *    AGC + 95 Hz 2nd-order Butterworth high-pass rumble filter + adaptive noise-floor
 *    soft-knee gate + whisper-safe soft limiter. Automatically falls back to standard
 *    SpeechRecognizer mic if a device's ASR rejects piped audio sources.
 *  - Ducks background media audio via transient AudioFocus while listening.
 */
public class VoiceEngine {
    public interface Listener {
        void onStateChanged(boolean listening, String status);
        void onRmsLevel(float normalized0to1);
        void onPartialText(String partial);
        void onFinalText(String best, List<String> alternatives);
        void onError(String message, boolean needsPermission);
    }

    private static final int SAMPLE_RATE = 16000;
    private static final int FRAME_SAMPLES = 320; // 20 ms frames at 16 kHz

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
    private final AudioManager audioManager;
    private AudioFocusRequest focusRequest;

    private SpeechRecognizer recognizer;
    private NoiseCancellingPipe ncPipe;
    private boolean userWantsListening = false;
    private boolean isStarting = false;
    private boolean usingNcPipeThisSession = false;
    private boolean ncRejectedByDevice = false;
    private boolean sawSpeechThisSession = false;
    private boolean sawFinalThisSession = false;
    private long sessionStartMs = 0L;
    private int consecutiveRetryErrors = 0;
    private String pendingPartial = "";
    private String activeNcLabel = "";

    public VoiceEngine(Context ctx, Prefs prefs, Listener listener) {
        this.ctx = ctx.getApplicationContext();
        this.prefs = prefs;
        this.listener = listener;
        this.audioManager = (AudioManager) this.ctx.getSystemService(Context.AUDIO_SERVICE);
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

    public boolean isNoiseCancelActive() { return usingNcPipeThisSession; }

    public String getNoiseCancelBadge() {
        if (ncRejectedByDevice) return "HW Mic";
        if (Build.VERSION.SDK_INT >= 33 && prefs.isVoiceNoiseCancel()) return activeNcLabel.isEmpty() ? "NC DSP" : activeNcLabel;
        return prefs.isVoiceNoiseCancel() ? "NC Ready" : "Std Mic";
    }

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
        consecutiveRetryErrors = 0;
        pendingPartial = "";
        requestAudioFocus();
        beginSession(false);
    }

    /** Restarts live session immediately after user changes language mode, Whisper, or NC pill. */
    public void restartWithNewSettings() {
        if (!userWantsListening) return;
        flushPendingPartialAsFinal();
        handler.removeCallbacks(restartRunnable);
        stopNcPipe();
        recreateRecognizerSoon(180L);
    }

    public void stop() {
        userWantsListening = false;
        handler.removeCallbacks(restartRunnable);
        isStarting = false;
        // Stop NC pipe first so EOF signals SpeechRecognizer to finalize the tail.
        stopNcPipe();
        try {
            if (recognizer != null) recognizer.stopListening();
        } catch (Exception ignored) {}
        // Safety fallback: commit any unspoken partial if recognizer never calls onResults within 450ms.
        handler.postDelayed(() -> {
            if (!userWantsListening && !sawFinalThisSession && !pendingPartial.trim().isEmpty()) {
                flushPendingPartialAsFinal();
            }
            abandonAudioFocus();
        }, 450L);
        listener.onRmsLevel(0f);
        listener.onStateChanged(false, "Finishing…");
    }

    public void destroy() {
        userWantsListening = false;
        handler.removeCallbacksAndMessages(null);
        flushPendingPartialAsFinal();
        stopNcPipe();
        resetRecognizer();
        abandonAudioFocus();
    }

    private final Runnable restartRunnable = () -> {
        if (userWantsListening) beginSession(false);
    };

    private void recreateRecognizerSoon(long delayMs) {
        isStarting = false;
        resetRecognizer();
        handler.removeCallbacks(restartRunnable);
        handler.postDelayed(restartRunnable, delayMs);
    }

    private void resetRecognizer() {
        try {
            if (recognizer != null) {
                recognizer.cancel();
                recognizer.destroy();
            }
        } catch (Exception ignored) {}
        recognizer = null;
    }

    private void stopNcPipe() {
        NoiseCancellingPipe p = ncPipe;
        ncPipe = null;
        usingNcPipeThisSession = false;
        if (p != null) p.stop();
    }

    private void flushPendingPartialAsFinal() {
        String text = pendingPartial == null ? "" : pendingPartial.trim();
        pendingPartial = "";
        if (!text.isEmpty()) {
            sawFinalThisSession = true;
            listener.onFinalText(text, Collections.emptyList());
        }
    }

    private void requestAudioFocus() {
        if (audioManager == null) return;
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                focusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build())
                    .setOnAudioFocusChangeListener(focusChange -> {})
                    .build();
                audioManager.requestAudioFocus(focusRequest);
            } else {
                audioManager.requestAudioFocus(null, AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK);
            }
        } catch (Exception ignored) {}
    }

    private void abandonAudioFocus() {
        if (audioManager == null) return;
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && focusRequest != null) {
                audioManager.abandonAudioFocusRequest(focusRequest);
                focusRequest = null;
            }
        } catch (Exception ignored) {}
    }

    private void beginSession(boolean forceStandardMic) {
        if (isStarting || !userWantsListening) return;
        isStarting = true;
        sawSpeechThisSession = false;
        sawFinalThisSession = false;
        pendingPartial = "";
        sessionStartMs = System.currentTimeMillis();
        stopNcPipe();

        try {
            if (recognizer == null) {
                recognizer = SpeechRecognizer.createSpeechRecognizer(ctx);
                recognizer.setRecognitionListener(recListener);
            }
            boolean whisper = prefs.isWhisperMode();
            boolean wantNc = !forceStandardMic && prefs.isVoiceNoiseCancel() && !ncRejectedByDevice;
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
            if ("hinglish".equals(mode)) {
                intent.putExtra("android.speech.extra.EXTRA_ADDITIONAL_LANGUAGES", new String[]{"hi-IN", "en-IN"});
            } else {
                intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, locale);
            }
            intent.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, ctx.getPackageName());
            intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
            intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5);
            intent.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false);
            // Generous speech & silence windows so natural pauses mid-sentence never cut off speech.
            intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, whisper ? 8000L : 5000L);
            intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, whisper ? 4800L : 3200L);
            intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, whisper ? 4000L : 2500L);

            if (Build.VERSION.SDK_INT >= 33) {
                ArrayList<String> bias = new ArrayList<>();
                if ("hinglish".equals(mode) || "hi".equals(mode)) {
                    Collections.addAll(bias, HinglishFlowEngine.BIAS_PHRASES);
                }
                for (String uw : prefs.getUserWords("en")) {
                    if (bias.size() >= 100) break;
                    if (!bias.contains(uw)) bias.add(uw);
                }
                String active = prefs.getActiveLang();
                if (!"en".equals(active)) {
                    for (String uw : prefs.getUserWords(active)) {
                        if (bias.size() >= 100) break;
                        if (!bias.contains(uw)) bias.add(uw);
                    }
                }
                if (!bias.isEmpty()) {
                    intent.putStringArrayListExtra(RecognizerIntent.EXTRA_BIASING_STRINGS, bias);
                }

                // Real DSP Noise Cancellation audio pipe on Android 13+
                if (wantNc) {
                    NoiseCancellingPipe pipe = new NoiseCancellingPipe(whisper, rmsNorm ->
                        handler.post(() -> {
                            if (userWantsListening && usingNcPipeThisSession) {
                                listener.onRmsLevel(rmsNorm);
                            }
                        }));
                    ParcelFileDescriptor readFd = pipe.start();
                    if (readFd != null) {
                        ncPipe = pipe;
                        usingNcPipeThisSession = true;
                        activeNcLabel = pipe.getFeatureLabel();
                        intent.putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, readFd);
                        intent.putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, AudioFormat.ENCODING_PCM_16BIT);
                        intent.putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1);
                        intent.putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, SAMPLE_RATE);
                    } else {
                        activeNcLabel = "Std Mic";
                    }
                } else {
                    activeNcLabel = "Std Mic";
                }
            } else {
                activeNcLabel = prefs.isVoiceNoiseCancel() ? "OS Mic" : "Std Mic";
            }

            String ncTag = usingNcPipeThisSession ? (" · " + activeNcLabel) : "";
            String badge = modeLabel(mode) + " · " + locale + ncTag;
            listener.onStateChanged(true, whisper
                ? "Whisper + Flow · Listening (" + badge + ")…"
                : "Listening (" + badge + ")…");
            recognizer.startListening(intent);
        } catch (Exception e) {
            stopNcPipe();
            isStarting = false;
            if (!forceStandardMic && prefs.isVoiceNoiseCancel() && !ncRejectedByDevice) {
                ncRejectedByDevice = true;
                beginSession(true);
                return;
            }
            listener.onError("Voice error: " + e.getMessage(), false);
        }
    }

    private void scheduleRestart(long delayMs, boolean recreate) {
        if (!userWantsListening || !prefs.isContinuousVoice()) {
            userWantsListening = false;
            stopNcPipe();
            abandonAudioFocus();
            listener.onRmsLevel(0f);
            listener.onStateChanged(false, "Done · Tap Mic to speak again");
            return;
        }
        if (recreate) {
            recreateRecognizerSoon(delayMs);
        } else {
            handler.removeCallbacks(restartRunnable);
            handler.postDelayed(restartRunnable, delayMs);
        }
    }

    private final RecognitionListener recListener = new RecognitionListener() {
        @Override public void onReadyForSpeech(Bundle params) {
            isStarting = false;
            String modeTag = usingNcPipeThisSession ? (activeNcLabel + " · ") : "";
            listener.onStateChanged(true, prefs.isWhisperMode()
                ? modeTag + "Speak or whisper softly… listening"
                : modeTag + "Ready · Speak now");
        }

        @Override public void onBeginningOfSpeech() {
            sawSpeechThisSession = true;
            listener.onStateChanged(true, usingNcPipeThisSession ? "Noise cancelled · Hearing you…" : "Hearing you…");
        }

        @Override public void onRmsChanged(float rmsdB) {
            // When NC pipe is running, post-DSP RMS drives the meter more accurately.
            if (usingNcPipeThisSession) return;
            float gain = prefs.isWhisperMode() ? 1.55f : 1.0f;
            float norm = ((rmsdB + 2.5f) / 10.5f) * gain;
            if (norm < 0f) norm = 0f;
            if (norm > 1f) norm = 1f;
            listener.onRmsLevel(norm);
        }

        @Override public void onBufferReceived(byte[] buffer) {}

        @Override public void onEndOfSpeech() {
            isStarting = false;
            stopNcPipe();
            listener.onStateChanged(true, "Transcribing full sentence…");
        }

        @Override public void onError(int error) {
            isStarting = false;
            long elapsed = System.currentTimeMillis() - sessionStartMs;
            boolean hadNc = usingNcPipeThisSession;
            stopNcPipe();
            listener.onRmsLevel(0f);

            // Always preserve any words heard in partial results before the error cut us off!
            if (!pendingPartial.trim().isEmpty()) {
                flushPendingPartialAsFinal();
            }

            if (!userWantsListening) {
                listener.onStateChanged(false, "Stopped · Tap Mic to speak or whisper");
                abandonAudioFocus();
                return;
            }

            // If piped NC audio source was rejected immediately with no speech, fall back seamlessly!
            if (hadNc && !sawSpeechThisSession && elapsed < 2200L
                    && (error == SpeechRecognizer.ERROR_CLIENT
                    || error == SpeechRecognizer.ERROR_AUDIO
                    || error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY
                    || error == SpeechRecognizer.ERROR_SERVER)) {
                ncRejectedByDevice = true;
                activeNcLabel = "HW Mic";
                listener.onStateChanged(true, "Switching to hardware mic…");
                recreateRecognizerSoon(180L);
                return;
            }

            switch (error) {
                case SpeechRecognizer.ERROR_NO_MATCH:
                case SpeechRecognizer.ERROR_SPEECH_TIMEOUT:
                    consecutiveRetryErrors = 0;
                    listener.onStateChanged(true, "Still listening closely…");
                    // Recreate cleanly if repeated empty timeouts happen so Android ASR stays responsive.
                    scheduleRestart(200L, true);
                    break;
                case SpeechRecognizer.ERROR_RECOGNIZER_BUSY:
                    scheduleRestart(420L, true);
                    break;
                case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS:
                    userWantsListening = false;
                    abandonAudioFocus();
                    listener.onError("Mic permission denied — tap Grant Mic", true);
                    break;
                case SpeechRecognizer.ERROR_AUDIO:
                case SpeechRecognizer.ERROR_NETWORK:
                case SpeechRecognizer.ERROR_NETWORK_TIMEOUT:
                    if (consecutiveRetryErrors < 2) {
                        consecutiveRetryErrors++;
                        listener.onStateChanged(true, "Reconnecting mic (" + consecutiveRetryErrors + "/2)…");
                        recreateRecognizerSoon(450L);
                    } else {
                        consecutiveRetryErrors = 0;
                        userWantsListening = false;
                        abandonAudioFocus();
                        listener.onStateChanged(false, "Network/audio glitch — tap Mic to retry");
                    }
                    break;
                default:
                    scheduleRestart(320L, true);
                    break;
            }
        }

        @Override public void onResults(Bundle results) {
            isStarting = false;
            consecutiveRetryErrors = 0;
            stopNcPipe();
            ArrayList<String> list = results != null
                ? results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION) : null;
            if (list != null && !list.isEmpty() && list.get(0) != null && !list.get(0).trim().isEmpty()) {
                String best = list.get(0);
                // If partial text captured significantly MORE words than truncated final, prefer the fuller partial.
                String p = pendingPartial.trim();
                if (!p.isEmpty() && wordCount(p) > wordCount(best) + 2
                        && p.toLowerCase(Locale.ROOT).startsWith(best.trim().toLowerCase(Locale.ROOT).substring(0, Math.min(8, best.trim().length())))) {
                    best = p;
                }
                pendingPartial = "";
                sawFinalThisSession = true;
                List<String> alts = list.size() > 1 ? list.subList(1, Math.min(5, list.size())) : Collections.emptyList();
                listener.onFinalText(best, alts);
            } else if (!pendingPartial.trim().isEmpty()) {
                flushPendingPartialAsFinal();
            }

            if (userWantsListening && prefs.isContinuousVoice()) {
                scheduleRestart(220L, true);
            } else {
                userWantsListening = false;
                abandonAudioFocus();
                listener.onRmsLevel(0f);
                listener.onStateChanged(false, "Done · Tap Mic to dictate again");
            }
        }

        @Override public void onPartialResults(Bundle partialResults) {
            ArrayList<String> list = partialResults != null
                ? partialResults.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION) : null;
            if (list != null && !list.isEmpty()) {
                String p = list.get(0);
                if (p != null && !p.trim().isEmpty()) {
                    sawSpeechThisSession = true;
                    // Never overwrite a longer partial with an empty/shrunk flicker frame.
                    if (pendingPartial.isEmpty() || p.trim().length() >= pendingPartial.length() - 4) {
                        pendingPartial = p.trim();
                    }
                    listener.onPartialText(pendingPartial);
                }
            }
        }

        @Override public void onEvent(int eventType, Bundle params) {}
    };

    private static int wordCount(String s) {
        if (s == null || s.trim().isEmpty()) return 0;
        return s.trim().split("\\s+").length;
    }

    /**
     * Real-time 16 kHz mono PCM noise-cancellation pipeline using Android hardware AudioEffects
     * plus a 95 Hz 2nd-order Butterworth high-pass filter, adaptive noise-floor soft-knee gate,
     * and whisper-safe soft limiter.
     */
    private static class NoiseCancellingPipe {
        interface RmsCallback { void onRms(float norm0to1); }

        private final boolean whisperBoost;
        private final RmsCallback rmsCallback;
        private volatile boolean running = false;
        private Thread worker;
        private ParcelFileDescriptor writeFd;
        private ParcelFileDescriptor readFd;
        private AudioRecord recorder;
        private NoiseSuppressor ns;
        private AcousticEchoCanceler aec;
        private AutomaticGainControl agc;
        private String featureLabel = "DSP NC";

        // 2nd-order Butterworth high-pass filter at fc = 95 Hz, fs = 16000 Hz
        private final float b0, b1, b2, a1, a2;
        private float x1 = 0f, x2 = 0f, y1 = 0f, y2 = 0f;

        NoiseCancellingPipe(boolean whisperBoost, RmsCallback rmsCallback) {
            this.whisperBoost = whisperBoost;
            this.rmsCallback = rmsCallback;
            double fc = 95.0;
            double w0 = 2.0 * Math.PI * fc / SAMPLE_RATE;
            double cosW = Math.cos(w0);
            double sinW = Math.sin(w0);
            double alpha = sinW / Math.sqrt(2.0);
            double a0 = 1.0 + alpha;
            this.b0 = (float) (((1.0 + cosW) / 2.0) / a0);
            this.b1 = (float) (-(1.0 + cosW) / a0);
            this.b2 = (float) (((1.0 + cosW) / 2.0) / a0);
            this.a1 = (float) ((-2.0 * cosW) / a0);
            this.a2 = (float) ((1.0 - alpha) / a0);
        }

        String getFeatureLabel() { return featureLabel; }

        ParcelFileDescriptor start() {
            try {
                int minBuf = AudioRecord.getMinBufferSize(
                    SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
                if (minBuf <= 0) return null;
                int recBuf = Math.max(minBuf * 2, FRAME_SAMPLES * 8);

                recorder = createAudioRecord(MediaRecorder.AudioSource.VOICE_COMMUNICATION, recBuf);
                if (recorder == null) {
                    recorder = createAudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, recBuf);
                }
                if (recorder == null) return null;

                int sessionId = recorder.getAudioSessionId();
                boolean hwNs = false;
                if (NoiseSuppressor.isAvailable()) {
                    try {
                        ns = NoiseSuppressor.create(sessionId);
                        if (ns != null) { ns.setEnabled(true); hwNs = true; }
                    } catch (Throwable ignored) {}
                }
                if (AcousticEchoCanceler.isAvailable()) {
                    try {
                        aec = AcousticEchoCanceler.create(sessionId);
                        if (aec != null) aec.setEnabled(true);
                    } catch (Throwable ignored) {}
                }
                if (AutomaticGainControl.isAvailable()) {
                    try {
                        agc = AutomaticGainControl.create(sessionId);
                        if (agc != null) agc.setEnabled(true);
                    } catch (Throwable ignored) {}
                }
                featureLabel = hwNs ? "NC+HAL" : "NC DSP";

                ParcelFileDescriptor[] pipe = ParcelFileDescriptor.createPipe();
                readFd = pipe[0];
                writeFd = pipe[1];
                running = true;
                recorder.startRecording();

                worker = new Thread(this::pumpLoop, "tw-voice-nc");
                worker.setDaemon(true);
                worker.start();
                return readFd;
            } catch (Throwable t) {
                stop();
                return null;
            }
        }

        private AudioRecord createAudioRecord(int source, int bufSize) {
            try {
                AudioRecord rec = new AudioRecord(
                    source, SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT, bufSize);
                if (rec.getState() == AudioRecord.STATE_INITIALIZED) return rec;
                rec.release();
            } catch (Throwable ignored) {}
            return null;
        }

        private void pumpLoop() {
            short[] pcm = new short[FRAME_SAMPLES];
            byte[] outBytes = new byte[FRAME_SAMPLES * 2];
            float noiseFloor = 220f;
            float smoothGain = 1.0f;
            long lastMeterMs = 0L;

            try (OutputStream out = new ParcelFileDescriptor.AutoCloseOutputStream(writeFd)) {
                while (running) {
                    int n = recorder.read(pcm, 0, FRAME_SAMPLES);
                    if (n <= 0) continue;

                    // 1. High-pass filter to kill fan/AC/wind/traffic rumble (< 95 Hz)
                    double sumSq = 0.0;
                    float[] hp = new float[n];
                    for (int i = 0; i < n; i++) {
                        float x = pcm[i];
                        float y = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2;
                        x2 = x1; x1 = x;
                        y2 = y1; y1 = y;
                        hp[i] = y;
                        sumSq += y * y;
                    }
                    float rms = (float) Math.sqrt(sumSq / n);

                    // 2. Adaptive noise-floor tracker (tracks steady ambient noise without rising during speech)
                    if (rms < noiseFloor * 1.45f) {
                        noiseFloor = noiseFloor * 0.92f + rms * 0.08f;
                    } else {
                        noiseFloor = noiseFloor * 0.996f + rms * 0.004f;
                    }
                    if (noiseFloor < 45f) noiseFloor = 45f;
                    if (noiseFloor > 2600f) noiseFloor = 2600f;

                    // 3. Soft-knee noise suppressor + whisper-safe speech gain
                    float speechThresh = noiseFloor * (whisperBoost ? 1.55f : 2.15f);
                    float targetGain;
                    if (rms < speechThresh) {
                        // Smoothly attenuate background noise (up to ~16 dB), never hard-chop to zero.
                        float ratio = Math.max(0f, rms / Math.max(1f, speechThresh));
                        targetGain = 0.16f + 0.84f * ratio * ratio;
                    } else {
                        // Gentle speech boost for whispers/soft speech
                        float desiredRms = whisperBoost ? 4600f : 3400f;
                        targetGain = Math.min(whisperBoost ? 3.2f : 2.0f, Math.max(0.85f, desiredRms / Math.max(1f, rms)));
                    }
                    float coeff = targetGain > smoothGain ? 0.35f : 0.12f; // fast attack, smooth release
                    smoothGain = smoothGain * (1f - coeff) + targetGain * coeff;

                    // 4. Apply gain + soft-knee limiter -> little-endian PCM16 bytes
                    double outSq = 0.0;
                    for (int i = 0; i < n; i++) {
                        float v = hp[i] * smoothGain;
                        // Soft saturation above ±22000 prevents clipping harshness
                        if (v > 22000f) v = 22000f + (float) (Math.tanh((v - 22000f) / 10000f) * 9500f);
                        else if (v < -22000f) v = -22000f + (float) (Math.tanh((v + 22000f) / 10000f) * 9500f);
                        int iv = Math.max(-32768, Math.min(32767, Math.round(v)));
                        outBytes[i * 2] = (byte) (iv & 0xFF);
                        outBytes[i * 2 + 1] = (byte) ((iv >> 8) & 0xFF);
                        outSq += iv * iv;
                    }
                    out.write(outBytes, 0, n * 2);

                    long now = System.currentTimeMillis();
                    if (now - lastMeterMs >= 65L && rmsCallback != null) {
                        lastMeterMs = now;
                        float outRms = (float) Math.sqrt(outSq / n);
                        float norm = Math.max(0f, Math.min(1f, (outRms - 180f) / 4800f));
                        if (rms < speechThresh) norm *= 0.25f;
                        rmsCallback.onRms(norm);
                    }
                }
            } catch (Throwable ignored) {
                // Pipe closed by SpeechRecognizer or stop()
            } finally {
                releaseHardware();
            }
        }

        void stop() {
            running = false;
            try { if (recorder != null) recorder.stop(); } catch (Throwable ignored) {}
            try { if (writeFd != null) writeFd.close(); } catch (Throwable ignored) {}
            writeFd = null;
            Thread t = worker;
            worker = null;
            if (t != null && t != Thread.currentThread()) {
                try { t.join(250L); } catch (InterruptedException ignored) {}
            }
            try { if (readFd != null) readFd.close(); } catch (Throwable ignored) {}
            readFd = null;
            releaseHardware();
        }

        private void releaseHardware() {
            try { if (ns != null) { ns.release(); ns = null; } } catch (Throwable ignored) {}
            try { if (aec != null) { aec.release(); aec = null; } } catch (Throwable ignored) {}
            try { if (agc != null) { agc.release(); agc = null; } } catch (Throwable ignored) {}
            try { if (recorder != null) { recorder.release(); recorder = null; } } catch (Throwable ignored) {}
        }
    }
}
