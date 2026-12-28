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
 * Voice Engine 2.1: Reliable continuous dictation with session-token race safety,
 * native OS mic default (best accuracy/beamforming on Android 12-16), and opt-in
 * DSP noise cancellation pipe with 120 ms pre-roll ring buffer.
 *
 * Key fixes in v2.8.0:
 *  - Defaults to the device's native OS/Google mic pipeline (`voice_dsp_nc = false`)
 *    instead of forcing `VOICE_COMMUNICATION` telephony band-limiting.
 *  - Guards all RecognitionListener callbacks with `sessionToken` so late callbacks
 *    from cancelled/restarted sessions can never double-commit text or clobber state.
 *  - Reuses the bound SpeechRecognizer across normal `onResults()` and short
 *    `NO_MATCH`/`SPEECH_TIMEOUT` gaps (only recreates on busy/client/audio/network
 *    errors or 3+ consecutive empty timeouts) to eliminate dead mic windows.
 *  - Upgrades optional `DSP NC` pipe: `VOICE_RECOGNITION` primary source, gentler
 *    80 Hz Butterworth HPF, 120 ms pre-roll ring buffer (preserves soft word onsets),
 *    gentler `0.45f` noise-floor attenuation, and EOF-only close inside `onEndOfSpeech()`
 *    so SpeechRecognizer drains tail PCM before `readFd` closes.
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
    private static final int PREROLL_FRAMES = 6;  // 120 ms ring buffer to protect word onsets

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
    private SessionListener activeListener;
    private NoiseCancellingPipe ncPipe;
    private volatile int sessionToken = 0;
    private boolean userWantsListening = false;
    private boolean isStarting = false;
    private boolean usingNcPipeThisSession = false;
    private boolean ncRejectedByDevice = false;
    private boolean sawSpeechThisSession = false;
    private boolean sawFinalThisSession = false;
    private long sessionStartMs = 0L;
    private int consecutiveRetryErrors = 0;
    private int consecutiveEmptyTimeouts = 0;
    private String pendingPartial = "";
    private String activeNcLabel = "OS Mic";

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
        if (ncRejectedByDevice) return "OS Mic";
        if (Build.VERSION.SDK_INT >= 33 && prefs.isVoiceDspNc()) {
            return activeNcLabel.isEmpty() ? "DSP NC" : activeNcLabel;
        }
        return prefs.isVoiceDspNc() ? "DSP NC (API33+)" : "OS Mic";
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
        consecutiveEmptyTimeouts = 0;
        pendingPartial = "";
        requestAudioFocus();
        beginSession(false);
    }

    /** Restarts live session immediately after user changes language mode, Whisper, or DSP NC pill. */
    public void restartWithNewSettings() {
        if (!userWantsListening) return;
        // Bump token FIRST so the torn-down session's late onResults cannot duplicate-commit pendingPartial.
        sessionToken++;
        flushPendingPartialAsFinal();
        handler.removeCallbacks(restartRunnable);
        stopNcPipe();
        recreateRecognizerSoon(160L);
    }

    public void stop() {
        userWantsListening = false;
        handler.removeCallbacks(restartRunnable);
        isStarting = false;
        final int stopToken = sessionToken;
        // Close only writeFd (EOF) so SpeechRecognizer finishes decoding any tail PCM in readFd.
        signalNcPipeEof();
        try {
            if (recognizer != null) recognizer.stopListening();
        } catch (Exception ignored) {}
        // Safety fallback: commit any unspoken partial if recognizer never emits onResults within 480ms.
        handler.postDelayed(() -> {
            if (!userWantsListening && sessionToken == stopToken) {
                stopNcPipe();
                if (!sawFinalThisSession && !pendingPartial.trim().isEmpty()) {
                    flushPendingPartialAsFinal();
                }
                abandonAudioFocus();
            }
        }, 480L);
        listener.onRmsLevel(0f);
        listener.onStateChanged(false, "Finishing…");
    }

    public void destroy() {
        userWantsListening = false;
        sessionToken++;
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
        sessionToken++;
        activeListener = null;
        try {
            if (recognizer != null) {
                recognizer.cancel();
                recognizer.destroy();
            }
        } catch (Exception ignored) {}
        recognizer = null;
    }

    private void signalNcPipeEof() {
        NoiseCancellingPipe p = ncPipe;
        if (p != null) p.signalEof();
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
        final int myToken = ++sessionToken;
        sawSpeechThisSession = false;
        sawFinalThisSession = false;
        pendingPartial = "";
        sessionStartMs = System.currentTimeMillis();
        stopNcPipe();

        try {
            if (recognizer == null) {
                recognizer = SpeechRecognizer.createSpeechRecognizer(ctx);
                activeListener = new SessionListener(myToken);
                recognizer.setRecognitionListener(activeListener);
            } else if (activeListener != null) {
                activeListener.token = myToken;
            }
            boolean whisper = prefs.isWhisperMode();
            boolean wantNc = !forceStandardMic && prefs.isVoiceDspNc() && !ncRejectedByDevice;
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
            // Generous speech & silence windows so natural pauses mid-sentence never chop speech.
            intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, whisper ? 10000L : 6500L);
            intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, whisper ? 5000L : 3400L);
            intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, whisper ? 4200L : 2600L);

            if (Build.VERSION.SDK_INT >= 33) {
                ArrayList<String> bias = new ArrayList<>();
                if ("hinglish".equals(mode) || "hi".equals(mode) || "en".equals(mode)) {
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

                // Opt-in DSP Noise Cancellation pipe on Android 13+
                if (wantNc) {
                    NoiseCancellingPipe pipe = new NoiseCancellingPipe(whisper, rmsNorm ->
                        handler.post(() -> {
                            if (userWantsListening && usingNcPipeThisSession && sessionToken == myToken) {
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
                        activeNcLabel = "OS Mic";
                    }
                } else {
                    activeNcLabel = "OS Mic";
                }
            } else {
                activeNcLabel = "OS Mic";
            }

            String badge = modeLabel(mode) + " · " + locale + " · " + activeNcLabel;
            listener.onStateChanged(true, whisper
                ? "Whisper + Flow · Listening (" + badge + ")…"
                : "Listening (" + badge + ")…");
            recognizer.startListening(intent);
        } catch (Exception e) {
            stopNcPipe();
            isStarting = false;
            if (!forceStandardMic && prefs.isVoiceDspNc() && !ncRejectedByDevice) {
                ncRejectedByDevice = true;
                activeNcLabel = "OS Mic";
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

    private final class SessionListener implements RecognitionListener {
        volatile int token;

        SessionListener(int token) {
            this.token = token;
        }

        private boolean stale() {
            return token != sessionToken;
        }

        @Override public void onReadyForSpeech(Bundle params) {
            if (stale()) return;
            isStarting = false;
            listener.onStateChanged(true, prefs.isWhisperMode()
                ? activeNcLabel + " · Speak or whisper softly…"
                : activeNcLabel + " · Ready · Speak now");
        }

        @Override public void onBeginningOfSpeech() {
            if (stale()) return;
            sawSpeechThisSession = true;
            listener.onStateChanged(true, usingNcPipeThisSession ? "DSP NC active · Hearing you…" : "Hearing you…");
        }

        @Override public void onRmsChanged(float rmsdB) {
            if (stale() || usingNcPipeThisSession) return;
            float gain = prefs.isWhisperMode() ? 1.50f : 1.0f;
            float norm = ((rmsdB + 2.5f) / 10.5f) * gain;
            if (norm < 0f) norm = 0f;
            if (norm > 1f) norm = 1f;
            listener.onRmsLevel(norm);
        }

        @Override public void onBufferReceived(byte[] buffer) {}

        @Override public void onEndOfSpeech() {
            if (stale()) return;
            isStarting = false;
            // Close ONLY writeFd so EOF flushes SpeechRecognizer cleanly; readFd stays open until onResults/onError!
            signalNcPipeEof();
            listener.onStateChanged(true, "Transcribing full sentence…");
        }

        @Override public void onError(int error) {
            if (stale()) return;
            isStarting = false;
            long elapsed = System.currentTimeMillis() - sessionStartMs;
            boolean hadNc = usingNcPipeThisSession;
            stopNcPipe();
            listener.onRmsLevel(0f);

            // Preserve any words captured in partial results before the error cut us off.
            if (!pendingPartial.trim().isEmpty()) {
                flushPendingPartialAsFinal();
            }

            if (!userWantsListening) {
                listener.onStateChanged(false, "Stopped · Tap Mic to speak or whisper");
                abandonAudioFocus();
                return;
            }

            // If optional DSP NC pipe was rejected quickly with no speech, fall back seamlessly to OS Mic.
            if (hadNc && !sawSpeechThisSession && elapsed < 2500L
                    && (error == SpeechRecognizer.ERROR_CLIENT
                    || error == SpeechRecognizer.ERROR_AUDIO
                    || error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY
                    || error == SpeechRecognizer.ERROR_SERVER)) {
                ncRejectedByDevice = true;
                activeNcLabel = "OS Mic";
                listener.onStateChanged(true, "Switching to OS Mic…");
                recreateRecognizerSoon(160L);
                return;
            }

            switch (error) {
                case SpeechRecognizer.ERROR_NO_MATCH:
                case SpeechRecognizer.ERROR_SPEECH_TIMEOUT:
                    consecutiveRetryErrors = 0;
                    consecutiveEmptyTimeouts++;
                    listener.onStateChanged(true, "Still listening closely…");
                    // Reuse recognizer for instant restarts; only recreate after 3 consecutive empty timeouts.
                    boolean shouldRecreate = consecutiveEmptyTimeouts >= 3;
                    if (shouldRecreate) consecutiveEmptyTimeouts = 0;
                    scheduleRestart(shouldRecreate ? 220L : 140L, shouldRecreate);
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
                        recreateRecognizerSoon(420L);
                    } else {
                        consecutiveRetryErrors = 0;
                        userWantsListening = false;
                        abandonAudioFocus();
                        listener.onStateChanged(false, "Network/audio glitch — tap Mic to retry");
                    }
                    break;
                default:
                    scheduleRestart(300L, true);
                    break;
            }
        }

        @Override public void onResults(Bundle results) {
            if (stale()) return;
            isStarting = false;
            consecutiveRetryErrors = 0;
            consecutiveEmptyTimeouts = 0;
            stopNcPipe();
            ArrayList<String> list = results != null
                ? results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION) : null;
            if (list != null && !list.isEmpty() && list.get(0) != null && !list.get(0).trim().isEmpty()) {
                String best = list.get(0);
                // If partial text captured significantly MORE words than a truncated final, keep the fuller partial.
                String p = pendingPartial.trim();
                String bt = best.trim();
                if (!p.isEmpty() && wordCount(p) > wordCount(bt) + 2
                        && p.toLowerCase(Locale.ROOT).startsWith(bt.toLowerCase(Locale.ROOT).substring(0, Math.min(8, bt.length())))) {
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
                // Reuse bound recognizer to avoid dead mic gaps between sentences!
                scheduleRestart(140L, false);
            } else {
                userWantsListening = false;
                abandonAudioFocus();
                listener.onRmsLevel(0f);
                listener.onStateChanged(false, "Done · Tap Mic to dictate again");
            }
        }

        @Override public void onPartialResults(Bundle partialResults) {
            if (stale()) return;
            ArrayList<String> list = partialResults != null
                ? partialResults.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION) : null;
            if (list != null && !list.isEmpty()) {
                String p = list.get(0);
                if (p != null && !p.trim().isEmpty()) {
                    sawSpeechThisSession = true;
                    String pt = p.trim();
                    if (pendingPartial.isEmpty() || pt.length() >= pendingPartial.length() - 4) {
                        pendingPartial = pt;
                    }
                    listener.onPartialText(pendingPartial);
                }
            }
        }

        @Override public void onEvent(int eventType, Bundle params) {}
    }

    private static int wordCount(String s) {
        if (s == null || s.trim().isEmpty()) return 0;
        return s.trim().split("\\s+").length;
    }

    /**
     * Opt-in 16 kHz mono PCM noise-cancellation pipeline (API 33+):
     *  - VOICE_RECOGNITION primary mic (full bandwidth, no telephony crush)
     *  - Hardware NoiseSuppressor / AcousticEchoCanceler / AGC when available
     *  - 80 Hz 2nd-order Butterworth high-pass rumble filter
     *  - 120 ms pre-roll ring buffer (prevents clipping quiet initial consonants!)
     *  - Gentle 0.45f noise-floor soft-knee gate + whisper-safe soft limiter
     */
    private static class NoiseCancellingPipe {
        interface RmsCallback { void onRms(float norm0to1); }

        private final boolean whisperBoost;
        private final RmsCallback rmsCallback;
        private volatile boolean running = false;
        private volatile boolean eofSignaled = false;
        private Thread worker;
        private ParcelFileDescriptor writeFd;
        private ParcelFileDescriptor readFd;
        private AudioRecord recorder;
        private NoiseSuppressor ns;
        private AcousticEchoCanceler aec;
        private AutomaticGainControl agc;
        private String featureLabel = "DSP NC";

        // 2nd-order Butterworth high-pass filter at fc = 80 Hz, fs = 16000 Hz
        private final float b0, b1, b2, a1, a2;
        private float x1 = 0f, x2 = 0f, y1 = 0f, y2 = 0f;

        NoiseCancellingPipe(boolean whisperBoost, RmsCallback rmsCallback) {
            this.whisperBoost = whisperBoost;
            this.rmsCallback = rmsCallback;
            double fc = 80.0;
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

                recorder = createAudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, recBuf);
                if (recorder == null) {
                    recorder = createAudioRecord(MediaRecorder.AudioSource.VOICE_COMMUNICATION, recBuf);
                }
                if (recorder == null) {
                    recorder = createAudioRecord(MediaRecorder.AudioSource.MIC, recBuf);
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
                featureLabel = hwNs ? "DSP+HAL" : "DSP NC";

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
            // True 120 ms lookahead FIFO (every frame is written to `out` EXACTLY ONCE — zero audio duplication!).
            float[][] ringHp = new float[PREROLL_FRAMES][];
            float[] ringRms = new float[PREROLL_FRAMES];
            int ringHead = 0;
            int ringCount = 0;
            boolean inSpeech = false;
            int hangFrames = 0;

            float noiseFloor = 180f;
            float smoothGain = 0.85f;
            long lastMeterMs = 0L;

            try (OutputStream out = new ParcelFileDescriptor.AutoCloseOutputStream(writeFd)) {
                while (running) {
                    int n = recorder.read(pcm, 0, FRAME_SAMPLES);
                    if (n <= 0) continue;

                    // 1. Gentler 80 Hz high-pass filter removes fan/AC/wind rumble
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

                    // 2. Adaptive noise-floor tracker
                    if (rms < noiseFloor * 1.40f) {
                        noiseFloor = noiseFloor * 0.92f + rms * 0.08f;
                    } else {
                        noiseFloor = noiseFloor * 0.996f + rms * 0.004f;
                    }
                    if (noiseFloor < 40f) noiseFloor = 40f;
                    if (noiseFloor > 2400f) noiseFloor = 2400f;

                    float speechThresh = noiseFloor * (whisperBoost ? 1.25f : 1.40f);
                    boolean isSpeech = rms >= speechThresh;

                    if (isSpeech) {
                        hangFrames = 14; // ~280 ms hangover protects quiet word endings
                        inSpeech = true;
                    } else if (hangFrames > 0) {
                        hangFrames--;
                    } else {
                        inSpeech = false;
                    }

                    // 3. Push current frame into lookahead FIFO
                    if (ringCount < PREROLL_FRAMES) {
                        int tail = (ringHead + ringCount) % PREROLL_FRAMES;
                        ringHp[tail] = hp;
                        ringRms[tail] = rms;
                        ringCount++;
                        continue;
                    }
                    float[] emitHp = ringHp[ringHead];
                    float emitRms = ringRms[ringHead];
                    ringHp[ringHead] = hp;
                    ringRms[ringHead] = rms;
                    ringHead = (ringHead + 1) % PREROLL_FRAMES;

                    // Because `inSpeech` already looks 120 ms ahead into the future, quiet consonant onsets
                    // leaving the FIFO receive full speech gain right away!
                    float targetGain;
                    if (inSpeech) {
                        float desiredRms = whisperBoost ? 4200f : 3200f;
                        float refRms = Math.max(emitRms, rms * 0.6f);
                        targetGain = Math.min(whisperBoost ? 2.8f : 1.9f, Math.max(0.90f, desiredRms / Math.max(1f, refRms)));
                    } else {
                        float ratio = Math.max(0f, emitRms / Math.max(1f, speechThresh));
                        targetGain = 0.45f + 0.55f * ratio * ratio;
                    }
                    float coeff = targetGain > smoothGain ? 0.42f : 0.14f;
                    smoothGain = smoothGain * (1f - coeff) + targetGain * coeff;

                    double outSq = writePcm(out, emitHp, emitHp.length, smoothGain, outBytes);

                    long now = System.currentTimeMillis();
                    if (now - lastMeterMs >= 65L && rmsCallback != null) {
                        lastMeterMs = now;
                        float outRms = (float) Math.sqrt(outSq / Math.max(1, emitHp.length));
                        float norm = Math.max(0f, Math.min(1f, (outRms - 180f) / 4800f));
                        if (!inSpeech) norm *= 0.30f;
                        rmsCallback.onRms(norm);
                    }
                }
                // Flush remaining lookahead frames on clean EOF so the tail syllable isn't lost.
                for (int k = 0; k < ringCount; k++) {
                    int slot = (ringHead + k) % PREROLL_FRAMES;
                    float[] emitHp = ringHp[slot];
                    if (emitHp != null) {
                        writePcm(out, emitHp, emitHp.length, Math.max(0.85f, smoothGain), outBytes);
                    }
                }
            } catch (Throwable ignored) {
                // Pipe closed by SpeechRecognizer or stop()
            } finally {
                releaseHardware();
            }
        }

        private static double writePcm(OutputStream out, float[] hp, int n, float gain, byte[] outBytes) throws Exception {
            double outSq = 0.0;
            for (int i = 0; i < n; i++) {
                float v = hp[i] * gain;
                if (v > 22000f) v = 22000f + (float) (Math.tanh((v - 22000f) / 10000f) * 9500f);
                else if (v < -22000f) v = -22000f + (float) (Math.tanh((v + 22000f) / 10000f) * 9500f);
                int iv = Math.max(-32768, Math.min(32767, Math.round(v)));
                outBytes[i * 2] = (byte) (iv & 0xFF);
                outBytes[i * 2 + 1] = (byte) ((iv >> 8) & 0xFF);
                outSq += iv * iv;
            }
            out.write(outBytes, 0, n * 2);
            return outSq;
        }

        /** Closes only writeFd (EOF) and stops AudioRecord so SpeechRecognizer drains tail PCM from readFd. */
        void signalEof() {
            if (eofSignaled) return;
            eofSignaled = true;
            running = false;
            try { if (recorder != null) recorder.stop(); } catch (Throwable ignored) {}
            try { if (writeFd != null) writeFd.close(); } catch (Throwable ignored) {}
            writeFd = null;
        }

        void stop() {
            signalEof();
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
