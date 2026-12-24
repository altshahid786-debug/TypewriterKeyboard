package com.typewriter.keyboard;

import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.inputmethodservice.InputMethodService;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputContentInfo;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.Toast;
import java.io.File;
import java.util.List;
import java.util.regex.Pattern;

public class TypewriterInputMethodService extends InputMethodService {
    private static final Pattern SENTENCE_END = Pattern.compile("[.!?\\n]\\s*$");

    private Prefs prefs;
    private SoundEngine sound;
    private VoiceEngine voiceEngine;
    private ClipboardManager clipboardManager;
    private final Handler uiHandler = new Handler(Looper.getMainLooper());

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

    private String activeDrawer = "keys";
    private boolean translateOpen = false;
    private long lastShiftTapMs = 0L;
    private int currentAction = EditorInfo.IME_ACTION_UNSPECIFIED;
    private EditorInfo currentEditorInfo = null;

    // Local synchronous mirror of text before cursor so suggestions NEVER lag behind app IPC!
    private final StringBuilder typedBuffer = new StringBuilder();
    private PredictionEngine.Result lastResult = PredictionEngine.analyze("");
    // Undo state when Space triggers an autocorrect
    private String lastAutoOriginal = null;
    private String lastAutoReplaced = null;
    private int lastVoiceInsertedLen = 0;
    private boolean expectingSelectionFromSelf = false;

