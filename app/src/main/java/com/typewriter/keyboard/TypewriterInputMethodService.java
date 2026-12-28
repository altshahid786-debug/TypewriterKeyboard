package com.typewriter.keyboard;

import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Insets;
import android.inputmethodservice.InputMethodService;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.ExtractedText;
import android.view.inputmethod.ExtractedTextRequest;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputContentInfo;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.Toast;
import java.io.File;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;

public class TypewriterInputMethodService extends InputMethodService {
    private static final Pattern SENTENCE_END = Pattern.compile("[.!?\\n]\\s*$");
    private static final String PULLBACK_PUNCT = ".,!?:;";
    private int selectionAnchor = -1;

    private Prefs prefs;
    private SoundEngine sound;
    private VoiceEngine voiceEngine;
    private ClipboardManager clipboardManager;
    private final Handler uiHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService predExec = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "tw-predict");
        t.setDaemon(true);
        return t;
    });
    private final AtomicInteger predGen = new AtomicInteger(0);

    private LinearLayout root;
    private KeyboardDrawers.TranslateBarView translateBar;
    private KeyboardToolbarView toolbar;
    private TypewriterKeyView keyView;
    private KeyboardDrawers.ClipboardDrawerView clipboardDrawer;
    private KeyboardDrawers.EmojiDrawerView emojiDrawer;
    private KeyboardDrawers.ThemesDrawerView themesDrawer;
    private KeyboardDrawers.GhostDrawerView ghostDrawer;
    private KeyboardDrawers.LanguageDrawerView languageDrawer;
    private KeyboardDrawers.GifDrawerView gifDrawer;
    private KeyboardDrawers.VoiceDrawerView voiceDrawer;

    // v2.0.0 Pro Tools Drawers
    private KeyboardToolsDrawers.ToolsHubDrawerView toolsDrawer;
    private KeyboardToolsDrawers.TextEditDrawerView textEditDrawer;
    private KeyboardToolsDrawers.CalculatorDrawerView calcDrawer;
    private KeyboardToolsDrawers.NumPadDrawerView numPadDrawer;
    private KeyboardToolsDrawers.SnippetsDrawerView snippetsDrawer;
    private KeyboardToolsDrawers.SymbolsDrawerView symbolsDrawer;
    private KeyboardToolsDrawers.FontStylesDrawerView fontStylesDrawer;
    private AiWritingDrawerView aiDrawer;

    private String activeDrawer = "keys";
    private boolean translateOpen = false;
    private long lastShiftTapMs = 0L;
    private long lastSpaceMs = 0L;
    private boolean lastWasSuggestionSpace = false;
    private int currentAction = EditorInfo.IME_ACTION_UNSPECIFIED;
    private EditorInfo currentEditorInfo = null;

    // Smart InputType field flags
    private boolean isPasswordField = false;
    private boolean isNumericField = false;
    private boolean isEmailOrUri = false;
    private boolean hasSelection = false;
    private volatile boolean cachedHapticEnabled = true;
    private volatile String cachedKeyFeel = "crisp";
    private volatile int cachedHapticStrength = 75;

    // Local synchronous mirror of text before cursor so suggestions NEVER lag behind app IPC!
    private final StringBuilder typedBuffer = new StringBuilder();
    private volatile PredictionEngine.Result lastResult = PredictionEngine.analyze("");
    private volatile String lastResultToken = "";
    // Undo state when Space triggers an autocorrect
    private String lastAutoOriginal = null;
    private String lastAutoReplaced = null;
    private String lastGlideReplaced = null;
    private int lastVoiceInsertedLen = 0;
    private boolean expectingSelectionFromSelf = false;

    private final ClipboardManager.OnPrimaryClipChangedListener clipListener = () -> {
        try {
            if (prefs != null && prefs.isIncognitoMode()) return;
            if (isPasswordField) return;
            if (clipboardManager == null) return;
            ClipData clip = clipboardManager.getPrimaryClip();
            if (clip != null && clip.getItemCount() > 0) {
                ClipDescription desc = clip.getDescription();
                if (desc != null && desc.getExtras() != null) {
                    boolean sensitive = Build.VERSION.SDK_INT >= 33
                        ? desc.getExtras().getBoolean(ClipDescription.EXTRA_IS_SENSITIVE, false)
                        : desc.getExtras().getBoolean("android.content.extra.IS_SENSITIVE", false);
                    if (sensitive) return;
                }
                CharSequence cs = clip.getItemAt(0).coerceToText(this);
                String txt = cs != null ? cs.toString() : "";
                if (!txt.trim().isEmpty()) {
                    prefs.addClip(txt, false);
                    if (toolbar != null) toolbar.setShowClipDot(true);
                    if (clipboardDrawer != null && "clipboard".equals(activeDrawer)) clipboardDrawer.refresh();
                }
            }
        } catch (Exception ignored) {}
    };

    @Override public void onCreate() {
        super.onCreate();
        prefs = new Prefs(this);
        cachedHapticEnabled = prefs.isHapticEnabled();
        cachedKeyFeel = prefs.getKeyFeel();
        Haptics.init(this);
        PredictionEngine.blockExplicit = prefs.isBlockExplicitEnabled();
        PredictionEngine.init(this, prefs);
        sound = new SoundEngine(this, prefs);
        voiceEngine = new VoiceEngine(this, prefs, new VoiceEngine.Listener() {
            @Override public void onStateChanged(boolean listening, String status) {
                uiHandler.post(() -> {
                    if (toolbar != null) toolbar.setVoiceActive(listening);
                    if (voiceDrawer != null) {
                        if (voiceEngine != null) voiceDrawer.setNcBadge(voiceEngine.getNoiseCancelBadge());
                        voiceDrawer.setVoiceState(listening, status);
                    }
                });
            }
            @Override public void onRmsLevel(float normalized0to1) {
                uiHandler.post(() -> {
                    if (voiceDrawer != null) voiceDrawer.setRms(normalized0to1);
                });
            }
            @Override public void onPartialText(String partial) {
                final String polished = HinglishFlowEngine.process(
                    partial, prefs.getVoiceLangMode(), prefs.getVoiceStyle(),
                    prefs.isVoiceCleanFillers(), false);
                uiHandler.post(() -> {
                    if (voiceDrawer != null) voiceDrawer.setPartial(polished.isEmpty() ? partial : polished);
                });
            }
            @Override public void onFinalText(String best, List<String> alternatives) {
                final String mode = prefs.getVoiceLangMode();
                final String style = prefs.getVoiceStyle();
                final boolean cleanFillers = prefs.isVoiceCleanFillers();
                final boolean autoPunct = prefs.isVoiceAutoPunct();
                final String polished = HinglishFlowEngine.process(best, mode, style, cleanFillers, autoPunct);
                final String finalBest = polished.isEmpty() ? best : polished;
                final List<String> polishedAlts = new java.util.ArrayList<>();
                if (alternatives != null) {
                    for (String alt : alternatives) {
                        String pa = HinglishFlowEngine.process(alt, mode, style, cleanFillers, autoPunct);
                        if (!pa.isEmpty() && !pa.equals(finalBest) && !polishedAlts.contains(pa)) {
                            polishedAlts.add(pa);
                        }
                    }
                }
                if (best != null && !best.trim().isEmpty() && !best.trim().equals(finalBest) && !polishedAlts.contains(best.trim())) {
                    polishedAlts.add(best.trim());
                }
                uiHandler.post(() -> {
                    commitVoiceText(finalBest, false);
                    if (voiceDrawer != null) voiceDrawer.setFinalResult(best, finalBest, polishedAlts);
                    // Optional local LLM grammar polish right after dictation (100% offline on-device)
                    if (prefs.isVoiceAiPolish() && !isPasswordField && !finalBest.trim().isEmpty()) {
                        final LocalAiEngine ai = LocalAiEngine.getInstance(TypewriterInputMethodService.this);
                        if (ai.hasImportedModel()) {
                            final String aiAction = "hinglish".equals(mode) ? "hinglish" : "fix";
                            final String expectedTail = finalBest.trim();
                            if (voiceDrawer != null) voiceDrawer.setVoiceState(voiceEngine != null && voiceEngine.isListening(), "✨ AI polishing grammar…");
                            ai.generate(aiAction, expectedTail, new LocalAiEngine.GenerateCallback() {
                                @Override public void onStatus(String status) {}
                                @Override public void onPartial(String fullText) {}
                                @Override public void onComplete(String fullText) {
                                    if (fullText != null && !fullText.trim().isEmpty() && !fullText.trim().equals(expectedTail)) {
                                        String curBefore = currentTextForLookup(expectedTail.length() + 4);
                                        if (curBefore != null && curBefore.trim().endsWith(expectedTail)) {
                                            commitVoiceText(fullText.trim(), true);
                                        }
                                        if (voiceDrawer != null) {
                                            voiceDrawer.setFinalResult(best, fullText.trim(), polishedAlts);
                                            voiceDrawer.setVoiceState(voiceEngine != null && voiceEngine.isListening(), "✨ AI grammar fixed");
                                        }
                                    }
                                }
                                @Override public void onError(String message) {
                                    if (voiceDrawer != null) {
                                        voiceDrawer.setVoiceState(voiceEngine != null && voiceEngine.isListening(), "Flow polished (AI skipped)");
                                    }
                                }
                                @Override public void onCancelled() {}
                            });
                        }
                    }
                });
            }
            @Override public void onError(String message, boolean needsPermission) {
                uiHandler.post(() -> {
                    if (toolbar != null) toolbar.setVoiceActive(false);
                    if (voiceDrawer != null) {
                        voiceDrawer.setPermissionGranted(!needsPermission && voiceEngine.hasMicPermission());
                        voiceDrawer.setVoiceState(false, message);
                    }
                });
            }
        });
        clipboardManager = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        try { if (clipboardManager != null) clipboardManager.addPrimaryClipChangedListener(clipListener); } catch (Exception ignored) {}
    }

    /** Prevent Android's full-screen white ExtractText overlay unless explicitly opted in. */
    @Override public boolean onEvaluateFullscreenMode() {
        return prefs != null && prefs.isLandscapeFullscreen();
    }

    @Override public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (prefs == null || root == null) return;
        syncAutoDarkTheme();
        applyAllThemes();
        if (keyView != null) {
            keyView.invalidateCache();
            keyView.refreshTheme();
        }
        root.requestApplyInsets();
    }

    @Override public View onCreateInputView() {
        syncAutoDarkTheme();
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(prefs.getTheme().deckBottom);

        // Android 15 edge-to-edge + landscape camera-cutout safe padding (left/right/bottom only!)
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            int l = 0, r = 0, b = 0;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                android.graphics.Insets ins = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                l = ins.left;
                r = ins.right;
                b = ins.bottom;
            } else {
                l = insets.getSystemWindowInsetLeft();
                r = insets.getSystemWindowInsetRight();
                b = insets.getSystemWindowInsetBottom();
            }
            v.setPadding(l, 0, r, b);
            return insets;
        });

        translateBar = new KeyboardDrawers.TranslateBarView(
            this, prefs,
            translated -> {
                playFeedback("key");
                InputConnection ic = getCurrentInputConnection();
                if (ic == null) return;
                String before = currentTextForLookup(200);
                if (!before.isEmpty()) ic.deleteSurroundingText(before.length(), 0);
                markSelfEdit();
                ic.commitText(translated, 1);
                resetBufferTo(translated);
                clearAutoUndo();
                lastWasSuggestionSpace = false;
                if (!prefs.isIncognitoMode() && !isPasswordField) prefs.addClip(translated, false);
                updateSuggestions();
            },
            phrase -> {
                playFeedback("key");
                InputConnection ic = getCurrentInputConnection();
                if (ic == null) return;
                String before = currentTextForLookup(200);
                if (!before.isEmpty()) ic.deleteSurroundingText(before.length(), 0);
                markSelfEdit();
                ic.commitText(phrase, 1);
                resetBufferTo(phrase);
                clearAutoUndo();
                lastWasSuggestionSpace = false;
                updateSuggestions();
            },
            () -> {
                translateOpen = false;
                translateBar.setVisibility(View.GONE);
                toolbar.setTranslateOpen(false);
            }
        );
        translateBar.setVisibility(translateOpen ? View.VISIBLE : View.GONE);

        toolbar = new KeyboardToolbarView(this, prefs);
        toolbar.listener = new KeyboardToolbarView.Listener() {
            @Override public void onThemesClick() { playFeedback("key"); showDrawer("themes".equals(activeDrawer) ? "keys" : "themes"); }
            @Override public void onAiClick() { playFeedback("key"); showDrawer("ai".equals(activeDrawer) ? "keys" : "ai"); }
            @Override public void onVoiceClick() {
                playFeedback("key");
                if ("voice".equals(activeDrawer)) {
                    if (voiceEngine != null && voiceEngine.isListening()) voiceEngine.stop();
                    showDrawer("keys");
                } else {
                    showDrawer("voice");
                    if (voiceEngine != null && voiceEngine.hasMicPermission()) {
                        voiceEngine.start();
                    }
                }
            }
            @Override public void onGifClick() { playFeedback("key"); showDrawer("gif".equals(activeDrawer) ? "keys" : "gif"); }
            @Override public void onTranslateClick() {
                playFeedback("key");
                translateOpen = !translateOpen;
                translateBar.setVisibility(translateOpen ? View.VISIBLE : View.GONE);
                toolbar.setTranslateOpen(translateOpen);
                if (translateOpen && !isPasswordField) translateBar.updateTranslation(currentTextForLookup(200));
            }
            @Override public void onClipboardClick() {
                playFeedback("key");
                toolbar.setShowClipDot(false);
                showDrawer("clipboard".equals(activeDrawer) ? "keys" : "clipboard");
            }
            @Override public void onToolsClick() {
                playFeedback("key");
                showDrawer("tools".equals(activeDrawer) ? "keys" : "tools");
            }
            @Override public void onSuggestionClick(String word) {
                playFeedback("key");
                handleSuggestionTap(word);
            }
        };

        keyView = new TypewriterKeyView(this, prefs);
        keyView.listener = new TypewriterKeyView.Listener() {
            @Override public void onKeyChar(String ch) {
                InputConnection ic = getCurrentInputConnection();
                if (ic == null) return;
                // Smart punctuation pull-back after suggestion auto-space: "hello " + "," -> "hello, "
                if (prefs.isSmartPunctuation() && !isEmailOrUri && !isPasswordField && !isNumericField
                    && lastWasSuggestionSpace && ch.length() == 1 && PULLBACK_PUNCT.indexOf(ch.charAt(0)) >= 0
                    && typedBuffer.length() > 0 && typedBuffer.charAt(typedBuffer.length() - 1) == ' ') {
                    ic.finishComposingText();
                    markSelfEdit();
                    ic.deleteSurroundingText(1, 0);
                    trimBufferEnd(1);
                    markSelfEdit();
                    ic.commitText(ch + " ", 1);
                    appendBuffer(ch + " ");
                    lastWasSuggestionSpace = false;
                    clearAutoUndo();
                    autoUpdateShift();
                    updateSuggestions();
                    if (translateOpen && !isPasswordField) translateBar.updateTranslation(currentTextForLookup(200));
                    return;
                }
                if (ch.length() == 1 && PULLBACK_PUNCT.indexOf(ch.charAt(0)) >= 0
                    && applyAutoPunctuationBefore(ic, ch)) {
                    lastWasSuggestionSpace = false;
                    lastSpaceMs = 0L;
                    if (keyView.layer == TypewriterKeyView.KeyboardLayer.ABC && keyView.shiftState == TypewriterKeyView.ShiftState.ONCE) {
                        keyView.setShiftState(TypewriterKeyView.ShiftState.OFF);
                    }
                    updateSuggestions();
                    if (translateOpen && !isPasswordField) translateBar.updateTranslation(currentTextForLookup(200));
                    return;
                }
                lastWasSuggestionSpace = false;
                lastSpaceMs = 0L;
                markSelfEdit();
                ic.commitText(ch, 1);
                if (hasSelection) {
                    hasSelection = false;
                    uiHandler.post(TypewriterInputMethodService.this::syncBufferFromInput);
                } else {
                    appendBuffer(ch);
                }
                clearAutoUndo();
                if (keyView.layer == TypewriterKeyView.KeyboardLayer.ABC && keyView.shiftState == TypewriterKeyView.ShiftState.ONCE) {
                    keyView.setShiftState(TypewriterKeyView.ShiftState.OFF);
                }
                updateSuggestions();
                if (translateOpen && !isPasswordField) translateBar.updateTranslation(currentTextForLookup(200));
            }
            @Override public void onBackspace() { doBackspace(); }
            @Override public void onDeleteWord() { doDeleteWord(); }
            @Override public void onSpace() { doSpace(); }
            @Override public void onEnter() { doEnter(); }
            @Override public void onShiftTap() {
                long now = System.currentTimeMillis();
                if (now - lastShiftTapMs < 330L && keyView.shiftState != TypewriterKeyView.ShiftState.LOCK) {
                    keyView.setShiftState(TypewriterKeyView.ShiftState.LOCK);
                } else if (keyView.shiftState == TypewriterKeyView.ShiftState.OFF) {
                    keyView.setShiftState(TypewriterKeyView.ShiftState.ONCE);
                } else {
                    keyView.setShiftState(TypewriterKeyView.ShiftState.OFF);
                }
                lastShiftTapMs = now;
            }
            @Override public void onEmojiTap() { showDrawer("emoji".equals(activeDrawer) ? "keys" : "emoji"); }
            @Override public void onLayerToggle() {
                keyView.setLayer(keyView.layer == TypewriterKeyView.KeyboardLayer.ABC
                    ? TypewriterKeyView.KeyboardLayer.NUM : TypewriterKeyView.KeyboardLayer.ABC);
            }
            @Override public void onSymToggle() {
                keyView.setLayer(keyView.layer == TypewriterKeyView.KeyboardLayer.NUM
                    ? TypewriterKeyView.KeyboardLayer.SYM : TypewriterKeyView.KeyboardLayer.NUM);
            }
            @Override public void onLanguageCycle(int delta) {
                prefs.cycleLang(delta);
                PredictionEngine.loadLangAsync(prefs.getActiveLang());
                keyView.reloadLanguage();
                updateSuggestions();
            }
            @Override public void onLanguagePickerTap() { showDrawer("languages"); }
            @Override public void onCursorMove(int deltaChars) {
                InputConnection ic = getCurrentInputConnection();
                if (ic == null || deltaChars == 0) return;
                boolean shift = textEditDrawer != null && textEditDrawer.isSelectMode();
                moveCursorBy(ic, deltaChars, shift);
                clearAutoUndo();
                lastWasSuggestionSpace = false;
                uiHandler.postDelayed(() -> {
                    syncBufferFromInput();
                    updateSuggestions();
                }, 25L);
            }
            @Override public void onGlidePath(float[] pathX, float[] pathY, int count, Map<Character, float[]> keyCoords, float keyUnit, String fallbackSeq) {
                if (isPasswordField || isNumericField || count < 2) return;
                InputConnection ic = getCurrentInputConnection();
                if (ic == null) return;
                String lang = prefs.getActiveLang();
                List<String> cands = PredictionEngine.predictGlidePath(lang, pathX, pathY, count, keyCoords, keyUnit);
                if (cands == null || cands.isEmpty()) {
                    cands = PredictionEngine.predictGlide(lang, fallbackSeq);
                }
                if (cands == null || cands.isEmpty()) return;
                String word = cands.get(0);
                if (keyView.shiftState == TypewriterKeyView.ShiftState.LOCK) {
                    word = word.toUpperCase();
                } else if (keyView.shiftState == TypewriterKeyView.ShiftState.ONCE && !word.isEmpty()) {
                    word = Character.toUpperCase(word.charAt(0)) + word.substring(1);
                }
                String prev = currentTextForLookup(2);
                boolean needLeadSpace = !prev.isEmpty() && !Character.isWhitespace(prev.charAt(prev.length() - 1));
                String out = (needLeadSpace ? " " : "") + word + " ";
                markSelfEdit();
                ic.commitText(out, 1);
                if (hasSelection) {
                    hasSelection = false;
                    uiHandler.post(TypewriterInputMethodService.this::syncBufferFromInput);
                } else {
                    appendBuffer(out);
                }
                lastWasSuggestionSpace = true;
                clearAutoUndo();
                lastGlideReplaced = word + " ";
                playFeedback("space");
                if (keyView.shiftState == TypewriterKeyView.ShiftState.ONCE) {
                    keyView.setShiftState(TypewriterKeyView.ShiftState.OFF);
                }
                // Show glide alternates in toolbar so user can swap instantly!
                String left = cands.size() > 1 ? cands.get(1) : "";
                String right = cands.size() > 2 ? cands.get(2) : "";
                toolbar.setSuggestions(Arrays.asList(left, word, right), false, 1);
                if (translateOpen && !isPasswordField) translateBar.updateTranslation(currentTextForLookup(200));
            }
            @Override public void onOneHandedChange(String mode) {
                prefs.setOneHandedMode(mode);
                keyView.refreshTheme();
                if (toolsDrawer != null && "tools".equals(activeDrawer)) toolsDrawer.refresh();
            }
            @Override public void onKeyFeedback(String kind) { playFeedback(kind); }
        };

        clipboardDrawer = new KeyboardDrawers.ClipboardDrawerView(
            this, prefs,
            clip -> insertRawText(clip, true),
            () -> {
                if (prefs.isIncognitoMode() || isPasswordField) {
                    Toast.makeText(this, "Paused in Incognito / Password field", Toast.LENGTH_SHORT).show();
                    return;
                }
                InputConnection ic = getCurrentInputConnection();
                if (ic == null) return;
                CharSequence sel = ic.getSelectedText(0);
                String txt = (sel != null && sel.length() > 0) ? sel.toString() : currentTextForLookup(200);
                if (!txt.trim().isEmpty()) prefs.addClip(txt, true);
            },
            () -> showDrawer("keys")
        );
        clipboardDrawer.setVisibility(View.GONE);

        emojiDrawer = new KeyboardDrawers.EmojiDrawerView(
            this, prefs,
            em -> insertRawText(em, false),
            this::doBackspace,
            () -> showDrawer("keys")
        );
        emojiDrawer.onOpenGif = () -> showDrawer("gif");
        emojiDrawer.setVisibility(View.GONE);

        themesDrawer = new KeyboardDrawers.ThemesDrawerView(this, prefs, this::applyAllThemes, () -> showDrawer("keys"));
        themesDrawer.onOpenLanguages = () -> showDrawer("languages");
        themesDrawer.setPreviewSound(() -> { if (sound != null) sound.playPreviewClick(); });
        themesDrawer.setVisibility(View.GONE);

        ghostDrawer = new KeyboardDrawers.GhostDrawerView(
            this, prefs,
            txt -> insertRawText(txt, false),
            () -> sound.playBellOnly(),
            () -> showDrawer("keys")
        );
        ghostDrawer.setVisibility(View.GONE);

        languageDrawer = new KeyboardDrawers.LanguageDrawerView(
            this, prefs,
            () -> {
                playFeedback("key");
                PredictionEngine.loadLangAsync(prefs.getActiveLang());
                keyView.reloadLanguage();
                updateSuggestions();
                showDrawer("keys");
            },
            () -> showDrawer("keys")
        );
        languageDrawer.setVisibility(View.GONE);

        gifDrawer = new KeyboardDrawers.GifDrawerView(
            this, prefs,
            entry -> {
                playFeedback("key");
                Toast.makeText(this, "Preparing " + entry.title + " GIF…", Toast.LENGTH_SHORT).show();
                GifEngine.prepareGifFile(this, entry, (file, error) -> uiHandler.post(() -> commitGifOrFallback(entry, file, error)));
            },
            () -> isPasswordField ? "" : currentTextForLookup(24),
            () -> openCompanion(false),
            () -> showDrawer("keys")
        );
        gifDrawer.setVisibility(View.GONE);

        voiceDrawer = new KeyboardDrawers.VoiceDrawerView(
            this, prefs,
            () -> {
                playFeedback("key");
                if (voiceEngine == null) return;
                if (voiceEngine.isListening()) voiceEngine.stop();
                else if (!voiceEngine.hasMicPermission()) openCompanion(true);
                else voiceEngine.start();
            },
            () -> openCompanion(true),
            alt -> {
                playFeedback("key");
                commitVoiceText(alt, true);
            },
            () -> {
                playFeedback("back");
                InputConnection ic = getCurrentInputConnection();
                if (ic != null && lastVoiceInsertedLen > 0) {
                    markSelfEdit();
                    ic.deleteSurroundingText(lastVoiceInsertedLen, 0);
                    trimBufferEnd(lastVoiceInsertedLen);
                    lastVoiceInsertedLen = 0;
                    autoUpdateShift();
                    updateSuggestions();
                    if (voiceDrawer != null) voiceDrawer.setFinalResult("", java.util.Collections.emptyList());
                } else {
                    Toast.makeText(this, "Nothing to undo", Toast.LENGTH_SHORT).show();
                }
            },
            () -> showDrawer("keys")
        );
        voiceDrawer.onAiPolish = () -> {
            playFeedback("key");
            showDrawer("ai");
            if (aiDrawer != null) aiDrawer.triggerAction("fix");
        };
        voiceDrawer.onSettingsChanged = () -> {
            if (voiceEngine != null && voiceEngine.isListening()) {
                voiceEngine.restartWithNewSettings();
            }
        };
        voiceDrawer.setVisibility(View.GONE);

        // v2.0.0 Pro Tools Drawers
        toolsDrawer = new KeyboardToolsDrawers.ToolsHubDrawerView(
            this, prefs,
            toolId -> {
                playFeedback("key");
                switch (toolId) {
                    case "onehanded": {
                        String cur = prefs.getOneHandedMode();
                        String next = "off".equals(cur) ? "right" : ("right".equals(cur) ? "left" : "off");
                        prefs.setOneHandedMode(next);
                        keyView.refreshTheme();
                        toolsDrawer.refresh();
                        Toast.makeText(this, "One-Handed: " + next.toUpperCase(), Toast.LENGTH_SHORT).show();
                        break;
                    }
                    case "split": {
                        boolean next = !prefs.isSplitLandscape();
                        prefs.setSplitLandscape(next);
                        keyView.refreshTheme();
                        toolsDrawer.refresh();
                        break;
                    }
                    case "numrow": {
                        boolean next = !prefs.isNumberRowEnabled();
                        prefs.setNumberRowEnabled(next);
                        applyAllThemes();
                        break;
                    }
                    case "incognito": {
                        boolean next = !prefs.isIncognitoMode();
                        prefs.setIncognitoMode(next);
                        applyAllThemes();
                        updateSuggestions();
                        Toast.makeText(this, next ? "Incognito ON (private)" : "Incognito OFF", Toast.LENGTH_SHORT).show();
                        break;
                    }
                    default:
                        showDrawer(toolId);
                }
            },
            () -> showDrawer("keys")
        );
        toolsDrawer.setVisibility(View.GONE);

        textEditDrawer = new KeyboardToolsDrawers.TextEditDrawerView(
            this, prefs,
            this::handleTextEditAction,
            () -> showDrawer("keys")
        );
        textEditDrawer.setVisibility(View.GONE);

        calcDrawer = new KeyboardToolsDrawers.CalculatorDrawerView(
            this, prefs,
            txt -> insertRawText(txt, false),
            () -> showDrawer("keys")
        );
        calcDrawer.setVisibility(View.GONE);

        numPadDrawer = new KeyboardToolsDrawers.NumPadDrawerView(
            this, prefs,
            ch -> {
                playFeedback("key");
                InputConnection ic = getCurrentInputConnection();
                if (ic == null) return;
                markSelfEdit();
                ic.commitText(ch, 1);
                appendBuffer(ch);
            },
            this::doBackspace,
            this::doSpace,
            this::doEnter,
            () -> showDrawer("keys")
        );
        numPadDrawer.setVisibility(View.GONE);

        snippetsDrawer = new KeyboardToolsDrawers.SnippetsDrawerView(
            this, prefs,
            sn -> insertRawText(sn, true),
            () -> {
                if (prefs.isIncognitoMode() || isPasswordField) {
                    Toast.makeText(this, "Paused in Incognito / Password field", Toast.LENGTH_SHORT).show();
                    return;
                }
                InputConnection ic = getCurrentInputConnection();
                if (ic == null) return;
                CharSequence sel = ic.getSelectedText(0);
                String txt = (sel != null && sel.length() > 0) ? sel.toString() : currentTextForLookup(200);
                if (!txt.trim().isEmpty()) {
                    prefs.addSnippet(txt);
                    Toast.makeText(this, "Snippet saved!", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(this, "Type or select text first", Toast.LENGTH_SHORT).show();
                }
            },
            () -> showDrawer("keys")
        );
        snippetsDrawer.setVisibility(View.GONE);

        symbolsDrawer = new KeyboardToolsDrawers.SymbolsDrawerView(
            this, prefs,
            sym -> insertRawText(sym, false),
            () -> showDrawer("keys")
        );
        symbolsDrawer.setVisibility(View.GONE);

        fontStylesDrawer = new KeyboardToolsDrawers.FontStylesDrawerView(
            this, prefs,
            () -> {
                playFeedback("key");
                keyView.refreshTheme();
            },
            () -> showDrawer("keys")
        );
        fontStylesDrawer.setVisibility(View.GONE);

        aiDrawer = new AiWritingDrawerView(this, prefs, new AiWritingDrawerView.Host() {
            @Override public boolean isPasswordField() {
                return TypewriterInputMethodService.this.isPasswordField;
            }
            @Override public boolean hasSelection() {
                InputConnection ic = getCurrentInputConnection();
                if (ic == null) return false;
                try {
                    CharSequence sel = ic.getSelectedText(0);
                    return sel != null && sel.length() > 0;
                } catch (Exception e) {
                    return false;
                }
            }
            @Override public String captureSourceText(int maxChars) {
                InputConnection ic = getCurrentInputConnection();
                if (ic == null || isPasswordField) return "";
                try {
                    CharSequence sel = ic.getSelectedText(0);
                    if (sel != null && sel.length() > 0) {
                        String s = sel.toString();
                        return s.length() > maxChars ? s.substring(0, maxChars) : s;
                    }
                    CharSequence before = ic.getTextBeforeCursor(maxChars, 0);
                    return before != null ? before.toString() : "";
                } catch (Exception e) {
                    return "";
                }
            }
            @Override public boolean replaceSourceText(String originalText, boolean wasSelection, String replacement) {
                InputConnection ic = getCurrentInputConnection();
                if (ic == null || replacement == null || replacement.isEmpty()) return false;
                try {
                    ic.finishComposingText();
                    if (wasSelection) {
                        CharSequence sel = ic.getSelectedText(0);
                        if (sel == null || sel.length() == 0) return false;
                        markSelfEdit();
                        ic.beginBatchEdit();
                        try {
                            ic.commitText(replacement, 1);
                        } finally {
                            try { ic.endBatchEdit(); } catch (Exception ignored) {}
                        }
                        syncBufferFromInput();
                        clearAutoUndo();
                        updateSuggestions();
                        return true;
                    }
                    if (originalText == null || originalText.isEmpty()) return false;
                    CharSequence liveCs = ic.getTextBeforeCursor(originalText.length() + 2, 0);
                    if (liveCs == null) return false;
                    String liveStr = liveCs.toString().replace("\r\n", "\n");
                    String origNorm = originalText.replace("\r\n", "\n");
                    int delLen = -1;
                    if (liveStr.endsWith(origNorm)) {
                        delLen = origNorm.length();
                    } else if (liveStr.trim().endsWith(origNorm.trim()) && !origNorm.trim().isEmpty()) {
                        int idx = liveStr.lastIndexOf(origNorm.trim());
                        if (idx >= 0) delLen = liveStr.length() - idx;
                    }
                    if (delLen <= 0) return false;
                    markSelfEdit();
                    ic.beginBatchEdit();
                    try {
                        ic.deleteSurroundingText(delLen, 0);
                        ic.commitText(replacement, 1);
                    } finally {
                        try { ic.endBatchEdit(); } catch (Exception ignored) {}
                    }
                    resetBufferTo(replacement);
                    clearAutoUndo();
                    updateSuggestions();
                    return true;
                } catch (Exception e) {
                    return false;
                }
            }
            @Override public void insertText(String text) {
                insertRawText(text, true);
            }
            @Override public void copyText(String text) {
                if (clipboardManager != null && text != null) {
                    clipboardManager.setPrimaryClip(ClipData.newPlainText("Typewriter AI", text));
                }
                if (!prefs.isIncognitoMode() && !isPasswordField && text != null) {
                    prefs.addClip(text, false);
                }
            }
            @Override public void openAiSetup() {
                openCompanion(false, true);
            }
            @Override public void closeDrawer() {
                showDrawer("keys");
            }
            @Override public void feedback(String kind) {
                playFeedback(kind);
            }
            @Override public void onAiStateChanged() {
                if (toolbar != null) toolbar.setAiReady(LocalAiEngine.getInstance(TypewriterInputMethodService.this).isReady());
            }
        });
        aiDrawer.setVisibility(View.GONE);

        FrameLayout frame = new FrameLayout(this);
        frame.addView(keyView);
        frame.addView(clipboardDrawer);
        frame.addView(emojiDrawer);
        frame.addView(themesDrawer);
        frame.addView(ghostDrawer);
        frame.addView(languageDrawer);
        frame.addView(gifDrawer);
        frame.addView(voiceDrawer);
        frame.addView(toolsDrawer);
        frame.addView(textEditDrawer);
        frame.addView(calcDrawer);
        frame.addView(numPadDrawer);
        frame.addView(snippetsDrawer);
        frame.addView(symbolsDrawer);
        frame.addView(fontStylesDrawer);
        frame.addView(aiDrawer);

        root.addView(translateBar);
        root.addView(toolbar);
        root.addView(frame);
        return root;
    }

    private void insertRawText(String text, boolean smartLeadSpace) {
        playFeedback("key");
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        String out = text;
        if (smartLeadSpace) {
            String prev = currentTextForLookup(1);
            boolean needSp = !prev.isEmpty() && !Character.isWhitespace(prev.charAt(prev.length() - 1));
            if (needSp) out = " " + text;
        }
        markSelfEdit();
        ic.commitText(out, 1);
        appendBuffer(out);
        lastWasSuggestionSpace = false;
        clearAutoUndo();
        updateSuggestions();
        if (translateOpen && !isPasswordField) translateBar.updateTranslation(currentTextForLookup(200));
    }

    private void handleSuggestionTap(String word) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        try { ic.finishComposingText(); } catch (Exception ignored) {}

        // Special quick chips (email/URL/emoji hints): insert cleanly without wiping current word!
        if (isEmailOrUri && ("@".equals(word) || ".com".equals(word) || ".in".equals(word) || "/".equals(word) || ".org".equals(word))) {
            markSelfEdit();
            ic.commitText(word, 1);
            appendBuffer(word);
            lastWasSuggestionSpace = false;
            clearAutoUndo();
            updateSuggestions();
            return;
        }
        if (isEmojiHintChip(word)) {
            String prev = currentTextForLookup(1);
            boolean needSp = !prev.isEmpty() && !Character.isWhitespace(prev.charAt(prev.length() - 1));
            String out = (needSp ? " " : "") + word + " ";
            markSelfEdit();
            ic.commitText(out, 1);
            appendBuffer(out);
            lastWasSuggestionSpace = true;
            clearAutoUndo();
            updateSuggestions();
            return;
        }

        // If user just glided a word and taps an alternate chip, replace that glided word cleanly!
        if (lastGlideReplaced != null && typedBuffer.toString().endsWith(lastGlideReplaced)) {
            int len = lastGlideReplaced.length();
            markSelfEdit();
            ic.deleteSurroundingText(len, 0);
            trimBufferEnd(len);
            clearAutoUndo();
            markSelfEdit();
            ic.commitText(word + " ", 1);
            appendBuffer(word + " ");
            lastWasSuggestionSpace = true;
            updateSuggestions();
            if (translateOpen && !isPasswordField) translateBar.updateTranslation(currentTextForLookup(200));
            return;
        }

        // Always read live text before cursor so suggestion spacing never desyncs from the editor!
        String liveBefore = textBefore(60);
        String before = (liveBefore != null && !liveBefore.isEmpty()) ? liveBefore : typedBuffer.toString();
        String activeClean = "";
        if (!before.isEmpty() && !Character.isWhitespace(before.charAt(before.length() - 1))) {
            String[] pts = before.split("\\s+");
            String rawTok = pts[pts.length - 1];
            // Never wipe a URL or email address in a regular text field when tapping a chip!
            if (rawTok.contains("@") || rawTok.contains("://") || rawTok.contains("/")) {
                return;
            }
            activeClean = rawTok.replaceAll("^[^\\p{L}\\p{M}']+|[^\\p{L}\\p{M}']+$", "");
            int n = 0;
            for (int i = before.length() - 1; i >= 0 && !Character.isWhitespace(before.charAt(i)); i--) n++;
            if (n > 0) {
                markSelfEdit();
                ic.deleteSurroundingText(n, 0);
                trimBufferEnd(n);
            }
        }
        // Explicitly keeping a verbatim word teaches it to the personal dictionary (unless incognito/password)
        if (!prefs.isIncognitoMode() && !isPasswordField && !activeClean.isEmpty() && word.equals(activeClean)
            && lastResult.suggestions.size() > 1 && !word.equalsIgnoreCase(lastResult.suggestions.get(1))) {
            PredictionEngine.learnWordExplicit(prefs, prefs.getActiveLang(), activeClean);
        }
        String out = word + " ";
        markSelfEdit();
        ic.commitText(out, 1);
        appendBuffer(out);
        lastWasSuggestionSpace = true;
        clearAutoUndo();
        if (keyView.shiftState == TypewriterKeyView.ShiftState.ONCE) keyView.setShiftState(TypewriterKeyView.ShiftState.OFF);
        updateSuggestions();
        if (translateOpen && !isPasswordField) translateBar.updateTranslation(currentTextForLookup(200));
    }

    private boolean isEmojiHintChip(String w) {
        if (w == null || w.isEmpty()) return false;
        int cp = w.codePointAt(0);
        int type = Character.getType(cp);
        return type == Character.OTHER_SYMBOL || type == Character.MODIFIER_SYMBOL || cp >= 0x2600;
    }

    private void doSpace() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        long now = System.currentTimeMillis();

        // Double-Space Period: "hello " + Space (<480ms) -> "hello. "
        if (prefs.isDoubleSpacePeriod() && !isPasswordField && !isNumericField && !isEmailOrUri
            && (now - lastSpaceMs) < 480L) {
            String prev = currentTextForLookup(3);
            if (prev.length() >= 2 && prev.charAt(prev.length() - 1) == ' '
                && Character.isLetterOrDigit(prev.charAt(prev.length() - 2))) {
                markSelfEdit();
                ic.deleteSurroundingText(1, 0);
                trimBufferEnd(1);
                markSelfEdit();
                ic.commitText(". ", 1);
                appendBuffer(". ");
                lastSpaceMs = 0L;
                lastWasSuggestionSpace = false;
                clearAutoUndo();
                autoUpdateShift();
                updateSuggestions();
                if (translateOpen && !isPasswordField) translateBar.updateTranslation(currentTextForLookup(200));
                return;
            }
        }

        ic.finishComposingText();
        if (applyTextExpansionBefore(ic, " ") || applyAutoPunctuationBefore(ic, " ")) {
            lastSpaceMs = now;
            autoUpdateShift();
            updateSuggestions();
            if (translateOpen && !isPasswordField) translateBar.updateTranslation(currentTextForLookup(200));
            return;
        }
        String liveBuf = textBefore(60);
        String buf = (liveBuf != null && !liveBuf.isEmpty()) ? liveBuf : typedBuffer.toString();
        String cleanTok = "";
        if (!buf.isEmpty() && !Character.isWhitespace(buf.charAt(buf.length() - 1))) {
            String[] parts = buf.split("\\s+");
            cleanTok = parts[parts.length - 1].replaceAll("^[^\\p{L}\\p{M}']+|[^\\p{L}\\p{M}']+$", "");
        }
        if (!cleanTok.isEmpty() && !prefs.isIncognitoMode() && !isPasswordField && !isEmailOrUri) {
            PredictionEngine.noteTypedWord(prefs, prefs.getActiveLang(), cleanTok);
        }
        clearAutoUndo();
        markSelfEdit();
        ic.commitText(" ", 1);
        if (hasSelection) {
            hasSelection = false;
            uiHandler.post(this::syncBufferFromInput);
        } else {
            appendBuffer(" ");
        }
        lastSpaceMs = now;
        lastWasSuggestionSpace = false;
        autoUpdateShift();
        updateSuggestions();
        if (translateOpen && !isPasswordField) translateBar.updateTranslation(currentTextForLookup(200));
    }

    private void doEnter() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        ic.finishComposingText();
        lastSpaceMs = 0L;
        lastWasSuggestionSpace = false;
        switch (currentAction) {
            case EditorInfo.IME_ACTION_SEND:
            case EditorInfo.IME_ACTION_SEARCH:
            case EditorInfo.IME_ACTION_GO:
            case EditorInfo.IME_ACTION_DONE:
            case EditorInfo.IME_ACTION_NEXT:
                applyAutoPunctuationBefore(ic, "");
                clearAutoUndo();
                ic.performEditorAction(currentAction);
                typedBuffer.setLength(0);
                break;
            default:
                if (!applyAutoPunctuationBefore(ic, "\n")) {
                    clearAutoUndo();
                    markSelfEdit();
                    ic.commitText("\n", 1);
                    appendBuffer("\n");
                }
        }
        autoUpdateShift();
        updateSuggestions();
    }

    /**
     * Expands user-defined text shortcuts (e.g. ty, omw, @@, td -> {date}) right before Space.
     * Supports Backspace undo via lastAutoOriginal/lastAutoReplaced and skips sensitive fields.
     */
    private boolean applyTextExpansionBefore(InputConnection ic, String trigger) {
        if (!prefs.isTextExpandEnabled() || isPasswordField || isNumericField || isEmailOrUri || hasSelection) {
            return false;
        }
        String liveBefore = textBefore(40);
        String before = (liveBefore != null && !liveBefore.isEmpty()) ? liveBefore : typedBuffer.toString();
        if (before.isEmpty() || Character.isWhitespace(before.charAt(before.length() - 1))) {
            return false;
        }
        int end = before.length();
        int curStart = end;
        while (curStart > 0 && !Character.isWhitespace(before.charAt(curStart - 1))) curStart--;
        String rawTok = before.substring(curStart, end);
        if (rawTok.isEmpty() || rawTok.length() > 24) return false;
        String expanded = prefs.findExpansion(rawTok);
        if (expanded == null || expanded.isEmpty()) return false;

        int delLen = rawTok.length();
        String repl = expanded + trigger;
        markSelfEdit();
        try {
            ic.beginBatchEdit();
            ic.deleteSurroundingText(delLen, 0);
            ic.commitText(repl, 1);
        } finally {
            try { ic.endBatchEdit(); } catch (Exception ignored) {}
        }
        replaceBufferEnd(before, delLen, repl);
        lastAutoOriginal = rawTok;
        lastAutoReplaced = repl;
        lastWasSuggestionSpace = true;
        return true;
    }

    /**
     * Runs instant contraction, abbreviation, and two-word contextual auto-punctuation
     * directly against live editor text before Space, Enter, Send, or trailing punctuation (.,!?:;).
     * Returns true when this helper committed the replacement and trigger.
     */
    private boolean applyAutoPunctuationBefore(InputConnection ic, String trigger) {
        if (!prefs.isAutoCorrectEnabled() || isPasswordField || isNumericField || isEmailOrUri || hasSelection) {
            return false;
        }
        String liveBefore = textBefore(60);
        String before = (liveBefore != null && !liveBefore.isEmpty()) ? liveBefore : typedBuffer.toString();
        if (before.isEmpty() || Character.isWhitespace(before.charAt(before.length() - 1))) {
            return false;
        }

        int end = before.length();
        int curStart = end;
        while (curStart > 0 && !Character.isWhitespace(before.charAt(curStart - 1))) curStart--;
        String rawTok = before.substring(curStart, end);
        String cleanTok = rawTok.replaceAll("^[^\\p{L}\\p{M}']+|[^\\p{L}\\p{M}']+$", "");
        if (cleanTok.isEmpty()) return false;

        int prevEnd = curStart;
        while (prevEnd > 0 && Character.isWhitespace(before.charAt(prevEnd - 1))) prevEnd--;
        int prevStart = prevEnd;
        while (prevStart > 0 && !Character.isWhitespace(before.charAt(prevStart - 1))) prevStart--;
        String prevRaw = prevStart < prevEnd ? before.substring(prevStart, prevEnd) : "";
        String prevClean = prevRaw.replaceAll("^[^\\p{L}\\p{M}'0-9]+|[^\\p{L}\\p{M}'0-9]+$", "");

        boolean isSentenceStart = prevEnd == 0;
        boolean noNewlineBetween = true;
        for (int k = prevEnd; k < curStart; k++) {
            if (before.charAt(k) == '\n') {
                isSentenceStart = true;
                noNewlineBetween = false;
                break;
            }
        }
        if (!isSentenceStart && !prevRaw.isEmpty()) {
            char lastP = prevRaw.charAt(prevRaw.length() - 1);
            isSentenceStart = (lastP == '.' || lastP == '!' || lastP == '?');
        }

        int ppEnd = prevStart;
        while (ppEnd > 0 && Character.isWhitespace(before.charAt(ppEnd - 1))) ppEnd--;
        int ppStart = ppEnd;
        while (ppStart > 0 && !Character.isWhitespace(before.charAt(ppStart - 1))) ppStart--;
        String ppRaw = ppStart < ppEnd ? before.substring(ppStart, ppEnd) : "";

        String lang = prefs.getActiveLang();
        String curTarget = null;
        if (rawTok.equals(cleanTok)) {
            curTarget = PredictionEngine.quickAutoCorrect(lang, prevClean, cleanTok, isSentenceStart);
            if (curTarget == null && noNewlineBetween && !prevClean.isEmpty()) {
                curTarget = PredictionEngine.contextualCurrWordFix(lang, ppRaw, prevClean, cleanTok);
            }
            if (curTarget == null && " ".equals(trigger) && cleanTok.equalsIgnoreCase(lastResultToken)) {
                curTarget = lastResult.autoCorrectTarget;
            }
            if (curTarget != null && curTarget.equals(cleanTok)) curTarget = null;
        }

        String effectiveCur = curTarget != null ? curTarget : cleanTok;
        String prevFix = null;
        boolean prevCleanOnly = !prevRaw.isEmpty()
            && prevRaw.equals(prevRaw.replaceAll("^[^\\p{L}\\p{M}']+|[^\\p{L}\\p{M}']+$", ""));
        if (prevCleanOnly && noNewlineBetween) {
            prevFix = PredictionEngine.contextualPrevWordFix(lang, ppRaw, prevRaw, effectiveCur);
            if (prevFix != null && prevFix.equals(prevRaw)) prevFix = null;
        }

        if (curTarget == null && prevFix == null) return false;

        // Avoid double period when user types "." right after an abbreviation like "etc" / "mr" / "eg"
        String trail = (".".equals(trigger) && curTarget != null && curTarget.endsWith(".")) ? "" : trigger;

        markSelfEdit();
        if (prevFix != null) {
            int delLen = end - prevStart;
            String between = before.substring(prevEnd, curStart);
            String newCur = (curTarget != null) ? curTarget : rawTok;
            String repl = prevFix + between + newCur + trail;
            try {
                ic.beginBatchEdit();
                ic.deleteSurroundingText(delLen, 0);
                ic.commitText(repl, 1);
            } finally {
                try { ic.endBatchEdit(); } catch (Exception ignored) {}
            }
            replaceBufferEnd(before, delLen, repl);
            clearAutoUndo();
            lastWasSuggestionSpace = false;
            return true;
        }

        int delLen = cleanTok.length();
        String repl = curTarget + trail;
        try {
            ic.beginBatchEdit();
            ic.deleteSurroundingText(delLen, 0);
            ic.commitText(repl, 1);
        } finally {
            try { ic.endBatchEdit(); } catch (Exception ignored) {}
        }
        replaceBufferEnd(before, delLen, repl);
        if (" ".equals(trigger)) {
            lastAutoOriginal = cleanTok;
            lastAutoReplaced = repl;
            lastWasSuggestionSpace = true;
        } else {
            clearAutoUndo();
            lastWasSuggestionSpace = false;
        }
        return true;
    }

    private void replaceBufferEnd(String liveBefore, int delLen, String repl) {
        if (typedBuffer.length() >= delLen && liveBefore.length() >= delLen
            && liveBefore.endsWith(typedBuffer.substring(typedBuffer.length() - delLen))) {
            trimBufferEnd(delLen);
            appendBuffer(repl);
        } else {
            resetBufferTo(liveBefore.substring(0, Math.max(0, liveBefore.length() - delLen)) + repl);
        }
    }

    private void doBackspace() {
        playFeedback("back");
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        lastSpaceMs = 0L;
        lastWasSuggestionSpace = false;

        // Instant undo if user taps Backspace immediately after an auto-correction!
        if (lastAutoOriginal != null && lastAutoReplaced != null && typedBuffer.toString().endsWith(lastAutoReplaced)) {
            int len = lastAutoReplaced.length();
            String restore = lastAutoOriginal;
            clearAutoUndo();
            markSelfEdit();
            ic.deleteSurroundingText(len, 0);
            trimBufferEnd(len);
            markSelfEdit();
            ic.commitText(restore, 1);
            appendBuffer(restore);
            autoUpdateShift();
            updateSuggestions();
            if (translateOpen && !isPasswordField) translateBar.updateTranslation(currentTextForLookup(200));
            return;
        }
        clearAutoUndo();

        CharSequence sel = ic.getSelectedText(0);
        if (sel != null && sel.length() > 0) {
            markSelfEdit();
            ic.commitText("", 1);
            syncBufferFromInput();
        } else {
            String before = currentTextForLookup(4);
            if (before.length() >= 2 && Character.isLowSurrogate(before.charAt(before.length() - 1))
                && Character.isHighSurrogate(before.charAt(before.length() - 2))) {
                markSelfEdit();
                ic.deleteSurroundingText(2, 0);
                trimBufferEnd(2);
            } else {
                markSelfEdit();
                ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL));
                ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL));
                trimBufferEnd(1);
            }
        }
        autoUpdateShift();
        updateSuggestions();
        if (translateOpen && !isPasswordField) translateBar.updateTranslation(currentTextForLookup(200));
    }

    private void doDeleteWord() {
        playFeedback("back");
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        ic.finishComposingText();
        clearAutoUndo();
        lastSpaceMs = 0L;
        lastWasSuggestionSpace = false;
        CharSequence sel = ic.getSelectedText(0);
        if (sel != null && sel.length() > 0) {
            markSelfEdit();
            ic.commitText("", 1);
            syncBufferFromInput();
        } else {
            String before = currentTextForLookup(48);
            if (before.isEmpty()) return;
            int i = before.length();
            while (i > 0 && Character.isWhitespace(before.charAt(i - 1))) i--;
            while (i > 0 && !Character.isWhitespace(before.charAt(i - 1))) i--;
            int del = before.length() - i;
            if (del > 0) {
                markSelfEdit();
                ic.deleteSurroundingText(del, 0);
                trimBufferEnd(del);
            }
        }
        autoUpdateShift();
        updateSuggestions();
        if (translateOpen && !isPasswordField) translateBar.updateTranslation(currentTextForLookup(200));
    }

    private void handleTextEditAction(String action, boolean selectMode) {
        playFeedback("key");
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        switch (action) {
            case "up": ic.finishComposingText(); sendNavKey(ic, KeyEvent.KEYCODE_DPAD_UP, selectMode); break;
            case "down": ic.finishComposingText(); sendNavKey(ic, KeyEvent.KEYCODE_DPAD_DOWN, selectMode); break;
            case "left": moveCursorBy(ic, -1, selectMode); break;
            case "right": moveCursorBy(ic, 1, selectMode); break;
            case "home": ic.finishComposingText(); sendNavKey(ic, KeyEvent.KEYCODE_MOVE_HOME, selectMode); break;
            case "end": ic.finishComposingText(); sendNavKey(ic, KeyEvent.KEYCODE_MOVE_END, selectMode); break;
            case "selall": ic.performContextMenuAction(android.R.id.selectAll); break;
            case "cut": ic.performContextMenuAction(android.R.id.cut); break;
            case "copy": ic.performContextMenuAction(android.R.id.copy); break;
            case "paste": ic.performContextMenuAction(android.R.id.paste); break;
            case "undo": sendCtrlKey(ic, KeyEvent.KEYCODE_Z, false); break;
            case "redo": sendCtrlKey(ic, KeyEvent.KEYCODE_Z, true); break;
            case "delword": doDeleteWord(); return;
            case "bs": doBackspace(); return;
            case "enter": doEnter(); return;
        }
        uiHandler.postDelayed(() -> { syncBufferFromInput(); updateSuggestions(); }, 35L);
    }

    /** Moves cursor reliably across modern Android apps via ExtractedText + setSelection(), with DPAD fallback. */
    private void moveCursorBy(InputConnection ic, int deltaChars, boolean extendSelection) {
        if (ic == null || deltaChars == 0) return;
        try { ic.finishComposingText(); } catch (Exception ignored) {}
        try {
            ExtractedText et = ic.getExtractedText(new ExtractedTextRequest(), 0);
            if (et != null && et.text != null && et.selectionStart >= 0 && et.selectionEnd >= 0) {
                int len = et.text.length();
                if (extendSelection) {
                    if (selectionAnchor < 0) {
                        selectionAnchor = (et.selectionStart == et.selectionEnd) ? et.selectionStart
                            : (deltaChars > 0 ? et.selectionStart : et.selectionEnd);
                    }
                    int active = (et.selectionEnd == selectionAnchor) ? et.selectionStart : et.selectionEnd;
                    int next = Math.max(0, Math.min(len, active + deltaChars));
                    markSelfEdit();
                    ic.setSelection(Math.min(selectionAnchor, next), Math.max(selectionAnchor, next));
                } else {
                    selectionAnchor = -1;
                    int base = deltaChars > 0 ? Math.max(et.selectionStart, et.selectionEnd)
                        : Math.min(et.selectionStart, et.selectionEnd);
                    int next = Math.max(0, Math.min(len, base + deltaChars));
                    markSelfEdit();
                    ic.setSelection(next, next);
                }
                return;
            }
        } catch (Exception ignored) {}
        // Fallback for sandboxed WebViews / custom canvases that don't return ExtractedText
        int keyCode = deltaChars > 0 ? KeyEvent.KEYCODE_DPAD_RIGHT : KeyEvent.KEYCODE_DPAD_LEFT;
        int count = Math.min(8, Math.abs(deltaChars));
        for (int i = 0; i < count; i++) {
            sendNavKey(ic, keyCode, extendSelection);
        }
    }

    private void sendNavKey(InputConnection ic, int keyCode, boolean withShift) {
        long t = System.currentTimeMillis();
        int meta = withShift ? (KeyEvent.META_SHIFT_ON | KeyEvent.META_SHIFT_LEFT_ON) : 0;
        ic.sendKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_DOWN, keyCode, 0, meta));
        ic.sendKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_UP, keyCode, 0, meta));
    }

    private void sendCtrlKey(InputConnection ic, int keyCode, boolean withShift) {
        long t = System.currentTimeMillis();
        int meta = KeyEvent.META_CTRL_ON | KeyEvent.META_CTRL_LEFT_ON
            | (withShift ? (KeyEvent.META_SHIFT_ON | KeyEvent.META_SHIFT_LEFT_ON) : 0);
        ic.sendKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_DOWN, keyCode, 0, meta));
        ic.sendKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_UP, keyCode, 0, meta));
    }

    private void syncAutoDarkTheme() {
        if (prefs == null || !prefs.isAutoDarkTheme()) return;
        int night = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        String target = (night == Configuration.UI_MODE_NIGHT_YES) ? prefs.getDarkThemeId() : prefs.getLightThemeId();
        if (!target.equals(prefs.getThemeId())) {
            prefs.setThemeId(target);
        }
    }

    private void clearAutoUndo() {
        lastAutoOriginal = null;
        lastAutoReplaced = null;
        lastGlideReplaced = null;
    }

    private void markSelfEdit() {
        expectingSelectionFromSelf = true;
        uiHandler.removeCallbacks(resetSelfEditFlag);
        uiHandler.postDelayed(resetSelfEditFlag, 90L);
    }

    private final Runnable resetSelfEditFlag = () -> expectingSelectionFromSelf = false;

    private void appendBuffer(String s) {
        typedBuffer.append(s);
        if (typedBuffer.length() > 220) typedBuffer.delete(0, typedBuffer.length() - 220);
    }

    private void trimBufferEnd(int n) {
        int newLen = Math.max(0, typedBuffer.length() - n);
        typedBuffer.setLength(newLen);
    }

    private void resetBufferTo(String s) {
        typedBuffer.setLength(0);
        appendBuffer(s);
    }

    private void syncBufferFromInput() {
        resetBufferTo(textBefore(200));
    }

    private String currentTextForLookup(int max) {
        if (typedBuffer.length() > 0) {
            return typedBuffer.length() > max
                ? typedBuffer.substring(typedBuffer.length() - max)
                : typedBuffer.toString();
        }
        return textBefore(max);
    }

    private String textBefore(int n) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return "";
        try {
            CharSequence cs = ic.getTextBeforeCursor(n, 0);
            return cs != null ? cs.toString() : "";
        } catch (Exception e) {
            return "";
        }
    }

    @Override public void onUpdateSelection(int oldSelStart, int oldSelEnd, int newSelStart, int newSelEnd, int candidatesStart, int candidatesEnd) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd);
        hasSelection = (newSelStart >= 0 && newSelEnd >= 0 && newSelStart != newSelEnd);
        if (!expectingSelectionFromSelf) {
            clearAutoUndo();
            lastWasSuggestionSpace = false;
            syncBufferFromInput();
            if (toolbar != null) updateSuggestions();
            if (translateOpen && translateBar != null && !isPasswordField) translateBar.updateTranslation(currentTextForLookup(200));
        }
    }

    @Override public void onStartInputView(EditorInfo info, boolean restarting) {
        super.onStartInputView(info, restarting);
        currentEditorInfo = info;
        lastVoiceInsertedLen = 0;
        lastSpaceMs = 0L;
        lastWasSuggestionSpace = false;
        clearAutoUndo();
        syncAutoDarkTheme();

        // Smart EditorInfo field detection
        isPasswordField = false;
        isNumericField = false;
        isEmailOrUri = false;
        if (info != null) {
            int cls = info.inputType & InputType.TYPE_MASK_CLASS;
            int var = info.inputType & InputType.TYPE_MASK_VARIATION;
            isPasswordField = (cls == InputType.TYPE_CLASS_TEXT && (
                var == InputType.TYPE_TEXT_VARIATION_PASSWORD
                || var == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                || var == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD))
                || (cls == InputType.TYPE_CLASS_NUMBER && var == InputType.TYPE_NUMBER_VARIATION_PASSWORD);
            isNumericField = (cls == InputType.TYPE_CLASS_NUMBER
                || cls == InputType.TYPE_CLASS_PHONE
                || cls == InputType.TYPE_CLASS_DATETIME);
            isEmailOrUri = (cls == InputType.TYPE_CLASS_TEXT && (
                var == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
                || var == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS
                || var == InputType.TYPE_TEXT_VARIATION_URI));

            currentAction = info.imeOptions & EditorInfo.IME_MASK_ACTION;
            switch (currentAction) {
                case EditorInfo.IME_ACTION_SEND: keyView.setEnterLabel("Send"); break;
                case EditorInfo.IME_ACTION_SEARCH: keyView.setEnterLabel("Search"); break;
                case EditorInfo.IME_ACTION_GO: keyView.setEnterLabel("Go"); break;
                case EditorInfo.IME_ACTION_DONE: keyView.setEnterLabel("Done"); break;
                case EditorInfo.IME_ACTION_NEXT: keyView.setEnterLabel("Next"); break;
                default: keyView.setEnterLabel(null);
            }
        }

        syncBufferFromInput();
        applyAllThemes();
        if (isNumericField) showDrawer("numpad");
        else if ("numpad".equals(activeDrawer)) showDrawer("keys");
        autoUpdateShift();
        updateSuggestions();
        if (translateOpen && !isPasswordField) translateBar.updateTranslation(currentTextForLookup(200));
    }

    @Override public void onFinishInputView(boolean finishingInput) {
        if (voiceEngine != null && voiceEngine.isListening()) voiceEngine.stop();
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) { try { ic.finishComposingText(); } catch (Exception ignored) {} }
        super.onFinishInputView(finishingInput);
    }

    private void showDrawer(String name) {
        if ("voice".equals(activeDrawer) && !"voice".equals(name) && voiceEngine != null && voiceEngine.isListening()) {
            voiceEngine.stop();
        }
        activeDrawer = name;
        toolbar.setActiveDrawer(name);
        keyView.setVisibility("keys".equals(name) ? View.VISIBLE : View.GONE);
        clipboardDrawer.setVisibility("clipboard".equals(name) ? View.VISIBLE : View.GONE);
        emojiDrawer.setVisibility("emoji".equals(name) ? View.VISIBLE : View.GONE);
        themesDrawer.setVisibility("themes".equals(name) ? View.VISIBLE : View.GONE);
        ghostDrawer.setVisibility("ghost".equals(name) ? View.VISIBLE : View.GONE);
        languageDrawer.setVisibility("languages".equals(name) ? View.VISIBLE : View.GONE);
        gifDrawer.setVisibility("gif".equals(name) ? View.VISIBLE : View.GONE);
        voiceDrawer.setVisibility("voice".equals(name) ? View.VISIBLE : View.GONE);
        toolsDrawer.setVisibility("tools".equals(name) ? View.VISIBLE : View.GONE);
        textEditDrawer.setVisibility("textedit".equals(name) ? View.VISIBLE : View.GONE);
        calcDrawer.setVisibility("calc".equals(name) ? View.VISIBLE : View.GONE);
        numPadDrawer.setVisibility("numpad".equals(name) ? View.VISIBLE : View.GONE);
        snippetsDrawer.setVisibility("snippets".equals(name) ? View.VISIBLE : View.GONE);
        symbolsDrawer.setVisibility("symbols".equals(name) ? View.VISIBLE : View.GONE);
        fontStylesDrawer.setVisibility("fonts".equals(name) ? View.VISIBLE : View.GONE);
        aiDrawer.setVisibility("ai".equals(name) ? View.VISIBLE : View.GONE);

        if ("clipboard".equals(name)) clipboardDrawer.refresh();
        else if ("emoji".equals(name)) emojiDrawer.refresh();
        else if ("themes".equals(name)) themesDrawer.refresh();
        else if ("ghost".equals(name)) ghostDrawer.refresh();
        else if ("languages".equals(name)) languageDrawer.refresh();
        else if ("gif".equals(name)) gifDrawer.refresh();
        else if ("voice".equals(name)) {
            voiceDrawer.setPermissionGranted(voiceEngine != null && voiceEngine.hasMicPermission());
            voiceDrawer.refresh();
        } else if ("tools".equals(name)) toolsDrawer.refresh();
        else if ("textedit".equals(name)) textEditDrawer.refresh();
        else if ("calc".equals(name)) calcDrawer.refresh();
        else if ("numpad".equals(name)) numPadDrawer.refresh();
        else if ("snippets".equals(name)) snippetsDrawer.refresh();
        else if ("symbols".equals(name)) symbolsDrawer.refresh();
        else if ("fonts".equals(name)) fontStylesDrawer.refresh();
        else if ("ai".equals(name)) aiDrawer.refresh();
        else keyView.refreshTheme();
    }

    private void applyAllThemes() {
        cachedHapticEnabled = prefs.isHapticEnabled();
        cachedKeyFeel = prefs.getKeyFeel();
        cachedHapticStrength = prefs.getHapticStrength();
        PredictionEngine.blockExplicit = prefs.isBlockExplicitEnabled();
        if ("custom".equals(prefs.getThemeId())) TypewriterTheme.syncCustom(prefs);
        if (sound != null) sound.refreshPrefs();
        if (root != null) root.setBackgroundColor(prefs.getTheme().deckBottom);
        toolbar.setIncognito(prefs.isIncognitoMode());
        toolbar.setAiReady(LocalAiEngine.getInstance(this).isReady());
        toolbar.applyTheme();
        if (translateOpen) translateBar.applyTheme();
        keyView.refreshTheme();

        // Only rebuild the CURRENTLY VISIBLE drawer — hidden drawers refresh lazily in showDrawer()!
        // Fixes massive 300-800ms lag when tapping text fields, rotating, or switching themes!
        if ("clipboard".equals(activeDrawer)) clipboardDrawer.refresh();
        else if ("emoji".equals(activeDrawer)) emojiDrawer.refresh();
        else if ("themes".equals(activeDrawer)) themesDrawer.refresh();
        else if ("ghost".equals(activeDrawer)) ghostDrawer.refresh();
        else if ("languages".equals(activeDrawer)) languageDrawer.refresh();
        else if ("gif".equals(activeDrawer)) gifDrawer.applyThemeOnly();
        else if ("voice".equals(activeDrawer)) voiceDrawer.refresh();
        else if ("tools".equals(activeDrawer)) toolsDrawer.refresh();
        else if ("textedit".equals(activeDrawer)) textEditDrawer.refresh();
        else if ("calc".equals(activeDrawer)) calcDrawer.refresh();
        else if ("numpad".equals(activeDrawer)) numPadDrawer.refresh();
        else if ("snippets".equals(activeDrawer)) snippetsDrawer.refresh();
        else if ("symbols".equals(activeDrawer)) symbolsDrawer.refresh();
        else if ("fonts".equals(activeDrawer)) fontStylesDrawer.refresh();
        else if ("ai".equals(activeDrawer)) aiDrawer.refresh();
    }

    private void commitVoiceText(String text, boolean replacePrevious) {
        if (text == null || text.trim().isEmpty()) return;
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        String clean = text.trim();
        if (replacePrevious && lastVoiceInsertedLen > 0) {
            markSelfEdit();
            ic.deleteSurroundingText(lastVoiceInsertedLen, 0);
            trimBufferEnd(lastVoiceInsertedLen);
            lastVoiceInsertedLen = 0;
        }
        String prev = currentTextForLookup(2);
        boolean needSpace = !prev.isEmpty() && !Character.isWhitespace(prev.charAt(prev.length() - 1));
        String out = (needSpace ? " " : "") + clean + " ";
        markSelfEdit();
        ic.commitText(out, 1);
        appendBuffer(out);
        lastVoiceInsertedLen = out.length();
        lastWasSuggestionSpace = false;
        clearAutoUndo();
        autoUpdateShift();
        updateSuggestions();
        if (translateOpen && !isPasswordField) translateBar.updateTranslation(currentTextForLookup(200));
    }

    private void commitGifOrFallback(GifEngine.GifEntry entry, File file, String error) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        boolean sentMedia = false;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N_MR1 && file != null && file.exists() && editorInfoSupportsGif(currentEditorInfo)) {
            try {
                Uri uri = GifFileProvider.uriForFile(file.getName());
                ClipDescription desc = new ClipDescription(entry.title, new String[]{"image/gif"});
                Uri link = Uri.parse(entry.webUrl);
                InputContentInfo contentInfo = new InputContentInfo(uri, desc, link);
                sentMedia = ic.commitContent(contentInfo, InputConnection.INPUT_CONTENT_GRANT_READ_URI_PERMISSION, null);
            } catch (Exception ignored) {
                sentMedia = false;
            }
        }
        if (sentMedia) {
            Toast.makeText(this, "Sent " + entry.title + " GIF", Toast.LENGTH_SHORT).show();
        } else {
            String prev = currentTextForLookup(1);
            boolean needSp = !prev.isEmpty() && !Character.isWhitespace(prev.charAt(prev.length() - 1));
            String out = (needSp ? " " : "") + entry.webUrl + " ";
            markSelfEdit();
            ic.commitText(out, 1);
            appendBuffer(out);
            clearAutoUndo();
            String msg = (error != null) ? "GIF download failed — inserted link" : "App doesn't accept GIFs — inserted link";
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
            updateSuggestions();
        }
    }

    private boolean editorInfoSupportsGif(EditorInfo info) {
        if (info == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1 || info.contentMimeTypes == null) return false;
        for (String mime : info.contentMimeTypes) {
            if ("image/gif".equalsIgnoreCase(mime) || "image/*".equalsIgnoreCase(mime) || "*/*".equals(mime)) return true;
        }
        return false;
    }

    private void openCompanion(boolean requestMic) {
        openCompanion(requestMic, false);
    }

    private void openCompanion(boolean requestMic, boolean openAiTab) {
        try {
            Intent intent = new Intent(this, MainActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (requestMic) intent.putExtra("request_mic", true);
            if (openAiTab) intent.putExtra("open_ai_tab", true);
            startActivity(intent);
        } catch (Exception ignored) {}
    }

    @Override public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (level >= TRIM_MEMORY_RUNNING_CRITICAL || level >= TRIM_MEMORY_COMPLETE) {
            LocalAiEngine.getInstance(this).unloadIfIdle();
        }
    }

    private void autoUpdateShift() {
        if (isPasswordField || isEmailOrUri || isNumericField) return;
        if (!keyView.getActiveLayout().isCased) {
            if (keyView.shiftState != TypewriterKeyView.ShiftState.OFF) keyView.setShiftState(TypewriterKeyView.ShiftState.OFF);
            return;
        }
        if (keyView.shiftState == TypewriterKeyView.ShiftState.LOCK) return;
        String before = currentTextForLookup(4);
        keyView.setShiftState((before.isEmpty() || SENTENCE_END.matcher(before).find())
            ? TypewriterKeyView.ShiftState.ONCE : TypewriterKeyView.ShiftState.OFF);
    }

    private void updateSuggestions() {
        if (isPasswordField) {
            predGen.incrementAndGet();
            lastResult = new PredictionEngine.Result(Arrays.asList("", "", ""), 1, null);
            lastResultToken = "";
            if (keyView != null) keyView.setLikelyNext(null);
            toolbar.setSuggestions(lastResult.suggestions, false, 1);
            return;
        }
        if (isEmailOrUri) {
            predGen.incrementAndGet();
            String before = currentTextForLookup(40);
            List<String> chips = before.contains("@")
                ? Arrays.asList(".com", ".in", ".org")
                : Arrays.asList("@", ".com", "/");
            lastResult = new PredictionEngine.Result(chips, 1, null);
            lastResultToken = "";
            if (keyView != null) keyView.setLikelyNext(null);
            toolbar.setSuggestions(chips, false, 1);
            return;
        }

        final String before = currentTextForLookup(80);
        final String lang = prefs.getActiveLang();
        final boolean emojiHints = prefs.isEmojiSuggestEnabled();
        final boolean autoCorrectOn = prefs.isAutoCorrectEnabled();

        // Instant O(1) path for empty / whitespace (zero thread hop!)
        if (before.isEmpty() || Character.isWhitespace(before.charAt(before.length() - 1))) {
            predGen.incrementAndGet();
            PredictionEngine.Result res = PredictionEngine.analyze(before, lang);
            lastResult = res;
            lastResultToken = "";
            if (keyView != null) keyView.setLikelyNext(null);
            toolbar.setSuggestions(res.suggestions, false, res.primaryIndex);
            return;
        }

        String[] pts = before.split("\\s+");
        final String rawTok = pts[pts.length - 1];
        final String cleanTok = rawTok.replaceAll("^[^\\p{L}\\p{M}']+|[^\\p{L}\\p{M}']+$", "");
        final int gen = predGen.incrementAndGet();

        // Offload prefix + Damerau-Levenshtein fuzzy search + Smart Tap probabilities off the UI thread!
        predExec.execute(() -> {
            if (gen != predGen.get()) return;
            PredictionEngine.Result res = PredictionEngine.analyze(before, lang);
            final float[] nextProbs = cleanTok.isEmpty() ? null : PredictionEngine.likelyNextLetters(lang, cleanTok);
            if (gen != predGen.get()) return;
            final List<String> show = new java.util.ArrayList<>(res.suggestions);
            if (emojiHints && !cleanTok.isEmpty()) {
                String em = FancyTextEngine.emojiFor(cleanTok);
                if (em != null && !show.contains(em)) {
                    if (show.size() > 2 && show.get(2).isEmpty()) show.set(2, em);
                    else if (show.size() > 0 && show.get(0).isEmpty()) show.set(0, em);
                }
            }
            uiHandler.post(() -> {
                if (gen != predGen.get() || toolbar == null) return;
                lastResult = res;
                lastResultToken = cleanTok;
                if (keyView != null) keyView.setLikelyNext(nextProbs);
                boolean highlight = autoCorrectOn && res.autoCorrectTarget != null;
                toolbar.setSuggestions(show, highlight, res.primaryIndex);
            });
        });
    }

    private void playFeedback(String kind) {
        if ("tick".equals(kind)) {
            if (cachedHapticEnabled) Haptics.triggerCached(keyView, this, cachedKeyFeel, cachedHapticStrength, "tick");
            return;
        }
        if ("lp".equals(kind)) {
            if (cachedHapticEnabled) Haptics.triggerCached(keyView, this, cachedKeyFeel, cachedHapticStrength, "lp");
            return;
        }
        if ("space".equals(kind)) sound.playSpace();
        else if ("back".equals(kind)) sound.playBackspace();
        else if ("enter".equals(kind)) sound.playEnterBell();
        else sound.playKey();

        if (cachedHapticEnabled) Haptics.triggerCached(keyView, this, cachedKeyFeel, cachedHapticStrength, kind);
    }

    @Override public void onDestroy() {
        predGen.incrementAndGet();
        predExec.shutdownNow();
        uiHandler.removeCallbacksAndMessages(null);
        try { if (clipboardManager != null) clipboardManager.removePrimaryClipChangedListener(clipListener); } catch (Exception ignored) {}
        if (voiceEngine != null) voiceEngine.destroy();
        sound.release();
        super.onDestroy();
    }
}
