package com.typewriter.keyboard;

import android.Manifest;
import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;

public class MainActivity extends Activity {
    private static final int REQ_MIC = 101;
    private Prefs prefs;
    private SoundEngine sound;
    private TypewriterKeyView preview;
    private TextView statusTv, bsTitle, micPermBtn;
    private EditText testBox;
    private LinearLayout themesWrap, bsWrap, togglesWrap, feelRow, langsWrap, voiceTogglesWrap;
    private LinearLayout proTogglesWrap, heightRow, packRow, volRow, spaceRow, oneHandRow, shapeRow, spacingRow;
    private View introOverlay;
    private final android.os.Handler introHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private Runnable introDismissRunnable;

    private int dp(float v) { return (int) (v * getResources().getDisplayMetrics().density); }
    private float dpf(float v) { return v * getResources().getDisplayMetrics().density; }

    private GradientDrawable cardBg(int fill, int stroke, int strokePx, float radiusDp) {
        return KeyboardDrawers.roundBg(fill, stroke, strokePx, dpf(radiusDp));
    }

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = new Prefs(this);
        PredictionEngine.blockExplicit = prefs.isBlockExplicitEnabled();
        PredictionEngine.init(this, prefs);
        sound = new SoundEngine(this, prefs);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#F1F3F6"));

        // Header
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(HORIZONTAL_SAFE);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setBackgroundColor(Color.parseColor("#1C2026"));
        header.setPadding(dp(18), dp(16), dp(18), dp(16));

        TextView logo = new TextView(this);
        logo.setText("T"); logo.setTextSize(20f); logo.setGravity(Gravity.CENTER);
        logo.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        logo.setTextColor(Color.parseColor("#1A1E24"));
        GradientDrawable lbg = new GradientDrawable();
        lbg.setShape(GradientDrawable.OVAL); lbg.setColor(Color.parseColor("#FBFBFD"));
        lbg.setStroke(dp(2.5f), Color.parseColor("#AEB6C2"));
        logo.setBackground(lbg);

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        titleCol.setPadding(dp(12), 0, 0, 0);
        TextView t1 = new TextView(this);
        t1.setText("Typewriter Keyboard"); t1.setTextSize(18f); t1.setTypeface(Typeface.DEFAULT_BOLD); t1.setTextColor(Color.WHITE);
        TextView t2 = new TextView(this);
        t2.setText("Developed by Md Shahid · v2.2.3"); t2.setTextSize(11.5f); t2.setTextColor(Color.parseColor("#9BA4B2"));
        titleCol.addView(t1); titleCol.addView(t2);

        TextView dingBtn = new TextView(this);
        dingBtn.setText("🔔 Ding"); dingBtn.setTextSize(12f); dingBtn.setTypeface(Typeface.DEFAULT_BOLD);
        dingBtn.setTextColor(Color.WHITE);
        dingBtn.setBackground(cardBg(Color.parseColor("#0D9488"), 0, 0, 14));
        dingBtn.setPadding(dp(12), dp(6), dp(12), dp(6));
        dingBtn.setOnClickListener(v -> sound.playBellOnly());

        header.addView(logo, new LinearLayout.LayoutParams(dp(42), dp(42)));
        header.addView(titleCol, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        header.addView(dingBtn);
        root.addView(header);

        ScrollView scroll = new ScrollView(this);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(14), dp(14), dp(14), dp(22));

        // 1. Setup card
        LinearLayout setup = new LinearLayout(this);
        setup.setOrientation(LinearLayout.VERTICAL);
        setup.setBackground(cardBg(Color.WHITE, 0x18000000, 1, 16));
        setup.setPadding(dp(14), dp(14), dp(14), dp(14));