    private final ClipboardManager.OnPrimaryClipChangedListener clipListener = () -> {
        try {
            if (clipboardManager == null) return;
            ClipData clip = clipboardManager.getPrimaryClip();
            if (clip != null && clip.getItemCount() > 0) {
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
        PredictionEngine.init(this, prefs);
        sound = new SoundEngine(this, prefs);
        voiceEngine = new VoiceEngine(this, prefs, new VoiceEngine.Listener() {
            @Override public void onStateChanged(boolean listening, String status) {
                uiHandler.post(() -> {
                    if (toolbar != null) toolbar.setVoiceActive(listening);
                    if (voiceDrawer != null) voiceDrawer.setVoiceState(listening, status);
                });
            }
            @Override public void onRmsLevel(float normalized0to1) {
                uiHandler.post(() -> {
                    if (voiceDrawer != null) voiceDrawer.setRms(normalized0to1);
                });
            }
            @Override public void onPartialText(String partial) {
                uiHandler.post(() -> {
                    if (voiceDrawer != null) voiceDrawer.setPartial(partial);
                });
            }
            @Override public void onFinalText(String best, List<String> alternatives) {
                uiHandler.post(() -> {
                    commitVoiceText(best, false);
                    if (voiceDrawer != null) voiceDrawer.setFinalResult(best, alternatives);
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

    @Override public View onCreateInputView() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);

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
                prefs.addClip(translated, false);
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
                if (translateOpen) translateBar.updateTranslation(currentTextForLookup(200));
            }
            @Override public void onClipboardClick() {
                playFeedback("key");
                toolbar.setShowClipDot(false);
                showDrawer("clipboard".equals(activeDrawer) ? "keys" : "clipboard");
            }
            @Override public void onGhostClick() { playFeedback("key"); showDrawer("ghost".equals(activeDrawer) ? "keys" : "ghost"); }
            @Override public void onSuggestionClick(String word) {
                playFeedback("key");
                InputConnection ic = getCurrentInputConnection();
                if (ic == null) return;
                String before = typedBuffer.toString();
                if (before.isEmpty()) before = textBefore(60);
                String activeClean = "";
                if (!before.isEmpty() && !Character.isWhitespace(before.charAt(before.length() - 1))) {
                    String[] pts = before.split("\\s+");
                    activeClean = pts[pts.length - 1].replaceAll("^[^\\p{L}\\p{M}']+|[^\\p{L}\\p{M}']+$", "");
                    int n = 0;
                    for (int i = before.length() - 1; i >= 0 && !Character.isWhitespace(before.charAt(i)); i--) n++;
                    markSelfEdit();
                    ic.deleteSurroundingText(n, 0);
                    trimBufferEnd(n);
                }
                // Explicitly keeping a verbatim word teaches it to the personal dictionary!
                if (!activeClean.isEmpty() && word.equals(activeClean) && lastResult.suggestions.size() > 1
                    && !word.equalsIgnoreCase(lastResult.suggestions.get(1))) {
                    PredictionEngine.learnWordExplicit(prefs, prefs.getActiveLang(), activeClean);
                }
                markSelfEdit();
                ic.commitText(word + " ", 1);
                appendBuffer(word + " ");
                clearAutoUndo();
                if (keyView.shiftState == TypewriterKeyView.ShiftState.ONCE) keyView.setShiftState(TypewriterKeyView.ShiftState.OFF);
                updateSuggestions();
                if (translateOpen) translateBar.updateTranslation(currentTextForLookup(200));
            }
        };

        keyView = new TypewriterKeyView(this, prefs);
        keyView.listener = new TypewriterKeyView.Listener() {
            @Override public void onKeyChar(String ch) {
                InputConnection ic = getCurrentInputConnection();
                if (ic == null) return;
                markSelfEdit();
                ic.commitText(ch, 1);
                appendBuffer(ch);
                clearAutoUndo();
                if (keyView.layer == TypewriterKeyView.KeyboardLayer.ABC && keyView.shiftState == TypewriterKeyView.ShiftState.ONCE) {
                    keyView.setShiftState(TypewriterKeyView.ShiftState.OFF);
                }
                updateSuggestions();
                if (translateOpen) translateBar.updateTranslation(currentTextForLookup(200));
            }
            @Override public void onBackspace() { doBackspace(); }
            @Override public void onSpace() {
                InputConnection ic = getCurrentInputConnection();
                if (ic == null) return;
                String target = prefs.isAutoCorrectEnabled() ? lastResult.autoCorrectTarget : null;
                String buf = typedBuffer.toString();
                String cleanTok = "";
                String rawTok = "";
                if (!buf.isEmpty() && !Character.isWhitespace(buf.charAt(buf.length() - 1))) {
                    String[] parts = buf.split("\\s+");
                    rawTok = parts[parts.length - 1];
                    cleanTok = rawTok.replaceAll("^[^\\p{L}\\p{M}']+|[^\\p{L}\\p{M}']+$", "");
                }
                // Auto-correct misspelled word / contraction / accent on Space when enabled!
                if (target != null && !cleanTok.isEmpty() && !cleanTok.equals(target) && rawTok.equals(cleanTok)) {
                    markSelfEdit();
                    ic.deleteSurroundingText(cleanTok.length(), 0);
                    trimBufferEnd(cleanTok.length());
                    markSelfEdit();
                    ic.commitText(target + " ", 1);
                    appendBuffer(target + " ");
                    lastAutoOriginal = cleanTok;
                    lastAutoReplaced = target + " ";
                    autoUpdateShift();
                    updateSuggestions();
                    if (translateOpen) translateBar.updateTranslation(currentTextForLookup(200));
                    return;
                }
                if (!cleanTok.isEmpty()) {
                    PredictionEngine.noteTypedWord(prefs, prefs.getActiveLang(), cleanTok);
                }
                clearAutoUndo();
                markSelfEdit();
                ic.commitText(" ", 1);
                appendBuffer(" ");
                autoUpdateShift();
                updateSuggestions();
                if (translateOpen) translateBar.updateTranslation(currentTextForLookup(200));
            }
            @Override public void onEnter() {
                InputConnection ic = getCurrentInputConnection();
                if (ic == null) return;
                clearAutoUndo();
                switch (currentAction) {
                    case EditorInfo.IME_ACTION_SEND:
                    case EditorInfo.IME_ACTION_SEARCH:
                    case EditorInfo.IME_ACTION_GO:
                    case EditorInfo.IME_ACTION_DONE:
                    case EditorInfo.IME_ACTION_NEXT:
                        ic.performEditorAction(currentAction);
                        typedBuffer.setLength(0);
                        break;
                    default:
                        markSelfEdit();
                        ic.commitText("\n", 1);
                        appendBuffer("\n");
                }
                autoUpdateShift();
                updateSuggestions();
            }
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
            @Override public void onLanguagePickerTap() {
                showDrawer("languages");
            }
            @Override public void onKeyFeedback(String kind) { playFeedback(kind); }
        };

        clipboardDrawer = new KeyboardDrawers.ClipboardDrawerView(
            this, prefs,
            clip -> {
                playFeedback("key");
                InputConnection ic = getCurrentInputConnection();
                if (ic == null) return;
                String prev = currentTextForLookup(1);
                boolean needSp = !prev.isEmpty() && !Character.isWhitespace(prev.charAt(prev.length() - 1));
                String out = (needSp ? " " : "") + clip;
                markSelfEdit();
                ic.commitText(out, 1);
                appendBuffer(out);
                clearAutoUndo();
                updateSuggestions();
            },
            () -> {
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
            em -> {
                playFeedback("key");
                InputConnection ic = getCurrentInputConnection();
                if (ic != null) {
                    markSelfEdit();
                    ic.commitText(em, 1);
                    appendBuffer(em);
                }
                clearAutoUndo();
                updateSuggestions();
            },
            this::doBackspace,
            () -> showDrawer("keys")
        );
        emojiDrawer.onOpenGif = () -> showDrawer("gif");
        emojiDrawer.setVisibility(View.GONE);

        themesDrawer = new KeyboardDrawers.ThemesDrawerView(this, prefs, this::applyAllThemes, () -> showDrawer("keys"));
        themesDrawer.onOpenLanguages = () -> showDrawer("languages");
        themesDrawer.setVisibility(View.GONE);

        ghostDrawer = new KeyboardDrawers.GhostDrawerView(
            this, prefs,
            txt -> {
                playFeedback("key");
                InputConnection ic = getCurrentInputConnection();
                if (ic != null) {
                    markSelfEdit();
                    ic.commitText(txt, 1);
                    appendBuffer(txt);
                }
                clearAutoUndo();
            },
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
            () -> currentTextForLookup(24),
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
            () -> showDrawer("keys")
        );
        voiceDrawer.setVisibility(View.GONE);

        FrameLayout frame = new FrameLayout(this);
        frame.addView(keyView);
        frame.addView(clipboardDrawer);
        frame.addView(emojiDrawer);
        frame.addView(themesDrawer);
        frame.addView(ghostDrawer);
        frame.addView(languageDrawer);
        frame.addView(gifDrawer);
        frame.addView(voiceDrawer);

        root.addView(translateBar);
        root.addView(toolbar);
        root.addView(frame);
        return root;
    }

    private void doBackspace() {
        playFeedback("back");
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;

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
            if (translateOpen) translateBar.updateTranslation(currentTextForLookup(200));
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
        if (translateOpen) translateBar.updateTranslation(currentTextForLookup(200));
    }

    private void clearAutoUndo() {
        lastAutoOriginal = null;
        lastAutoReplaced = null;
    }

    private void markSelfEdit() {
        expectingSelectionFromSelf = true;
        uiHandler.removeCallbacks(resetSelfEditFlag);
        uiHandler.postDelayed(resetSelfEditFlag, 180L);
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
        if (!expectingSelectionFromSelf) {
            // User manually tapped elsewhere in the text field — resync buffer!
            clearAutoUndo();
            syncBufferFromInput();
            if (toolbar != null) updateSuggestions();
            if (translateOpen && translateBar != null) translateBar.updateTranslation(currentTextForLookup(200));
        }
    }

    @Override public void onStartInputView(EditorInfo info, boolean restarting) {
        super.onStartInputView(info, restarting);
        currentEditorInfo = info;
        lastVoiceInsertedLen = 0;
        clearAutoUndo();
        syncBufferFromInput();
        applyAllThemes();
        if (info != null) {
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
        autoUpdateShift();
        updateSuggestions();
        if (translateOpen) translateBar.updateTranslation(currentTextForLookup(200));
    }

    @Override public void onFinishInputView(boolean finishingInput) {
        if (voiceEngine != null && voiceEngine.isListening()) voiceEngine.stop();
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
        if ("clipboard".equals(name)) clipboardDrawer.refresh();
        else if ("emoji".equals(name)) emojiDrawer.refresh();
        else if ("themes".equals(name)) themesDrawer.refresh();
        else if ("ghost".equals(name)) ghostDrawer.refresh();
        else if ("languages".equals(name)) languageDrawer.refresh();
        else if ("gif".equals(name)) gifDrawer.refresh();
        else if ("voice".equals(name)) {
            voiceDrawer.setPermissionGranted(voiceEngine != null && voiceEngine.hasMicPermission());
            voiceDrawer.refresh();
        } else keyView.refreshTheme();
    }

    private void applyAllThemes() {
        toolbar.applyTheme();
        translateBar.applyTheme();
        keyView.refreshTheme();
        clipboardDrawer.refresh();
        emojiDrawer.refresh();
        themesDrawer.refresh();
        ghostDrawer.refresh();
        languageDrawer.refresh();
        gifDrawer.applyThemeOnly();
        voiceDrawer.refresh();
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
        clearAutoUndo();
        autoUpdateShift();
        updateSuggestions();
        if (translateOpen) translateBar.updateTranslation(currentTextForLookup(200));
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
        try {
            Intent intent = new Intent(this, MainActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (requestMic) intent.putExtra("request_mic", true);
            startActivity(intent);
        } catch (Exception ignored) {}
    }

    private void autoUpdateShift() {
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
        String before = currentTextForLookup(80);
        lastResult = PredictionEngine.analyze(before, prefs.getActiveLang());
        boolean highlight = prefs.isAutoCorrectEnabled() && lastResult.autoCorrectTarget != null;
        toolbar.setSuggestions(lastResult.suggestions, highlight, lastResult.primaryIndex);
    }

    private void playFeedback(String kind) {
        if ("lp".equals(kind)) {
            // Subtle tactile bump when long-press alternate strip opens
            vibrateMs(12L);
            return;
        }
        if ("space".equals(kind)) sound.playSpace();
        else if ("back".equals(kind)) sound.playBackspace();
        else if ("enter".equals(kind)) sound.playEnterBell();
        else sound.playKey();

        long ms = "soft".equals(prefs.getKeyFeel()) ? 10L : ("heavy".equals(prefs.getKeyFeel()) ? 24L : 16L);
        vibrateMs(ms);
    }

    private void vibrateMs(long ms) {
        if (!prefs.isHapticEnabled()) return;
        try {
            Vibrator v = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (v != null && v.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
                } else {
                    v.vibrate(ms);
                }
            }
        } catch (Exception ignored) {}
    }

    @Override public void onDestroy() {
        uiHandler.removeCallbacksAndMessages(null);
        try { if (clipboardManager != null) clipboardManager.removePrimaryClipChangedListener(clipListener); } catch (Exception ignored) {}
        if (voiceEngine != null) voiceEngine.destroy();
        sound.release();
        super.onDestroy();
    }
}
