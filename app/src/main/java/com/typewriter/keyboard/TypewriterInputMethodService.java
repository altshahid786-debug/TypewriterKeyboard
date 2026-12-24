package com.typewriter.keyboard;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.inputmethodservice.InputMethodService;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import java.util.regex.Pattern;

public class TypewriterInputMethodService extends InputMethodService {
    private static final Pattern SENTENCE_END = Pattern.compile("[.!?\\n]\\s*$");

    private Prefs prefs;
    private SoundEngine sound;
    private ClipboardManager clipboardManager;

    private KeyboardDrawers.TranslateBarView translateBar;
    private KeyboardToolbarView toolbar;
    private TypewriterKeyView keyView;
    private KeyboardDrawers.ClipboardDrawerView clipboardDrawer;
    private KeyboardDrawers.EmojiDrawerView emojiDrawer;
    private KeyboardDrawers.ThemesDrawerView themesDrawer;
    private KeyboardDrawers.GhostDrawerView ghostDrawer;

    private String activeDrawer = "keys";
    private boolean translateOpen = false;
    private long lastShiftTapMs = 0L;
    private int currentAction = EditorInfo.IME_ACTION_UNSPECIFIED;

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
        sound = new SoundEngine(this, prefs);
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
                CharSequence before = ic.getTextBeforeCursor(200, 0);
                if (before != null && before.length() > 0) ic.deleteSurroundingText(before.length(), 0);
                ic.commitText(translated, 1);
                prefs.addClip(translated, false);
                updateSuggestions();
            },
            phrase -> {
                playFeedback("key");
                InputConnection ic = getCurrentInputConnection();
                if (ic == null) return;
                CharSequence before = ic.getTextBeforeCursor(200, 0);
                if (before != null && before.length() > 0) ic.deleteSurroundingText(before.length(), 0);
                ic.commitText(phrase, 1);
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
            @Override public void onTranslateClick() {
                playFeedback("key");
                translateOpen = !translateOpen;
                translateBar.setVisibility(translateOpen ? View.VISIBLE : View.GONE);
                toolbar.setTranslateOpen(translateOpen);
                if (translateOpen) translateBar.updateTranslation(textBefore(200));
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
                String before = textBefore(40);
                if (!before.isEmpty() && !Character.isWhitespace(before.charAt(before.length() - 1))) {
                    int n = 0;
                    for (int i = before.length() - 1; i >= 0 && !Character.isWhitespace(before.charAt(i)); i--) n++;
                    ic.deleteSurroundingText(n, 0);
                }
                ic.commitText(word + " ", 1);
                if (keyView.shiftState == TypewriterKeyView.ShiftState.ONCE) keyView.setShiftState(TypewriterKeyView.ShiftState.OFF);
                updateSuggestions();
                if (translateOpen) translateBar.updateTranslation(textBefore(200));
            }
        };

        keyView = new TypewriterKeyView(this, prefs);
        keyView.listener = new TypewriterKeyView.Listener() {
            @Override public void onKeyChar(String ch) {
                InputConnection ic = getCurrentInputConnection();
                if (ic == null) return;
                ic.commitText(ch, 1);
                if (keyView.layer == TypewriterKeyView.KeyboardLayer.ABC && keyView.shiftState == TypewriterKeyView.ShiftState.ONCE) {
                    keyView.setShiftState(TypewriterKeyView.ShiftState.OFF);
                }
                updateSuggestions();
                if (translateOpen) translateBar.updateTranslation(textBefore(200));
            }
            @Override public void onBackspace() { doBackspace(); }
            @Override public void onSpace() {
                InputConnection ic = getCurrentInputConnection();
                if (ic == null) return;
                ic.commitText(" ", 1);
                autoUpdateShift();
                updateSuggestions();
                if (translateOpen) translateBar.updateTranslation(textBefore(200));
            }
            @Override public void onEnter() {
                InputConnection ic = getCurrentInputConnection();
                if (ic == null) return;
                switch (currentAction) {
                    case EditorInfo.IME_ACTION_SEND:
                    case EditorInfo.IME_ACTION_SEARCH:
                    case EditorInfo.IME_ACTION_GO:
                    case EditorInfo.IME_ACTION_DONE:
                    case EditorInfo.IME_ACTION_NEXT:
                        ic.performEditorAction(currentAction);
                        break;
                    default:
                        ic.commitText("\n", 1);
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
            @Override public void onKeyFeedback(String kind) { playFeedback(kind); }
        };

        clipboardDrawer = new KeyboardDrawers.ClipboardDrawerView(
            this, prefs,
            clip -> {
                playFeedback("key");
                InputConnection ic = getCurrentInputConnection();
                if (ic == null) return;
                String prev = textBefore(1);
                boolean needSp = !prev.isEmpty() && !Character.isWhitespace(prev.charAt(0));
                ic.commitText((needSp ? " " : "") + clip, 1);
                updateSuggestions();
            },
            () -> {
                InputConnection ic = getCurrentInputConnection();
                if (ic == null) return;
                CharSequence sel = ic.getSelectedText(0);
                String txt = (sel != null && sel.length() > 0) ? sel.toString() : textBefore(200);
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
                if (ic != null) ic.commitText(em, 1);
                updateSuggestions();
            },
            this::doBackspace,
            () -> showDrawer("keys")
        );
        emojiDrawer.setVisibility(View.GONE);

        themesDrawer = new KeyboardDrawers.ThemesDrawerView(this, prefs, this::applyAllThemes, () -> showDrawer("keys"));
        themesDrawer.setVisibility(View.GONE);

        ghostDrawer = new KeyboardDrawers.GhostDrawerView(
            this, prefs,
            txt -> {
                playFeedback("key");
                InputConnection ic = getCurrentInputConnection();
                if (ic != null) ic.commitText(txt, 1);
            },
            () -> sound.playBellOnly(),
            () -> showDrawer("keys")
        );
        ghostDrawer.setVisibility(View.GONE);

        FrameLayout frame = new FrameLayout(this);
        frame.addView(keyView);
        frame.addView(clipboardDrawer);
        frame.addView(emojiDrawer);
        frame.addView(themesDrawer);
        frame.addView(ghostDrawer);

        root.addView(translateBar);
        root.addView(toolbar);
        root.addView(frame);
        return root;
    }

    private void doBackspace() {
        playFeedback("back");
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        CharSequence sel = ic.getSelectedText(0);
        if (sel != null && sel.length() > 0) {
            ic.commitText("", 1);
        } else {
            String before = textBefore(4);
            if (before.length() >= 2 && Character.isLowSurrogate(before.charAt(before.length() - 1))
                && Character.isHighSurrogate(before.charAt(before.length() - 2))) {
                ic.deleteSurroundingText(2, 0);
            } else {
                ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL));
                ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL));
            }
        }
        autoUpdateShift();
        updateSuggestions();
        if (translateOpen) translateBar.updateTranslation(textBefore(200));
    }

    private String textBefore(int n) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return "";
        CharSequence cs = ic.getTextBeforeCursor(n, 0);
        return cs != null ? cs.toString() : "";
    }

    @Override public void onStartInputView(EditorInfo info, boolean restarting) {
        super.onStartInputView(info, restarting);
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
        if (translateOpen) translateBar.updateTranslation(textBefore(200));
    }

    private void showDrawer(String name) {
        activeDrawer = name;
        toolbar.setActiveDrawer(name);
        keyView.setVisibility("keys".equals(name) ? View.VISIBLE : View.GONE);
        clipboardDrawer.setVisibility("clipboard".equals(name) ? View.VISIBLE : View.GONE);
        emojiDrawer.setVisibility("emoji".equals(name) ? View.VISIBLE : View.GONE);
        themesDrawer.setVisibility("themes".equals(name) ? View.VISIBLE : View.GONE);
        ghostDrawer.setVisibility("ghost".equals(name) ? View.VISIBLE : View.GONE);
        if ("clipboard".equals(name)) clipboardDrawer.refresh();
        else if ("emoji".equals(name)) emojiDrawer.refresh();
        else if ("themes".equals(name)) themesDrawer.refresh();
        else if ("ghost".equals(name)) ghostDrawer.refresh();
        else keyView.refreshTheme();
    }

    private void applyAllThemes() {
        toolbar.applyTheme();
        translateBar.applyTheme();
        keyView.refreshTheme();
        clipboardDrawer.refresh();
        emojiDrawer.refresh();
        themesDrawer.refresh();
        ghostDrawer.refresh();
    }

    private void autoUpdateShift() {
        if (keyView.shiftState == TypewriterKeyView.ShiftState.LOCK) return;
        String before = textBefore(4);
        keyView.setShiftState((before.isEmpty() || SENTENCE_END.matcher(before).find())
            ? TypewriterKeyView.ShiftState.ONCE : TypewriterKeyView.ShiftState.OFF);
    }

    private void updateSuggestions() {
        toolbar.setSuggestions(PredictionEngine.suggest(textBefore(60)));
    }

    private void playFeedback(String kind) {
        if ("space".equals(kind)) sound.playSpace();
        else if ("back".equals(kind)) sound.playBackspace();
        else if ("enter".equals(kind)) sound.playEnterBell();
        else sound.playKey();

        if (prefs.isHapticEnabled()) {
            try {
                Vibrator v = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
                if (v != null && v.hasVibrator()) {
                    long ms = "soft".equals(prefs.getKeyFeel()) ? 10L : ("heavy".equals(prefs.getKeyFeel()) ? 24L : 16L);
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
                    } else {
                        v.vibrate(ms);
                    }
                }
            } catch (Exception ignored) {}
        }
    }

    @Override public void onDestroy() {
        try { if (clipboardManager != null) clipboardManager.removePrimaryClipChangedListener(clipListener); } catch (Exception ignored) {}
        sound.release();
        super.onDestroy();
    }
}