        LinearLayout sHead = new LinearLayout(this);
        sHead.setOrientation(LinearLayout.HORIZONTAL); sHead.setGravity(Gravity.CENTER_VERTICAL);
        TextView sTitle = new TextView(this);
        sTitle.setText("Quick Setup"); sTitle.setTextSize(15f); sTitle.setTypeface(Typeface.DEFAULT_BOLD);
        sTitle.setTextColor(Color.parseColor("#1C2026"));
        statusTv = new TextView(this);
        statusTv.setTextSize(11.5f); statusTv.setTypeface(Typeface.DEFAULT_BOLD);
        statusTv.setPadding(dp(9), dp(3), dp(9), dp(3));
        sHead.addView(sTitle, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        sHead.addView(statusTv);
        setup.addView(sHead);

        LinearLayout bRow = new LinearLayout(this);
        bRow.setOrientation(LinearLayout.HORIZONTAL); bRow.setPadding(0, dp(10), 0, 0);
        TextView b1 = new TextView(this);
        b1.setText("1. Enable Keyboard"); b1.setTextSize(13f); b1.setTypeface(Typeface.DEFAULT_BOLD);
        b1.setGravity(Gravity.CENTER); b1.setTextColor(Color.WHITE);
        b1.setBackground(cardBg(Color.parseColor("#0D9488"), 0, 0, 12));
        b1.setPadding(dp(10), dp(11), dp(10), dp(11));
        b1.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));

        TextView b2 = new TextView(this);
        b2.setText("2. Switch Keyboard"); b2.setTextSize(13f); b2.setTypeface(Typeface.DEFAULT_BOLD);
        b2.setGravity(Gravity.CENTER); b2.setTextColor(Color.parseColor("#1C2026"));
        b2.setBackground(cardBg(Color.parseColor("#E9EDF2"), 0x22000000, dp(1), 12));
        b2.setPadding(dp(10), dp(11), dp(10), dp(11));
        b2.setOnClickListener(v -> {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.showInputMethodPicker();
        });

        LinearLayout.LayoutParams b1Lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        b1Lp.setMarginEnd(dp(6));
        LinearLayout.LayoutParams b2Lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        b2Lp.setMarginStart(dp(6));
        bRow.addView(b1, b1Lp); bRow.addView(b2, b2Lp);
        setup.addView(bRow);
        addCard(content, setup, 12);

        // 2. Test box
        LinearLayout testCard = new LinearLayout(this);
        testCard.setOrientation(LinearLayout.VERTICAL);
        testCard.setBackground(cardBg(Color.WHITE, 0x18000000, 1, 16));
        testCard.setPadding(dp(14), dp(12), dp(14), dp(12));

        LinearLayout th = new LinearLayout(this);
        th.setOrientation(LinearLayout.HORIZONTAL); th.setGravity(Gravity.CENTER_VERTICAL);
        TextView ttl = new TextView(this);
        ttl.setText("Try It Live"); ttl.setTextSize(14f); ttl.setTypeface(Typeface.DEFAULT_BOLD);
        ttl.setTextColor(Color.parseColor("#1C2026"));
        TextView cp = new TextView(this);
        cp.setText("Copy"); cp.setTextSize(12f); cp.setTypeface(Typeface.DEFAULT_BOLD);
        cp.setTextColor(Color.parseColor("#0F766E")); cp.setPadding(dp(10), dp(4), dp(10), dp(4));
        cp.setOnClickListener(v -> {
            String s = testBox.getText().toString();
            if (!s.trim().isEmpty()) {
                ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("Typewriter", s));
                prefs.addClip(s, false);
                Toast.makeText(this, "Copied & saved to Clipboard", Toast.LENGTH_SHORT).show();
            }
        });
        TextView cl = new TextView(this);
        cl.setText("Clear"); cl.setTextSize(12f); cl.setTextColor(Color.parseColor("#5A6370"));
        cl.setPadding(dp(8), dp(4), dp(4), dp(4));
        cl.setOnClickListener(v -> testBox.setText(""));
        th.addView(ttl, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        th.addView(cp); th.addView(cl);
        testCard.addView(th);

        testBox = new EditText(this);
        testBox.setHint("Tap here for Typewriter Keyboard, or press preview keys below…");
        testBox.setMinLines(2); testBox.setTextSize(15f);
        testBox.setTextColor(Color.parseColor("#1C2026"));
        testBox.setHintTextColor(Color.parseColor("#8C95A3"));
        testBox.setBackground(cardBg(Color.parseColor("#F7F8FA"), 0x1A000000, dp(1), 10));
        testBox.setPadding(dp(10), dp(8), dp(10), dp(8));
        LinearLayout.LayoutParams tbLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tbLp.topMargin = dp(8);
        testCard.addView(testBox, tbLp);
        addCard(content, testCard, 12);

        // 3. Interactive Mini Keyboard Preview
        LinearLayout pCard = new LinearLayout(this);
        pCard.setOrientation(LinearLayout.VERTICAL);
        pCard.setBackground(cardBg(Color.parseColor("#1C2026"), 0, 0, 18));
        pCard.setPadding(dp(6), dp(8), dp(6), dp(6));
        TextView pLbl = new TextView(this);
        pLbl.setText("Live Keyboard Preview (tap keys to hear clack!)");
        pLbl.setTextSize(11.5f); pLbl.setTextColor(Color.parseColor("#C7CED8"));
        pLbl.setGravity(Gravity.CENTER); pLbl.setPadding(0, 0, 0, dp(6));
        pCard.addView(pLbl);

        preview = new TypewriterKeyView(this, prefs);
        preview.isPreview = true;
        preview.listener = new TypewriterKeyView.Listener() {
            @Override public void onKeyChar(String ch) {
                testBox.append(ch);
                if (preview.layer == TypewriterKeyView.KeyboardLayer.ABC && preview.shiftState == TypewriterKeyView.ShiftState.ONCE) {
                    preview.setShiftState(TypewriterKeyView.ShiftState.OFF);
                }
            }
            @Override public void onBackspace() {
                sound.playBackspace();
                Haptics.trigger(preview, MainActivity.this, prefs, "back");
                Editable ed = testBox.getText();
                if (ed != null && ed.length() > 0) ed.delete(ed.length() - 1, ed.length());
            }
            @Override public void onDeleteWord() {
                sound.playBackspace();
                Haptics.trigger(preview, MainActivity.this, prefs, "back");
                Editable ed = testBox.getText();
                if (ed == null || ed.length() == 0) return;
                int i = ed.length();
                while (i > 0 && Character.isWhitespace(ed.charAt(i - 1))) i--;
                while (i > 0 && !Character.isWhitespace(ed.charAt(i - 1))) i--;
                ed.delete(i, ed.length());
            }
            @Override public void onSpace() { testBox.append(" "); }
            @Override public void onEnter() { testBox.append("\n"); }
            @Override public void onShiftTap() {
                preview.setShiftState(preview.shiftState == TypewriterKeyView.ShiftState.OFF
                    ? TypewriterKeyView.ShiftState.ONCE : (preview.shiftState == TypewriterKeyView.ShiftState.ONCE
                    ? TypewriterKeyView.ShiftState.LOCK : TypewriterKeyView.ShiftState.OFF));
            }
            @Override public void onEmojiTap() { testBox.append("😀"); }
            @Override public void onLayerToggle() {
                preview.setLayer(preview.layer == TypewriterKeyView.KeyboardLayer.ABC
                    ? TypewriterKeyView.KeyboardLayer.NUM : TypewriterKeyView.KeyboardLayer.ABC);
            }
            @Override public void onSymToggle() {
                preview.setLayer(preview.layer == TypewriterKeyView.KeyboardLayer.NUM
                    ? TypewriterKeyView.KeyboardLayer.SYM : TypewriterKeyView.KeyboardLayer.NUM);
            }
            @Override public void onLanguageCycle(int delta) {
                prefs.cycleLang(delta);
                preview.reloadLanguage();
                renderLanguages();
            }
            @Override public void onLanguagePickerTap() {
                Toast.makeText(MainActivity.this, "Swipe Spacebar or pick a language below!", Toast.LENGTH_SHORT).show();
            }
            @Override public void onCursorMove(int deltaChars) {
                int pos = testBox.getSelectionStart();
                int len = testBox.getText() != null ? testBox.getText().length() : 0;
                if (pos < 0) pos = len;
                int next = Math.max(0, Math.min(len, pos + deltaChars));
                testBox.setSelection(next);
            }
            @Override public void onGlidePath(float[] pathX, float[] pathY, int count, java.util.Map<Character, float[]> keyCoords, float keyUnit, String fallbackSeq) {
                java.util.List<String> cands = PredictionEngine.predictGlidePath(prefs.getActiveLang(), pathX, pathY, count, keyCoords, keyUnit);
                if (cands == null || cands.isEmpty()) {
                    cands = PredictionEngine.predictGlide(prefs.getActiveLang(), fallbackSeq);
                }
                if (cands != null && !cands.isEmpty()) {
                    testBox.append(cands.get(0) + " ");
                    sound.playSpace();
                }
            }
            @Override public void onOneHandedChange(String mode) {
                prefs.setOneHandedMode(mode);
                refreshAll();
            }
            @Override public void onKeyFeedback(String kind) {
                Haptics.trigger(preview, MainActivity.this, prefs, kind);
                if ("lp".equals(kind) || "tick".equals(kind)) return;
                if ("space".equals(kind)) sound.playSpace();
                else if ("enter".equals(kind)) sound.playEnterBell();
                else sound.playKey();
            }
        };
        pCard.addView(preview);
        addCard(content, pCard, 12);

        // 3b. Universal Languages Card (18 keyboard layouts + Spacebar swipe picker!)
        LinearLayout lCard = new LinearLayout(this);
        lCard.setOrientation(LinearLayout.VERTICAL);
        lCard.setBackground(cardBg(Color.WHITE, 0x18000000, 1, 16));
        lCard.setPadding(dp(14), dp(14), dp(14), dp(14));
        TextView lTitle = new TextView(this);
        lTitle.setText("Universal Languages (18 Layouts)"); lTitle.setTextSize(14.5f); lTitle.setTypeface(Typeface.DEFAULT_BOLD);
        lTitle.setTextColor(Color.parseColor("#1C2026"));
        TextView lSub = new TextView(this);
        lSub.setText("Tap a language to preview it, or tap ✓/+ to toggle it on your Spacebar swipe switcher. 36 languages + Auto-Detect are available in the Translate bar.");
        lSub.setTextSize(11.5f); lSub.setTextColor(Color.parseColor("#6B7280")); lSub.setPadding(0, dp(3), 0, dp(8));
        langsWrap = new LinearLayout(this);
        langsWrap.setOrientation(LinearLayout.VERTICAL);
        lCard.addView(lTitle); lCard.addView(lSub); lCard.addView(langsWrap);
        addCard(content, lCard, 12);

        // 4. Themes Card
        LinearLayout tCard = new LinearLayout(this);
        tCard.setOrientation(LinearLayout.VERTICAL);
        tCard.setBackground(cardBg(Color.WHITE, 0x18000000, 1, 16));
        tCard.setPadding(dp(14), dp(14), dp(14), dp(14));
        TextView th1 = new TextView(this);
        th1.setText("Keyboard Color Themes (" + TypewriterTheme.ALL.size() + ")"); th1.setTextSize(14.5f); th1.setTypeface(Typeface.DEFAULT_BOLD);
        th1.setTextColor(Color.parseColor("#1C2026"));
        themesWrap = new LinearLayout(this);
        themesWrap.setOrientation(LinearLayout.VERTICAL); themesWrap.setPadding(0, dp(10), 0, dp(6));
        bsTitle = new TextView(this);
        bsTitle.setText("Backspace Key Color"); bsTitle.setTextSize(12.5f); bsTitle.setTypeface(Typeface.DEFAULT_BOLD);
        bsTitle.setTextColor(Color.parseColor("#4B5563")); bsTitle.setPadding(0, dp(6), 0, dp(8));
        bsWrap = new LinearLayout(this); bsWrap.setOrientation(LinearLayout.VERTICAL);
        tCard.addView(th1); tCard.addView(themesWrap); tCard.addView(bsTitle); tCard.addView(bsWrap);
        addCard(content, tCard, 12);

        // 4b. Voice Dictation & GIPHY Settings Card
        LinearLayout vgCard = new LinearLayout(this);
        vgCard.setOrientation(LinearLayout.VERTICAL);
        vgCard.setBackground(cardBg(Color.WHITE, 0x18000000, 1, 16));
        vgCard.setPadding(dp(14), dp(14), dp(14), dp(14));

        LinearLayout vgHead = new LinearLayout(this);
        vgHead.setOrientation(LinearLayout.HORIZONTAL); vgHead.setGravity(Gravity.CENTER_VERTICAL);
        TextView vgTitle = new TextView(this);
        vgTitle.setText("Voice Dictation & GIPHY"); vgTitle.setTextSize(14.5f); vgTitle.setTypeface(Typeface.DEFAULT_BOLD);
        vgTitle.setTextColor(Color.parseColor("#1C2026"));
        micPermBtn = new TextView(this);
        micPermBtn.setTextSize(11.5f); micPermBtn.setTypeface(Typeface.DEFAULT_BOLD);
        micPermBtn.setPadding(dp(10), dp(4), dp(10), dp(4));
        micPermBtn.setOnClickListener(v -> requestMicPermission());
        vgHead.addView(vgTitle, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        vgHead.addView(micPermBtn);
        vgCard.addView(vgHead);

        voiceTogglesWrap = new LinearLayout(this);
        voiceTogglesWrap.setOrientation(LinearLayout.VERTICAL);
        voiceTogglesWrap.setPadding(0, dp(6), 0, dp(4));
        vgCard.addView(voiceTogglesWrap);

        TextView vNote = new TextView(this);
        vNote.setText("Flow Voice runs 100% offline with zero API keys — converting Devanagari to Roman Hinglish, cleaning fillers & backtracks, normalizing ₹/times, and adding smart punctuation. Raw speech acoustics use Android's SpeechRecognizer (Google app) with Android 13+ biasing hints.");
        vNote.setTextSize(11f); vNote.setTextColor(Color.parseColor("#6B7280"));
        vNote.setPadding(0, dp(2), 0, dp(10));
        vgCard.addView(vNote);

        LinearLayout gRow = new LinearLayout(this);
        gRow.setOrientation(LinearLayout.HORIZONTAL); gRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView gLbl = new TextView(this);
        gLbl.setText("Live GIPHY Search & Stickers");
        gLbl.setTextSize(12.5f); gLbl.setTypeface(Typeface.DEFAULT_BOLD);
        gLbl.setTextColor(Color.parseColor("#1F2937"));
        TextView gBadge = new TextView(this);
        gBadge.setText("✓ Ready"); gBadge.setTextSize(11f); gBadge.setTypeface(Typeface.DEFAULT_BOLD);
        gBadge.setTextColor(Color.parseColor("#0F766E"));
        gBadge.setBackground(cardBg(Color.parseColor("#CCFBF1"), 0, 0, 10));
        gBadge.setPadding(dp(9), dp(3), dp(9), dp(3));
        gRow.addView(gLbl, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        gRow.addView(gBadge);
        vgCard.addView(gRow);

        TextView gSub = new TextView(this);
        gSub.setText("Built-in live GIPHY trending & search plus 12 offline animated typewriter stickers work immediately — no setup required.");
        gSub.setTextSize(11f); gSub.setTextColor(Color.parseColor("#6B7280"));
        gSub.setPadding(0, dp(3), 0, 0);
        vgCard.addView(gSub);
        addCard(content, vgCard, 12);

        // 5. Preferences Card
        LinearLayout prefCard = new LinearLayout(this);
        prefCard.setOrientation(LinearLayout.VERTICAL);
        prefCard.setBackground(cardBg(Color.WHITE, 0x18000000, 1, 16));
        prefCard.setPadding(dp(14), dp(14), dp(14), dp(14));
        TextView pfTitle = new TextView(this);
        pfTitle.setText("Sound, Feel & Features"); pfTitle.setTextSize(14.5f); pfTitle.setTypeface(Typeface.DEFAULT_BOLD);
        pfTitle.setTextColor(Color.parseColor("#1C2026"));
        togglesWrap = new LinearLayout(this);
        togglesWrap.setOrientation(LinearLayout.VERTICAL); togglesWrap.setPadding(0, dp(8), 0, dp(8));
        TextView flTitle = new TextView(this);
        flTitle.setText("Key Feel Depth"); flTitle.setTextSize(12.5f); flTitle.setTypeface(Typeface.DEFAULT_BOLD);
        flTitle.setTextColor(Color.parseColor("#4B5563")); flTitle.setPadding(0, dp(4), 0, dp(6));
        feelRow = new LinearLayout(this); feelRow.setOrientation(LinearLayout.HORIZONTAL);
        prefCard.addView(pfTitle); prefCard.addView(togglesWrap); prefCard.addView(flTitle); prefCard.addView(feelRow);
        addCard(content, prefCard, 12);

        // 5b. Layout, Landscape & Pro Tools Card (v2.1.0)
        LinearLayout proCard = new LinearLayout(this);
        proCard.setOrientation(LinearLayout.VERTICAL);
        proCard.setBackground(cardBg(Color.WHITE, 0x18000000, 1, 16));
        proCard.setPadding(dp(14), dp(14), dp(14), dp(14));
        TextView prTitle = new TextView(this);
        prTitle.setText("Layout, Spacing & Pro Tools"); prTitle.setTextSize(14.5f); prTitle.setTypeface(Typeface.DEFAULT_BOLD);
        prTitle.setTextColor(Color.parseColor("#1C2026"));
        proCard.addView(prTitle);

        shapeRow = addChoiceSection(proCard, "Keycap Shape");
        spacingRow = addChoiceSection(proCard, "Key Spacing & Margin");
        heightRow = addChoiceSection(proCard, "Keyboard Height");
        packRow = addChoiceSection(proCard, "Mechanical Switch Sound Pack");
        volRow = addChoiceSection(proCard, "Sound Volume");
        spaceRow = addChoiceSection(proCard, "Spacebar Horizontal Swipe");
        oneHandRow = addChoiceSection(proCard, "One-Handed Mode");

        proTogglesWrap = new LinearLayout(this);
        proTogglesWrap.setOrientation(LinearLayout.VERTICAL);
        proTogglesWrap.setPadding(0, dp(8), 0, dp(6));
        proCard.addView(proTogglesWrap);

        TextView resetWordsBtn = new TextView(this);
        resetWordsBtn.setText("Reset Personal Learned Dictionary");
        resetWordsBtn.setTextSize(12.5f); resetWordsBtn.setTypeface(Typeface.DEFAULT_BOLD);
        resetWordsBtn.setGravity(Gravity.CENTER);
        resetWordsBtn.setTextColor(Color.parseColor("#475569"));
        resetWordsBtn.setBackground(cardBg(Color.parseColor("#F1F5F9"), 0x22000000, dp(1), 11));
        resetWordsBtn.setPadding(dp(12), dp(9), dp(12), dp(9));
        resetWordsBtn.setOnClickListener(v -> {
            PredictionEngine.clearUserWords(prefs);
            Toast.makeText(this, "Personal learned dictionary cleared", Toast.LENGTH_SHORT).show();
        });
        LinearLayout.LayoutParams rwLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rwLp.topMargin = dp(4);
        proCard.addView(resetWordsBtn, rwLp);
        addCard(content, proCard, 12);

        TextView priv = new TextView(this);
        priv.setText("Privacy: Clipboard history, snippets, and your personal learned dictionary stay locally on your device. Password fields and Incognito Mode pause learning, suggestions, and clipboard capture. Translation runs offline by default; online mode only sends text when toggled ON. Live GIPHY search fetches GIFs from GIPHY when you open the GIF drawer; built-in typewriter stickers stay offline. Voice dictation uses your device's Android SpeechRecognizer. Emojis use Android's native system color emoji font.");
        priv.setTextSize(11.5f); priv.setTextColor(Color.parseColor("#6B7280"));
        priv.setPadding(dp(4), dp(2), dp(4), dp(8));
        content.addView(priv);

        // Developer credit footer inside the app
        LinearLayout footer = new LinearLayout(this);
        footer.setOrientation(LinearLayout.VERTICAL);
        footer.setGravity(Gravity.CENTER_HORIZONTAL);
        footer.setPadding(dp(8), dp(10), dp(8), dp(14));
        View footRule = new View(this);
        footRule.setBackgroundColor(Color.parseColor("#CBD5E1"));
        LinearLayout.LayoutParams frLp = new LinearLayout.LayoutParams(dp(44), dp(1.5f));
        frLp.bottomMargin = dp(8);
        footer.addView(footRule, frLp);
        TextView footTitle = new TextView(this);
        footTitle.setText("Typewriter Keyboard");
        footTitle.setTextSize(13.5f);
        footTitle.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        footTitle.setTextColor(Color.parseColor("#1C2026"));
        footTitle.setGravity(Gravity.CENTER);
        TextView footSub = new TextView(this);
        footSub.setText("Developed by Md Shahid");
        footSub.setTextSize(11.5f);
        footSub.setTextColor(Color.parseColor("#6B7280"));
        footSub.setGravity(Gravity.CENTER);
        footSub.setPadding(0, dp(2), 0, 0);
        TextView footVer = new TextView(this);
        footVer.setText("v2.2.3");
        footVer.setTextSize(10.5f);
        footVer.setTextColor(Color.parseColor("#94A3B8"));
        footVer.setGravity(Gravity.CENTER);
        footVer.setPadding(0, dp(1), 0, 0);
        footer.addView(footTitle);
        footer.addView(footSub);
        footer.addView(footVer);
        content.addView(footer);

        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        FrameLayout host = new FrameLayout(this);
        host.addView(root, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        boolean isMicLaunch = getIntent() != null && getIntent().getBooleanExtra("request_mic", false);
        if (savedInstanceState == null && !isMicLaunch) {
            introOverlay = buildIntroOverlay(host);
            host.addView(introOverlay, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        }

        setContentView(host);
        refreshAll();
        handleMicIntent(getIntent());
    }

    private View buildIntroOverlay(FrameLayout host) {
        FrameLayout overlay = new FrameLayout(this);
        overlay.setBackgroundColor(Color.parseColor("#14181E"));
        overlay.setClickable(true);
        overlay.setFocusable(true);
        overlay.setElevation(dpf(24f));

        LinearLayout center = new LinearLayout(this);
        center.setOrientation(LinearLayout.VERTICAL);
        center.setGravity(Gravity.CENTER_HORIZONTAL);
        center.setPadding(dp(28), dp(24), dp(28), dp(24));

        TextView badge = new TextView(this);
        badge.setText("T");
        badge.setTextSize(34f);
        badge.setGravity(Gravity.CENTER);
        badge.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        badge.setTextColor(Color.parseColor("#1A1E24"));
        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setShape(GradientDrawable.OVAL);
        badgeBg.setColor(Color.parseColor("#FBFBFD"));
        badgeBg.setStroke(dp(3.5f), Color.parseColor("#AEB6C2"));
        badge.setBackground(badgeBg);
        badge.setAlpha(0f);
        badge.setScaleX(0.86f);
        badge.setScaleY(0.86f);
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(dp(76), dp(76));
        bLp.bottomMargin = dp(20);
        center.addView(badge, bLp);

        LinearLayout textGroup = new LinearLayout(this);
        textGroup.setOrientation(LinearLayout.VERTICAL);
        textGroup.setGravity(Gravity.CENTER_HORIZONTAL);
        textGroup.setAlpha(0f);
        textGroup.setTranslationY(dpf(12f));

        TextView title = new TextView(this);
        title.setText("Typewriter Keyboard");
        title.setTextSize(26f);
        title.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        title.setTextColor(Color.parseColor("#F9FAFB"));
        title.setLetterSpacing(0.03f);
        title.setGravity(Gravity.CENTER);
        textGroup.addView(title);

        View accentRule = new View(this);
        accentRule.setBackgroundColor(Color.parseColor("#14B8A6"));
        LinearLayout.LayoutParams arLp = new LinearLayout.LayoutParams(dp(52), dp(2));
        arLp.topMargin = dp(10);
        arLp.bottomMargin = dp(10);
        textGroup.addView(accentRule, arLp);

        TextView credit = new TextView(this);
        credit.setText("Developed by Md Shahid");
        credit.setTextSize(12.5f);
        credit.setTypeface(Typeface.MONOSPACE);
        credit.setTextColor(Color.parseColor("#9BA4B2"));
        credit.setLetterSpacing(0.05f);
        credit.setGravity(Gravity.CENTER);
        textGroup.addView(credit);

        center.addView(textGroup);
        FrameLayout.LayoutParams cLp = new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        overlay.addView(center, cLp);

        badge.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(420L).start();
        textGroup.animate().alpha(1f).translationY(0f).setStartDelay(120L).setDuration(480L).start();

        final Runnable dismiss = () -> dismissIntro(host, overlay);
        introDismissRunnable = dismiss;
        overlay.setOnClickListener(v -> dismissIntro(host, overlay));
        introHandler.postDelayed(dismiss, 1750L);
        return overlay;
    }

    private void dismissIntro(FrameLayout host, View overlay) {
        if (overlay == null || introOverlay == null) return;
        introOverlay = null;
        if (introDismissRunnable != null) {
            introHandler.removeCallbacks(introDismissRunnable);
            introDismissRunnable = null;
        }
        overlay.animate().alpha(0f).setDuration(320L).withEndAction(() -> {
            try { host.removeView(overlay); } catch (Exception ignored) {}
        }).start();
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleMicIntent(intent);
    }

    private void handleMicIntent(Intent intent) {
        if (intent != null && intent.getBooleanExtra("request_mic", false)) {
            intent.removeExtra("request_mic");
            requestMicPermission();
        }
    }

    private void requestMicPermission() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "Mic permission already granted!", Toast.LENGTH_SHORT).show();
            updateMicStatus();
            return;
        }
        requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC);
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_MIC) {
            boolean ok = grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED;
            Toast.makeText(this, ok ? "Mic enabled! Return to keyboard & tap Mic." : "Mic permission denied.", Toast.LENGTH_SHORT).show();
            updateMicStatus();
        }
    }

    private static final int HORIZONTAL_SAFE = LinearLayout.HORIZONTAL;

    private void addCard(LinearLayout parent, View child, float botDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(botDp);
        parent.addView(child, lp);
    }

    @Override protected void onResume() {
        super.onResume();
        updateStatus();
        updateMicStatus();
        refreshAll();
    }

    private void updateStatus() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        boolean enabled = false;
        if (imm != null) {
            for (InputMethodInfo info : imm.getEnabledInputMethodList()) {
                if (getPackageName().equals(info.getPackageName())) { enabled = true; break; }
            }
        }
        statusTv.setText(enabled ? "✓ Enabled" : "Not enabled");
        statusTv.setTextColor(Color.parseColor(enabled ? "#0F766E" : "#B45309"));
        statusTv.setBackground(cardBg(Color.parseColor(enabled ? "#CCFBF1" : "#FEF3C7"), 0, 0, 10));
    }

    private void updateMicStatus() {
        if (micPermBtn == null) return;
        boolean ok = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
        micPermBtn.setText(ok ? "✓ Mic OK" : "Grant Mic");
        micPermBtn.setTextColor(Color.parseColor(ok ? "#0F766E" : "#FFFFFF"));
        micPermBtn.setBackground(cardBg(Color.parseColor(ok ? "#CCFBF1" : "#0D9488"), 0, 0, 10));
    }

    private void refreshAll() {
        sound.refreshPrefs();
        preview.refreshTheme();
        renderLanguages();
        renderThemes();
        renderBsColors();
        renderVoiceToggles();
        renderToggles();
        renderFeel();
        renderProSettings();
        updateMicStatus();
    }

    private void renderLanguages() {
        langsWrap.removeAllViews();
        String active = prefs.getActiveLang();
        java.util.List<String> enabled = prefs.getEnabledLangs();
        for (int i = 0; i < KeyboardLayouts.ALL.size(); i += 2) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int c = 0; c < 2 && i + c < KeyboardLayouts.ALL.size(); c++) {
                KeyboardLayouts.Layout l = KeyboardLayouts.ALL.get(i + c);
                boolean isAct = l.code.equals(active);
                boolean isEn = enabled.contains(l.code);
                LinearLayout card = new LinearLayout(this);
                card.setOrientation(LinearLayout.HORIZONTAL); card.setGravity(Gravity.CENTER_VERTICAL);
                card.setBackground(cardBg(
                    Color.parseColor(isAct ? "#F0FDFA" : "#F8FAFC"),
                    Color.parseColor(isAct ? "#0D9488" : "#E2E8F0"),
                    dp(isAct ? 2 : 1), 11));
                card.setPadding(dp(9), dp(8), dp(7), dp(8));
                card.setOnClickListener(v -> {
                    sound.playKey();
                    prefs.setActiveLang(l.code);
                    preview.reloadLanguage();
                    renderLanguages();
                });

                LinearLayout info = new LinearLayout(this);
                info.setOrientation(LinearLayout.VERTICAL);
                TextView n1 = new TextView(this);
                n1.setText(l.nativeName); n1.setTextSize(12.5f); n1.setTypeface(Typeface.DEFAULT_BOLD);
                n1.setTextColor(Color.parseColor(isAct ? "#0F766E" : "#1C2026")); n1.setMaxLines(1);
                TextView n2 = new TextView(this);
                n2.setText(l.name + (l.isRtl ? " · RTL" : "")); n2.setTextSize(10.5f);
                n2.setTextColor(Color.parseColor("#6B7280")); n2.setMaxLines(1);
                info.addView(n1); info.addView(n2);

                TextView chip = new TextView(this);
                chip.setText(isEn ? "✓" : "+"); chip.setTextSize(12.5f); chip.setTypeface(Typeface.DEFAULT_BOLD);
                chip.setGravity(Gravity.CENTER);
                chip.setTextColor(isEn ? Color.WHITE : Color.parseColor("#64748B"));
                chip.setBackground(cardBg(Color.parseColor(isEn ? "#0D9488" : "#E2E8F0"), 0, 0, 12));
                chip.setOnClickListener(v -> {
                    prefs.toggleEnabledLang(l.code);
                    preview.refreshTheme();
                    renderLanguages();
                });

                card.addView(info, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                card.addView(chip, new LinearLayout.LayoutParams(dp(24), dp(24)));

                LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                if (c == 0) cLp.setMarginEnd(dp(4)); else cLp.setMarginStart(dp(4));
                row.addView(card, cLp);
            }
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rLp.bottomMargin = dp(6);
            langsWrap.addView(row, rLp);
        }
    }

    private void renderThemes() {
        themesWrap.removeAllViews();
        for (int i = 0; i < TypewriterTheme.ALL.size(); i += 2) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int c = 0; c < 2 && i + c < TypewriterTheme.ALL.size(); c++) {
                TypewriterTheme t = TypewriterTheme.ALL.get(i + c);
                boolean sel = t.id.equals(prefs.getThemeId());
                LinearLayout card = new LinearLayout(this);
                card.setOrientation(LinearLayout.HORIZONTAL); card.setGravity(Gravity.CENTER_VERTICAL);
                card.setBackground(cardBg(Color.parseColor(sel ? "#F0FDFA" : "#F8FAFC"),
                    Color.parseColor(sel ? "#0D9488" : "#E2E8F0"), dp(sel ? 2 : 1), 12));
                card.setPadding(dp(8), dp(9), dp(8), dp(9));
                card.setOnClickListener(v -> {
                    sound.playKey();
                    prefs.setThemeId(t.id);
                    if (t.isDark) prefs.setDarkThemeId(t.id);
                    else prefs.setLightThemeId(t.id);
                    prefs.setBsAccentId("classic");
                    refreshAll();
                });

                LinearLayout sw = new LinearLayout(this);
                sw.setOrientation(LinearLayout.HORIZONTAL); sw.setGravity(Gravity.CENTER);
                sw.setBackground(cardBg(t.deckBottom, 0x33000000, dp(1), 8));
                sw.setPadding(dp(5), dp(5), dp(5), dp(5));
                TextView mk = new TextView(this);
                mk.setText("A"); mk.setTextSize(10f); mk.setGravity(Gravity.CENTER);
                mk.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD)); mk.setTextColor(t.keyInk);
                GradientDrawable md = new GradientDrawable();
                md.setShape(GradientDrawable.OVAL); md.setColor(t.capCenter); md.setStroke(dp(1.5f), t.rimMid);
                mk.setBackground(md);
                View mb = new View(this);
                mb.setBackground(cardBg(t.bsMid, 0, 0, 4));
                sw.addView(mk, new LinearLayout.LayoutParams(dp(18), dp(18)));
                LinearLayout.LayoutParams mbLp = new LinearLayout.LayoutParams(dp(12), dp(9));
                mbLp.setMarginStart(dp(3));
                sw.addView(mb, mbLp);

                LinearLayout tc = new LinearLayout(this); tc.setOrientation(LinearLayout.VERTICAL);
                TextView nm = new TextView(this);
                nm.setText(t.name); nm.setTextSize(12f); nm.setTypeface(Typeface.DEFAULT_BOLD);
                nm.setMaxLines(1); nm.setTextColor(Color.parseColor("#1C2026"));
                TextView tg = new TextView(this);
                tg.setText(t.tag); tg.setTextSize(10.5f); tg.setMaxLines(1); tg.setTextColor(Color.parseColor("#6B7280"));
                tc.addView(nm); tc.addView(tg);

                card.addView(sw);
                LinearLayout.LayoutParams tcLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                tcLp.setMarginStart(dp(8));
                card.addView(tc, tcLp);

                LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                if (c == 0) cLp.setMarginEnd(dp(4)); else cLp.setMarginStart(dp(4));
                row.addView(card, cLp);
            }
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rLp.bottomMargin = dp(7);
            themesWrap.addView(row, rLp);
        }
    }

    private void renderBsColors() {
        bsTitle.setText("Backspace Key Color · " + prefs.getBsAccent().label);
        bsWrap.removeAllViews();
        for (int rStart = 0; rStart < TypewriterTheme.BS_ACCENTS.size(); rStart += 6) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            for (int c = 0; c < 6 && rStart + c < TypewriterTheme.BS_ACCENTS.size(); c++) {
                TypewriterTheme.BackspaceAccent a = TypewriterTheme.BS_ACCENTS.get(rStart + c);
                boolean active = a.id.equals(prefs.getBsAccentId());
                View dot = new View(this);
                GradientDrawable d = new GradientDrawable();
                d.setShape(GradientDrawable.OVAL); d.setColor(a.mid);
                d.setStroke(dp(active ? 3 : 1), Color.parseColor(active ? "#1C2026" : "#CBD5E1"));
                dot.setBackground(d);
                dot.setOnClickListener(v -> { sound.playKey(); prefs.setBsAccentId(a.id); refreshAll(); });
                int s = dp(active ? 34 : 30);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(s, s);
                lp.setMarginEnd(dp(12));
                row.addView(dot, lp);
            }
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rLp.bottomMargin = dp(8);
            bsWrap.addView(row, rLp);
        }
    }

    private void renderVoiceToggles() {
        voiceTogglesWrap.removeAllViews();

        TextView mLbl = new TextView(this);
        mLbl.setText("Voice Language Mode"); mLbl.setTextSize(12f); mLbl.setTypeface(Typeface.DEFAULT_BOLD);
        mLbl.setTextColor(Color.parseColor("#4B5563")); mLbl.setPadding(0, dp(2), 0, dp(5));
        voiceTogglesWrap.addView(mLbl);
        LinearLayout mRow = new LinearLayout(this); mRow.setOrientation(LinearLayout.HORIZONTAL);
        renderChoiceRow(mRow,
            new String[]{"hinglish", "hi", "en", "auto"},
            new String[]{"Hinglish", "हिन्दी", "English", "Auto"},
            prefs.getVoiceLangMode(),
            id -> { prefs.setVoiceLangMode(id); renderVoiceToggles(); }, 11f);
        voiceTogglesWrap.addView(mRow);

        TextView sLbl = new TextView(this);
        sLbl.setText("Flow Output Style"); sLbl.setTextSize(12f); sLbl.setTypeface(Typeface.DEFAULT_BOLD);
        sLbl.setTextColor(Color.parseColor("#4B5563")); sLbl.setPadding(0, dp(8), 0, dp(5));
        voiceTogglesWrap.addView(sLbl);
        LinearLayout sRow = new LinearLayout(this); sRow.setOrientation(LinearLayout.HORIZONTAL);
        renderChoiceRow(sRow,
            new String[]{"polish", "chat", "formal", "bullets"},
            new String[]{"Polish", "Chat", "Formal", "Bullets"},
            prefs.getVoiceStyle(),
            id -> { prefs.setVoiceStyle(id); renderVoiceToggles(); }, 11f);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        sLp.bottomMargin = dp(6);
        voiceTogglesWrap.addView(sRow, sLp);

        String[] labels = {
            "Whisper Boost (extended hush windows)",
            "Continuous Auto-Listen (auto-restart)",
            "Remove Fillers & Stutters (um, uh, matlab)",
            "Smart Auto-Punctuation & Questions"
        };
        boolean[] vals = {
            prefs.isWhisperMode(), prefs.isContinuousVoice(),
            prefs.isVoiceCleanFillers(), prefs.isVoiceAutoPunct()
        };
        Runnable[] acts = {
            () -> prefs.setWhisperMode(!prefs.isWhisperMode()),
            () -> prefs.setContinuousVoice(!prefs.isContinuousVoice()),
            () -> prefs.setVoiceCleanFillers(!prefs.isVoiceCleanFillers()),
            () -> prefs.setVoiceAutoPunct(!prefs.isVoiceAutoPunct())
        };
        for (int i = 0; i < labels.length; i++) {
            final Runnable act = acts[i];
            boolean on = vals[i];
            LinearLayout r = new LinearLayout(this);
            r.setOrientation(LinearLayout.HORIZONTAL); r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(0, dp(4), 0, dp(4));
            TextView tv = new TextView(this);
            tv.setText(labels[i]); tv.setTextSize(13f); tv.setTextColor(Color.parseColor("#1F2937"));
            TextView pill = new TextView(this);
            pill.setText(on ? "ON" : "OFF"); pill.setTextSize(11.5f); pill.setTypeface(Typeface.DEFAULT_BOLD);
            pill.setGravity(Gravity.CENTER);
            pill.setTextColor(on ? Color.WHITE : Color.parseColor("#6B7280"));
            pill.setBackground(cardBg(Color.parseColor(on ? "#0D9488" : "#E5E7EB"), 0, 0, 14));
            pill.setPadding(dp(14), dp(5), dp(14), dp(5));
            pill.setOnClickListener(v -> { act.run(); renderVoiceToggles(); });
            r.addView(tv, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            r.addView(pill);
            voiceTogglesWrap.addView(r);
        }
    }

    private void renderToggles() {
        togglesWrap.removeAllViews();
        String[] labels = {
            "Auto-Correct, Contractions & Punctuation",
            "Long-Press Number & Symbol Hints",
            "Typewriter Clack & Bell Sound",
            "Haptic Vibration Feedback",
            "Steel Levers & Coiled Springs",
            "Key Pop-up Preview Bubble",
            "Always Uppercase Keycaps",
            "Online Translation (opt-in)"
        };
        boolean[] vals = {
            prefs.isAutoCorrectEnabled(), prefs.isKeyHintsEnabled(),
            prefs.isSoundEnabled(), prefs.isHapticEnabled(), prefs.isLeversEnabled(),
            prefs.isPopupEnabled(), prefs.isAlwaysUppercase(), prefs.isOnlineTranslate()
        };
        Runnable[] acts = {
            () -> prefs.setAutoCorrectEnabled(!prefs.isAutoCorrectEnabled()),
            () -> prefs.setKeyHintsEnabled(!prefs.isKeyHintsEnabled()),
            () -> prefs.setSoundEnabled(!prefs.isSoundEnabled()),
            () -> prefs.setHapticEnabled(!prefs.isHapticEnabled()),
            () -> prefs.setLeversEnabled(!prefs.isLeversEnabled()),
            () -> prefs.setPopupEnabled(!prefs.isPopupEnabled()),
            () -> prefs.setAlwaysUppercase(!prefs.isAlwaysUppercase()),
            () -> prefs.setOnlineTranslate(!prefs.isOnlineTranslate())
        };
        for (int i = 0; i < labels.length; i++) {
            final String lbl = labels[i];
            final Runnable act = acts[i];
            boolean on = vals[i];
            LinearLayout r = new LinearLayout(this);
            r.setOrientation(LinearLayout.HORIZONTAL); r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(0, dp(5), 0, dp(5));
            TextView tv = new TextView(this);
            tv.setText(lbl); tv.setTextSize(13.5f); tv.setTextColor(Color.parseColor("#1F2937"));
            TextView pill = new TextView(this);
            pill.setText(on ? "ON" : "OFF"); pill.setTextSize(11.5f); pill.setTypeface(Typeface.DEFAULT_BOLD);
            pill.setGravity(Gravity.CENTER);
            pill.setTextColor(on ? Color.WHITE : Color.parseColor("#6B7280"));
            pill.setBackground(cardBg(Color.parseColor(on ? "#0D9488" : "#E5E7EB"), 0, 0, 14));
            pill.setPadding(dp(14), dp(5), dp(14), dp(5));
            pill.setOnClickListener(v -> {
                act.run();
                if (lbl.contains("Sound") && prefs.isSoundEnabled()) sound.playBellOnly();
                if (lbl.contains("Haptic") && prefs.isHapticEnabled()) Haptics.trigger(v, this, prefs, "key");
                refreshAll();
            });
            r.addView(tv, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            r.addView(pill);
            togglesWrap.addView(r);
        }
    }

    private void renderFeel() {
        feelRow.removeAllViews();
        String[] ids = {"soft", "crisp", "heavy"};
        String[] lbls = {"Soft", "Crisp", "Heavy"};
        for (int i = 0; i < 3; i++) {
            final String id = ids[i];
            boolean active = id.equals(prefs.getKeyFeel());
            TextView btn = new TextView(this);
            btn.setText(lbls[i]); btn.setTextSize(12.5f); btn.setTypeface(Typeface.DEFAULT_BOLD);
            btn.setGravity(Gravity.CENTER);
            btn.setTextColor(active ? Color.WHITE : Color.parseColor("#4B5563"));
            btn.setBackground(cardBg(Color.parseColor(active ? "#0D9488" : "#F1F5F9"), 0, 0, 10));
            btn.setPadding(dp(12), dp(8), dp(12), dp(8));
            btn.setOnClickListener(v -> {
                prefs.setKeyFeel(id);
                sound.playKey();
                Haptics.trigger(v, this, prefs, "key");
                renderFeel();
                preview.refreshTheme();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            if (i < 2) lp.setMarginEnd(dp(6));
            feelRow.addView(btn, lp);
        }
    }

    private LinearLayout addChoiceSection(LinearLayout parent, String title) {
        TextView lbl = new TextView(this);
        lbl.setText(title); lbl.setTextSize(12.5f); lbl.setTypeface(Typeface.DEFAULT_BOLD);
        lbl.setTextColor(Color.parseColor("#4B5563"));
        lbl.setPadding(0, dp(10), 0, dp(5));
        parent.addView(lbl);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        parent.addView(row);
        return row;
    }

    private void renderChoiceRow(LinearLayout row, String[] ids, String[] lbls, String current,
                                 KeyboardDrawers.StringCallback onPick, float textSp) {
        row.removeAllViews();
        for (int i = 0; i < ids.length; i++) {
            final String id = ids[i];
            boolean active = id.equals(current);
            TextView btn = new TextView(this);
            btn.setText(lbls[i]); btn.setTextSize(textSp); btn.setTypeface(Typeface.DEFAULT_BOLD);
            btn.setGravity(Gravity.CENTER); btn.setSingleLine(true);
            btn.setEllipsize(android.text.TextUtils.TruncateAt.END);
            btn.setTextColor(active ? Color.WHITE : Color.parseColor("#4B5563"));
            btn.setBackground(cardBg(Color.parseColor(active ? "#0D9488" : "#F1F5F9"), 0, 0, 10));
            btn.setPadding(dp(4), dp(7), dp(4), dp(7));
            btn.setOnClickListener(v -> onPick.accept(id));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            if (i < ids.length - 1) lp.setMarginEnd(dp(4));
            row.addView(btn, lp);
        }
    }

    private void renderProSettings() {
        if (heightRow == null) return;
        renderChoiceRow(shapeRow,
            new String[]{"squircle", "round"},
            new String[]{"Squircle (Wider Tap)", "Classic Round"},
            prefs.getKeyShape(),
            id -> { prefs.setKeyShape(id); refreshAll(); }, 11.5f);

        renderChoiceRow(spacingRow,
            new String[]{"wide", "normal"},
            new String[]{"Wide (Roomier Keys)", "Normal"},
            prefs.getKeySpacing(),
            id -> { prefs.setKeySpacing(id); refreshAll(); }, 11.5f);

        renderChoiceRow(heightRow,
            new String[]{"compact", "normal", "tall"},
            new String[]{"Compact", "Normal", "Tall"},
            prefs.getKbHeight(),
            id -> { prefs.setKbHeight(id); refreshAll(); }, 12f);

        renderChoiceRow(packRow,
            SoundEngine.PACK_IDS,
            SoundEngine.PACK_NAMES,
            prefs.getSoundPack(),
            id -> {
                prefs.setSoundPack(id);
                sound.refreshPrefs();
                if ("bell".equals(id)) sound.playEnterBell();
                else sound.playKey();
                renderProSettings();
            }, 9.5f);

        renderChoiceRow(volRow,
            new String[]{"low", "med", "high"},
            new String[]{"Low", "Medium", "High"},
            prefs.getSoundVolume(),
            id -> { prefs.setSoundVolume(id); sound.refreshPrefs(); sound.playKey(); renderProSettings(); }, 12f);

        renderChoiceRow(spaceRow,
            new String[]{"cursor", "lang"},
            new String[]{"Cursor Trackpad", "Language Swipe"},
            prefs.getSpacebarMode(),
            id -> { prefs.setSpacebarMode(id); renderProSettings(); }, 11.5f);

        renderChoiceRow(oneHandRow,
            new String[]{"off", "left", "right"},
            new String[]{"Off", "Left Side", "Right Side"},
            prefs.getOneHandedMode(),
            id -> { prefs.setOneHandedMode(id); refreshAll(); }, 11.5f);

        proTogglesWrap.removeAllViews();
        String[] labels = {
            "Smart Tap Border Correction (fewer mis-taps)",
            "Block Explicit Words in Suggestions",
            "Dedicated Top Number Row (1–0)",
            "Split Keyboard in Landscape",
            "Fullscreen Text Box in Landscape",
            "Glide / Swipe-to-Type Ribbon",
            "Double-Space Period (. )",
            "Smart Punctuation Pull-Back",
            "Emoji Suggestion Hints",
            "Auto-Dark Theme Match (system night)",
            "Incognito Mode (pause learning & clips)"
        };
        boolean[] vals = {
            prefs.isSmartTapEnabled(), prefs.isBlockExplicitEnabled(),
            prefs.isNumberRowEnabled(), prefs.isSplitLandscape(), prefs.isLandscapeFullscreen(),
            prefs.isGlideTypeEnabled(), prefs.isDoubleSpacePeriod(), prefs.isSmartPunctuation(),
            prefs.isEmojiSuggestEnabled(), prefs.isAutoDarkTheme(), prefs.isIncognitoMode()
        };
        Runnable[] acts = {
            () -> prefs.setSmartTapEnabled(!prefs.isSmartTapEnabled()),
            () -> {
                boolean next = !prefs.isBlockExplicitEnabled();
                prefs.setBlockExplicitEnabled(next);
                PredictionEngine.blockExplicit = next;
            },
            () -> prefs.setNumberRowEnabled(!prefs.isNumberRowEnabled()),
            () -> prefs.setSplitLandscape(!prefs.isSplitLandscape()),
            () -> prefs.setLandscapeFullscreen(!prefs.isLandscapeFullscreen()),
            () -> prefs.setGlideTypeEnabled(!prefs.isGlideTypeEnabled()),
            () -> prefs.setDoubleSpacePeriod(!prefs.isDoubleSpacePeriod()),
            () -> prefs.setSmartPunctuation(!prefs.isSmartPunctuation()),
            () -> prefs.setEmojiSuggestEnabled(!prefs.isEmojiSuggestEnabled()),
            () -> prefs.setAutoDarkTheme(!prefs.isAutoDarkTheme()),
            () -> prefs.setIncognitoMode(!prefs.isIncognitoMode())
        };
        for (int i = 0; i < labels.length; i++) {
            final Runnable act = acts[i];
            boolean on = vals[i];
            LinearLayout r = new LinearLayout(this);
            r.setOrientation(LinearLayout.HORIZONTAL); r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(0, dp(4.5f), 0, dp(4.5f));
            TextView tv = new TextView(this);
            tv.setText(labels[i]); tv.setTextSize(13f); tv.setTextColor(Color.parseColor("#1F2937"));
            TextView pill = new TextView(this);
            pill.setText(on ? "ON" : "OFF"); pill.setTextSize(11.5f); pill.setTypeface(Typeface.DEFAULT_BOLD);
            pill.setGravity(Gravity.CENTER);
            pill.setTextColor(on ? Color.WHITE : Color.parseColor("#6B7280"));
            pill.setBackground(cardBg(Color.parseColor(on ? "#0D9488" : "#E5E7EB"), 0, 0, 14));
            pill.setPadding(dp(14), dp(5), dp(14), dp(5));
            pill.setOnClickListener(v -> { act.run(); refreshAll(); });
            r.addView(tv, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            r.addView(pill);
            proTogglesWrap.addView(r);
        }
    }

    @Override protected void onDestroy() {
        introHandler.removeCallbacksAndMessages(null);
        sound.release();
        super.onDestroy();
    }
}
