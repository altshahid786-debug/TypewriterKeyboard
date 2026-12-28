package com.typewriter.keyboard;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Clean tabbed companion app for Typewriter Keyboard (v2.8.0).
 * Organizes Setup/Preview, Themes, Languages, Local AI, and Settings into 5 focused tabs
 * with crisp capsule switches, balanced whitespace, and zero clutter.
 */
public class MainActivity extends Activity {
    private static final int REQ_MIC = 101;
    private static final int REQ_PICK_MODEL = 102;
    private static final int REQ_EXPORT_BACKUP = 103;
    private static final int REQ_IMPORT_BACKUP = 104;

    private static final int BG_PAGE = 0xFFF4F6F9;
    private static final int BG_HEADER = 0xFF14181E;
    private static final int BG_CARD = 0xFFFFFFFF;
    private static final int BG_SUBTLE = 0xFFF1F5F9;
    private static final int BORDER_CARD = 0xFFE5E9F0;
    private static final int DIVIDER = 0xFFEEF2F6;
    private static final int INK_DARK = 0xFF14181E;
    private static final int INK_BODY = 0xFF334155;
    private static final int INK_MUTED = 0xFF64748B;
    private static final int INK_SOFT = 0xFF94A3B8;
    private static final int ACCENT = 0xFF0D9488;
    private static final int ACCENT_DARK = 0xFF0F766E;
    private static final int ACCENT_SOFT = 0xFFCCFBF1;
    private static final int ACCENT_TINT = 0xFFF0FDFA;

    private Prefs prefs;
    private SoundEngine sound;
    private LocalAiEngine aiEngine;
    private TypewriterKeyView preview;
    private FrameLayout hostFrame;
    private View introOverlay;
    private ScrollView scroll;

    private int activeTab = 0; // 0=Home, 1=Themes, 2=Langs, 3=AI, 4=Settings
    private final LinearLayout[] tabPages = new LinearLayout[5];
    private final TextView[] tabBtns = new TextView[5];

    private TextView statusTv, bsTitle, micPermBtn;
    private TextView homeThemeVal, homeLangVal, homeMicVal, homeAiVal, themeHeroName, themeHeroTag, themeNoticeTv;
    private View themeHeroDot, themeHeroBs;
    private EditText testBox;

    private String themeFilter = "all"; // "all", "classic", "cinematic"
    private LinearLayout themesWrap, themeFilterRow, bsWrap, langsWrap;
    private LinearLayout styleShapeRow, styleSpacingRow, styleHeightRow, styleTogglesWrap;
    private LinearLayout voiceModeRow, voiceStyleRow, voiceTogglesWrap;
    private LinearLayout soundPackRow, feelRow, soundTogglesWrap;
    private SeekBar soundVolBar, hapticStrBar, kbScaleBar, cornerRadBar, botMarginBar;
    private TextView soundVolPctTv, hapticStrPctTv, kbScaleValTv, cornerRadValTv, botMarginValTv;
    private LinearLayout spaceRow, oneHandRow, typingTogglesWrap, clipExpiryRow;

    // AI Tab views
    private TextView aiStatusPill, aiModelNameTv, aiModelMetaTv, aiImportBtn, aiLoadBtn, aiUnloadBtn, aiRemoveBtn;
    private LinearLayout aiProgressWrap, aiModelActionsRow, aiCatalogWrap, aiBackendRow, aiProfileRow, aiUnloadRow;
    private ProgressBar aiProgressBar;
    private TextView aiProgressTv, aiCancelImportBtn;
    private EditText aiSandboxInput, aiCustomPromptInput;
    private TextView aiSandboxOutput, aiSandboxStopBtn;
    private boolean aiSandboxRunning = false;

    private int dp(float v) { return (int) (v * getResources().getDisplayMetrics().density); }
    private float dpf(float v) { return v * getResources().getDisplayMetrics().density; }

    private GradientDrawable roundBg(int fill, int stroke, int strokePx, float radiusDp) {
        return KeyboardDrawers.roundBg(fill, stroke, strokePx, dpf(radiusDp));
    }

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = new Prefs(this);
        PredictionEngine.blockExplicit = prefs.isBlockExplicitEnabled();
        PredictionEngine.init(this, prefs);
        sound = new SoundEngine(this, prefs);
        aiEngine = LocalAiEngine.getInstance(this);

        // Blend status bar cleanly with dark header on API 24–34
        try {
            getWindow().setStatusBarColor(BG_HEADER);
            if (Build.VERSION.SDK_INT >= 26) {
                getWindow().setNavigationBarColor(BG_PAGE);
                int flags = getWindow().getDecorView().getSystemUiVisibility();
                getWindow().getDecorView().setSystemUiVisibility(flags | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
            }
        } catch (Exception ignored) {}

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG_PAGE);

        // 1. Minimal dark header matching intro aesthetic
        root.addView(buildHeader());

        // 2. Clean 5-tab bar
        root.addView(buildTabBar());

        // 3. Scrollable content area holding the 5 crisp tab pages
        scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        FrameLayout pageHost = new FrameLayout(this);
        pageHost.setPadding(dp(16), dp(14), dp(16), dp(24));

        tabPages[0] = buildHomePage();
        tabPages[1] = buildThemesPage();
        tabPages[2] = buildLanguagesPage();
        tabPages[3] = buildAiPage();
        tabPages[4] = buildSettingsPage();

        for (int i = 0; i < 5; i++) {
            pageHost.addView(tabPages[i], new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        }
        scroll.addView(pageHost);
        root.addView(scroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        hostFrame = new FrameLayout(this);
        hostFrame.addView(root, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        boolean isMicLaunch = getIntent() != null && getIntent().getBooleanExtra("request_mic", false);
        boolean isAiLaunch = getIntent() != null && getIntent().getBooleanExtra("open_ai_tab", false);
        if (savedInstanceState != null) {
            activeTab = savedInstanceState.getInt("active_tab", 0);
        } else if (isAiLaunch) {
            activeTab = 3;
        } else if (!isMicLaunch) {
            showIntro();
        }

        setContentView(hostFrame);
        selectTab(activeTab, false);
        refreshAll();
        handleLaunchIntent(getIntent());
    }

    @Override protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt("active_tab", activeTab);
    }

    private View buildHeader() {
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setBackgroundColor(BG_HEADER);
        header.setPadding(dp(18), dp(16), dp(16), dp(14));

        TextView logo = new TextView(this);
        logo.setText("T");
        logo.setTextSize(19f);
        logo.setGravity(Gravity.CENTER);
        logo.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        logo.setTextColor(INK_DARK);
        GradientDrawable lbg = new GradientDrawable();
        lbg.setShape(GradientDrawable.OVAL);
        lbg.setColor(0xFFFAF8F3);
        lbg.setStroke(dp(2.2f), 0xFFB8C2CE);
        logo.setBackground(lbg);

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        titleCol.setPadding(dp(12), 0, dp(8), 0);

        TextView t1 = new TextView(this);
        t1.setText("Typewriter Keyboard");
        t1.setTextSize(18f);
        t1.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        t1.setTextColor(0xFFF8FAFC);

        TextView t2 = new TextView(this);
        t2.setText("Developed by Md Shahid");
        t2.setTextSize(11.5f);
        t2.setTextColor(0xFF94A3B8);
        t2.setPadding(0, dp(1), 0, 0);

        titleCol.addView(t1);
        titleCol.addView(t2);

        TextView bellBtn = new TextView(this);
        bellBtn.setText("🔔");
        bellBtn.setTextSize(14f);
        bellBtn.setGravity(Gravity.CENTER);
        bellBtn.setBackground(roundBg(0x26FFFFFF, 0x33FFFFFF, dp(1), 18));
        bellBtn.setOnClickListener(v -> sound.playBellOnly());

        header.addView(logo, new LinearLayout.LayoutParams(dp(40), dp(40)));
        header.addView(titleCol, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        header.addView(bellBtn, new LinearLayout.LayoutParams(dp(36), dp(36)));
        return header;
    }

    private View buildTabBar() {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setBackgroundColor(BG_CARD);
        wrap.setElevation(dpf(1f));

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setPadding(dp(10), dp(8), dp(10), dp(8));

        String[] names = {"Home", "Themes", "Langs", "AI", "Settings"};
        for (int i = 0; i < 5; i++) {
            final int idx = i;
            TextView tv = new TextView(this);
            tv.setText(names[i]);
            tv.setTextSize(11.5f);
            tv.setGravity(Gravity.CENTER);
            tv.setSingleLine(true);
            tv.setPadding(dp(2), dp(8), dp(2), dp(8));
            tv.setOnClickListener(v -> selectTab(idx, true));
            tabBtns[i] = tv;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            if (i < 4) lp.setMarginEnd(dp(3));
            bar.addView(tv, lp);
        }
        wrap.addView(bar);

        View line = new View(this);
        line.setBackgroundColor(BORDER_CARD);
        wrap.addView(line, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(0.8f)));
        return wrap;
    }

    private void selectTab(int idx, boolean scrollTop) {
        activeTab = Math.max(0, Math.min(4, idx));
        for (int i = 0; i < 5; i++) {
            boolean act = (i == activeTab);
            tabPages[i].setVisibility(act ? View.VISIBLE : View.GONE);
            tabBtns[i].setTypeface(act ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            tabBtns[i].setTextColor(act ? ACCENT_DARK : INK_MUTED);
            tabBtns[i].setBackground(act ? roundBg(ACCENT_TINT, 0xFF99F6E4, dp(1), 10) : roundBg(Color.TRANSPARENT, 0, 0, 10));
        }
        if (scrollTop && scroll != null) {
            scroll.post(() -> scroll.scrollTo(0, 0));
        }
    }

    private LinearLayout makePage() {
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        return p;
    }

    private LinearLayout makeCard(float padH, float padV) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(roundBg(BG_CARD, BORDER_CARD, dp(1), 18));
        c.setPadding(dp(padH), dp(padV), dp(padH), dp(padV));
        return c;
    }

    private void addCard(LinearLayout parent, View child, float botDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(botDp);
        parent.addView(child, lp);
    }

    private TextView sectionLabel(String text) {
        TextView tv = new TextView(this);
        tv.setText(text.toUpperCase());
        tv.setTextSize(11f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(INK_MUTED);
        tv.setLetterSpacing(0.08f);
        tv.setPadding(dp(4), dp(4), dp(4), dp(8));
        return tv;
    }

    private View hairline() {
        View v = new View(this);
        v.setBackgroundColor(DIVIDER);
        return v;
    }

    private View buildFooter() {
        LinearLayout footer = new LinearLayout(this);
        footer.setOrientation(LinearLayout.VERTICAL);
        footer.setGravity(Gravity.CENTER_HORIZONTAL);
        footer.setPadding(dp(8), dp(14), dp(8), dp(10));

        View rule = new View(this);
        rule.setBackgroundColor(0xFFCBD5E1);
        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(dp(36), dp(1.5f));
        rLp.bottomMargin = dp(10);
        footer.addView(rule, rLp);

        TextView ft = new TextView(this);
        ft.setText("Typewriter Keyboard");
        ft.setTextSize(13f);
        ft.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        ft.setTextColor(INK_DARK);
        ft.setGravity(Gravity.CENTER);

        TextView fs = new TextView(this);
        fs.setText("Developed by Md Shahid · v2.8.0");
        fs.setTextSize(11f);
        fs.setTextColor(INK_SOFT);
        fs.setGravity(Gravity.CENTER);
        fs.setPadding(0, dp(2), 0, 0);

        footer.addView(ft);
        footer.addView(fs);
        return footer;
    }

    // ─────────────────────────── TAB 0: HOME ───────────────────────────
    private LinearLayout buildHomePage() {
        LinearLayout page = makePage();

        // Setup card
        LinearLayout setup = makeCard(16, 14);
        LinearLayout sHead = new LinearLayout(this);
        sHead.setOrientation(LinearLayout.HORIZONTAL);
        sHead.setGravity(Gravity.CENTER_VERTICAL);
        TextView sTitle = new TextView(this);
        sTitle.setText("Setup");
        sTitle.setTextSize(15f);
        sTitle.setTypeface(Typeface.DEFAULT_BOLD);
        sTitle.setTextColor(INK_DARK);
        statusTv = new TextView(this);
        statusTv.setTextSize(11f);
        statusTv.setTypeface(Typeface.DEFAULT_BOLD);
        statusTv.setPadding(dp(9), dp(3.5f), dp(9), dp(3.5f));
        sHead.addView(sTitle, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        sHead.addView(statusTv);
        setup.addView(sHead);

        LinearLayout bRow = new LinearLayout(this);
        bRow.setOrientation(LinearLayout.HORIZONTAL);
        bRow.setPadding(0, dp(12), 0, 0);

        TextView b1 = new TextView(this);
        b1.setText("1. Enable");
        b1.setTextSize(13.5f);
        b1.setTypeface(Typeface.DEFAULT_BOLD);
        b1.setGravity(Gravity.CENTER);
        b1.setTextColor(Color.WHITE);
        b1.setBackground(roundBg(ACCENT, 0, 0, 12));
        b1.setPadding(dp(10), dp(11), dp(10), dp(11));
        b1.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));

        TextView b2 = new TextView(this);
        b2.setText("2. Switch");
        b2.setTextSize(13.5f);
        b2.setTypeface(Typeface.DEFAULT_BOLD);
        b2.setGravity(Gravity.CENTER);
        b2.setTextColor(INK_DARK);
        b2.setBackground(roundBg(BG_SUBTLE, BORDER_CARD, dp(1), 12));
        b2.setPadding(dp(10), dp(11), dp(10), dp(11));
        b2.setOnClickListener(v -> {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.showInputMethodPicker();
        });

        LinearLayout.LayoutParams b1Lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        b1Lp.setMarginEnd(dp(5));
        LinearLayout.LayoutParams b2Lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        b2Lp.setMarginStart(dp(5));
        bRow.addView(b1, b1Lp);
        bRow.addView(b2, b2Lp);
        setup.addView(bRow);
        addCard(page, setup, 14);

        // Try It Live card
        LinearLayout testCard = makeCard(16, 12);
        LinearLayout th = new LinearLayout(this);
        th.setOrientation(LinearLayout.HORIZONTAL);
        th.setGravity(Gravity.CENTER_VERTICAL);
        TextView ttl = new TextView(this);
        ttl.setText("Test Area");
        ttl.setTextSize(14f);
        ttl.setTypeface(Typeface.DEFAULT_BOLD);
        ttl.setTextColor(INK_DARK);

        TextView cp = new TextView(this);
        cp.setText("Copy");
        cp.setTextSize(12f);
        cp.setTypeface(Typeface.DEFAULT_BOLD);
        cp.setTextColor(ACCENT_DARK);
        cp.setPadding(dp(10), dp(4), dp(10), dp(4));
        cp.setOnClickListener(v -> {
            String s = testBox.getText().toString();
            if (!s.trim().isEmpty()) {
                ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("Typewriter", s));
                prefs.addClip(s, false);
                Toast.makeText(this, "Copied to Clipboard", Toast.LENGTH_SHORT).show();
            }
        });
        TextView cl = new TextView(this);
        cl.setText("Clear");
        cl.setTextSize(12f);
        cl.setTextColor(INK_MUTED);
        cl.setPadding(dp(8), dp(4), dp(2), dp(4));
        cl.setOnClickListener(v -> testBox.setText(""));
        th.addView(ttl, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        th.addView(cp);
        th.addView(cl);
        testCard.addView(th);

        testBox = new EditText(this);
        testBox.setHint("Type here to test…");
        testBox.setMinLines(2);
        testBox.setTextSize(15f);
        testBox.setTextColor(INK_DARK);
        testBox.setHintTextColor(INK_SOFT);
        testBox.setBackground(roundBg(BG_PAGE, 0, 0, 12));
        testBox.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams tbLp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tbLp.topMargin = dp(8);
        testCard.addView(testBox, tbLp);
        addCard(page, testCard, 14);

        // Live Keyboard Preview
        LinearLayout pCard = new LinearLayout(this);
        pCard.setOrientation(LinearLayout.VERTICAL);
        pCard.setBackground(roundBg(BG_HEADER, 0, 0, 18));
        pCard.setPadding(dp(5), dp(8), dp(5), dp(5));

        TextView pLbl = new TextView(this);
        pLbl.setText("LIVE PREVIEW");
        pLbl.setTextSize(10f);
        pLbl.setTypeface(Typeface.DEFAULT_BOLD);
        pLbl.setLetterSpacing(0.12f);
        pLbl.setTextColor(0xFF94A3B8);
        pLbl.setGravity(Gravity.CENTER);
        pLbl.setPadding(0, 0, 0, dp(6));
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
                refreshHomeSummary();
                renderLanguages();
            }
            @Override public void onLanguagePickerTap() {
                selectTab(2, true);
            }
            @Override public void onCursorMove(int deltaChars) {
                int pos = testBox.getSelectionStart();
                int len = testBox.getText() != null ? testBox.getText().length() : 0;
                if (pos < 0) pos = len;
                testBox.setSelection(Math.max(0, Math.min(len, pos + deltaChars)));
            }
            @Override public void onGlidePath(float[] pathX, float[] pathY, int count,
                                              java.util.Map<Character, float[]> keyCoords,
                                              float keyUnit, String fallbackSeq) {
                java.util.List<String> cands = PredictionEngine.predictGlidePath(
                    prefs.getActiveLang(), pathX, pathY, count, keyCoords, keyUnit);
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
        addCard(page, pCard, 14);

        // Quick Overview 2x2 Grid (taps straight to the relevant tab!)
        LinearLayout overviewRow1 = new LinearLayout(this);
        overviewRow1.setOrientation(LinearLayout.HORIZONTAL);
        homeThemeVal = addQuickTile(overviewRow1, "Theme", "Ivory", () -> selectTab(1, true), true);
        homeLangVal = addQuickTile(overviewRow1, "Language", "EN", () -> selectTab(2, true), false);
        addCard(page, overviewRow1, 8);

        LinearLayout overviewRow2 = new LinearLayout(this);
        overviewRow2.setOrientation(LinearLayout.HORIZONTAL);
        homeMicVal = addQuickTile(overviewRow2, "Voice Mic", "Tap", this::requestMicPermission, true);
        homeAiVal = addQuickTile(overviewRow2, "Local AI", "Set up", () -> selectTab(3, true), false);
        addCard(page, overviewRow2, 6);

        page.addView(buildFooter());
        return page;
    }

    private TextView addQuickTile(LinearLayout row, String label, String initial, Runnable onClick, boolean gapAfter) {
        LinearLayout card = makeCard(12, 11);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setOnClickListener(v -> onClick.run());

        TextView k = new TextView(this);
        k.setText(label);
        k.setTextSize(10.5f);
        k.setTextColor(INK_MUTED);
        k.setGravity(Gravity.CENTER);

        TextView v = new TextView(this);
        v.setText(initial);
        v.setTextSize(12.5f);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setTextColor(INK_DARK);
        v.setSingleLine(true);
        v.setEllipsize(TextUtils.TruncateAt.END);
        v.setGravity(Gravity.CENTER);
        v.setPadding(0, dp(2), 0, 0);

        card.addView(k);
        card.addView(v);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        if (gapAfter) lp.setMarginEnd(dp(8));
        row.addView(card, lp);
        return v;
    }

    // ─────────────────────────── TAB 1: THEMES ───────────────────────────
    private LinearLayout buildThemesPage() {
        LinearLayout page = makePage();

        // Active theme summary banner
        LinearLayout hero = makeCard(14, 12);
        LinearLayout hRow = new LinearLayout(this);
        hRow.setOrientation(LinearLayout.HORIZONTAL);
        hRow.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout sw = new LinearLayout(this);
        sw.setOrientation(LinearLayout.HORIZONTAL);
        sw.setGravity(Gravity.CENTER);
        sw.setBackground(roundBg(0xFF1E293B, 0, 0, 10));
        sw.setPadding(dp(8), dp(8), dp(8), dp(8));
        themeHeroDot = new View(this);
        themeHeroBs = new View(this);
        sw.addView(themeHeroDot, new LinearLayout.LayoutParams(dp(20), dp(20)));
        LinearLayout.LayoutParams bsLp = new LinearLayout.LayoutParams(dp(14), dp(10));
        bsLp.setMarginStart(dp(4));
        sw.addView(themeHeroBs, bsLp);

        LinearLayout hText = new LinearLayout(this);
        hText.setOrientation(LinearLayout.VERTICAL);
        hText.setPadding(dp(12), 0, dp(8), 0);
        themeHeroName = new TextView(this);
        themeHeroName.setTextSize(14.5f);
        themeHeroName.setTypeface(Typeface.DEFAULT_BOLD);
        themeHeroName.setTextColor(INK_DARK);
        themeHeroTag = new TextView(this);
        themeHeroTag.setTextSize(11.5f);
        themeHeroTag.setTextColor(INK_MUTED);
        hText.addView(themeHeroName);
        hText.addView(themeHeroTag);

        TextView previewLink = new TextView(this);
        previewLink.setText("Preview ›");
        previewLink.setTextSize(12f);
        previewLink.setTypeface(Typeface.DEFAULT_BOLD);
        previewLink.setTextColor(ACCENT_DARK);
        previewLink.setOnClickListener(v -> selectTab(0, true));

        hRow.addView(sw);
        hRow.addView(hText, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        hRow.addView(previewLink);
        hero.addView(hRow);
        addCard(page, hero, 10);

        // Custom Theme Creator launcher
        LinearLayout customCard = makeCard(14, 12);
        LinearLayout cRow = new LinearLayout(this);
        cRow.setOrientation(LinearLayout.HORIZONTAL);
        cRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout cText = new LinearLayout(this);
        cText.setOrientation(LinearLayout.VERTICAL);
        TextView cTitle = new TextView(this);
        cTitle.setText("Custom Theme Creator");
        cTitle.setTextSize(13.5f);
        cTitle.setTypeface(Typeface.DEFAULT_BOLD);
        cTitle.setTextColor(INK_DARK);
        TextView cSub = new TextView(this);
        cSub.setText("Pick your own Background, Key & Accent colors");
        cSub.setTextSize(11.5f);
        cSub.setTextColor(INK_MUTED);
        cText.addView(cTitle);
        cText.addView(cSub);
        TextView cBtn = new TextView(this);
        cBtn.setText("Customize");
        cBtn.setTextSize(12f);
        cBtn.setTypeface(Typeface.DEFAULT_BOLD);
        cBtn.setTextColor(ACCENT_DARK);
        cBtn.setBackground(roundBg(ACCENT_SOFT, ACCENT, dp(1), 10));
        cBtn.setPadding(dp(12), dp(6), dp(12), dp(6));
        cBtn.setOnClickListener(v -> showCustomThemeDialog());
        cRow.addView(cText, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        cRow.addView(cBtn);
        customCard.addView(cRow);
        addCard(page, customCard, 14);

        // Keycap & Appearance card
        page.addView(sectionLabel("Keycap Style"));
        LinearLayout styleCard = makeCard(16, 12);
        styleShapeRow = addChoiceSection(styleCard, "Keycap Shape", false);
        styleSpacingRow = addChoiceSection(styleCard, "Spacing", true);
        styleHeightRow = addChoiceSection(styleCard, "Height", true);
        styleTogglesWrap = new LinearLayout(this);
        styleTogglesWrap.setOrientation(LinearLayout.VERTICAL);
        styleTogglesWrap.setPadding(0, dp(6), 0, 0);
        styleCard.addView(styleTogglesWrap);
        addCard(page, styleCard, 16);

        // Backspace accent color dots
        bsTitle = sectionLabel("Backspace Color");
        page.addView(bsTitle);
        LinearLayout bsCard = makeCard(14, 14);
        bsWrap = new LinearLayout(this);
        bsWrap.setOrientation(LinearLayout.VERTICAL);
        bsCard.addView(bsWrap);
        addCard(page, bsCard, 16);

        // 53 themes gallery (26 Classic + 27 Cinematic Dark)
        page.addView(sectionLabel("Color Themes (" + TypewriterTheme.ALL.size() + ")"));
        themeFilterRow = new LinearLayout(this);
        themeFilterRow.setOrientation(LinearLayout.HORIZONTAL);
        themeFilterRow.setBackground(roundBg(BG_CARD, BORDER_CARD, dp(1), 12));
        themeFilterRow.setPadding(dp(4), dp(4), dp(4), dp(4));
        LinearLayout.LayoutParams tfLp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tfLp.bottomMargin = dp(8);
        page.addView(themeFilterRow, tfLp);

        themeNoticeTv = new TextView(this);
        themeNoticeTv.setText("Cinematic Dark: 27 unofficial fan-inspired original palettes (no third-party artwork or affiliation).");
        themeNoticeTv.setTextSize(11f);
        themeNoticeTv.setTextColor(INK_MUTED);
        themeNoticeTv.setPadding(dp(4), 0, dp(4), dp(8));
        page.addView(themeNoticeTv);

        themesWrap = new LinearLayout(this);
        themesWrap.setOrientation(LinearLayout.VERTICAL);
        addCard(page, themesWrap, 8);

        page.addView(buildFooter());
        return page;
    }

    // ─────────────────────────── TAB 2: LANGUAGES ───────────────────────────
    private LinearLayout buildLanguagesPage() {
        LinearLayout page = makePage();

        page.addView(sectionLabel("Keyboard Layouts (18)"));
        TextView hint = new TextView(this);
        hint.setText("Tap a card to activate. Toggle ✓ to add or remove it from Spacebar swipe.");
        hint.setTextSize(12f);
        hint.setTextColor(INK_MUTED);
        hint.setPadding(dp(4), 0, dp(4), dp(12));
        page.addView(hint);

        langsWrap = new LinearLayout(this);
        langsWrap.setOrientation(LinearLayout.VERTICAL);
        addCard(page, langsWrap, 12);

        LinearLayout trCard = makeCard(16, 12);
        TextView trT = new TextView(this);
        trT.setText("Live Translation");
        trT.setTextSize(13.5f);
        trT.setTypeface(Typeface.DEFAULT_BOLD);
        trT.setTextColor(INK_DARK);
        TextView trS = new TextView(this);
        trS.setText("36 world languages + Auto-Detect right inside the keyboard's Translate bar.");
        trS.setTextSize(12f);
        trS.setTextColor(INK_MUTED);
        trS.setPadding(0, dp(2), 0, 0);
        trCard.addView(trT);
        trCard.addView(trS);
        addCard(page, trCard, 8);

        page.addView(buildFooter());
        return page;
    }

    // ─────────────────────────── TAB 3: LOCAL AI ───────────────────────────
    private LinearLayout buildAiPage() {
        LinearLayout page = makePage();

        // 1. Local Model Card
        page.addView(sectionLabel("On-Device LiteRT-LM Model"));
        LinearLayout modelCard = makeCard(16, 14);

        LinearLayout mHead = new LinearLayout(this);
        mHead.setOrientation(LinearLayout.HORIZONTAL);
        mHead.setGravity(Gravity.CENTER_VERTICAL);

        TextView mTitle = new TextView(this);
        mTitle.setText("Local AI Model");
        mTitle.setTextSize(14.5f);
        mTitle.setTypeface(Typeface.DEFAULT_BOLD);
        mTitle.setTextColor(INK_DARK);

        aiStatusPill = new TextView(this);
        aiStatusPill.setTextSize(10.5f);
        aiStatusPill.setTypeface(Typeface.DEFAULT_BOLD);
        aiStatusPill.setPadding(dp(9), dp(3.5f), dp(9), dp(3.5f));
        mHead.addView(mTitle, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        mHead.addView(aiStatusPill);
        modelCard.addView(mHead);

        aiModelNameTv = new TextView(this);
        aiModelNameTv.setTextSize(13.5f);
        aiModelNameTv.setTypeface(Typeface.DEFAULT_BOLD);
        aiModelNameTv.setTextColor(INK_BODY);
        aiModelNameTv.setPadding(0, dp(10), 0, dp(2));
        modelCard.addView(aiModelNameTv);

        aiModelMetaTv = new TextView(this);
        aiModelMetaTv.setTextSize(11.5f);
        aiModelMetaTv.setTextColor(INK_MUTED);
        modelCard.addView(aiModelMetaTv);

        // Progress UI during file import
        aiProgressWrap = new LinearLayout(this);
        aiProgressWrap.setOrientation(LinearLayout.VERTICAL);
        aiProgressWrap.setPadding(0, dp(10), 0, dp(4));
        aiProgressWrap.setVisibility(View.GONE);

        aiProgressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        aiProgressBar.setMax(100);
        aiProgressWrap.addView(aiProgressBar, new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(10)));

        LinearLayout pRow = new LinearLayout(this);
        pRow.setOrientation(LinearLayout.HORIZONTAL);
        pRow.setGravity(Gravity.CENTER_VERTICAL);
        pRow.setPadding(0, dp(4), 0, 0);
        aiProgressTv = new TextView(this);
        aiProgressTv.setTextSize(11f);
        aiProgressTv.setTextColor(INK_MUTED);
        aiCancelImportBtn = new TextView(this);
        aiCancelImportBtn.setText("Cancel");
        aiCancelImportBtn.setTextSize(11.5f);
        aiCancelImportBtn.setTypeface(Typeface.DEFAULT_BOLD);
        aiCancelImportBtn.setTextColor(0xFFDC2626);
        aiCancelImportBtn.setPadding(dp(8), dp(2), dp(2), dp(2));
        aiCancelImportBtn.setOnClickListener(v -> aiEngine.cancelImport());
        pRow.addView(aiProgressTv, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        pRow.addView(aiCancelImportBtn);
        aiProgressWrap.addView(pRow);
        modelCard.addView(aiProgressWrap);

        // Primary Import Button
        aiImportBtn = new TextView(this);
        aiImportBtn.setText("Import .litertlm Model");
        aiImportBtn.setTextSize(13.5f);
        aiImportBtn.setTypeface(Typeface.DEFAULT_BOLD);
        aiImportBtn.setGravity(Gravity.CENTER);
        aiImportBtn.setTextColor(Color.WHITE);
        aiImportBtn.setBackground(roundBg(ACCENT, 0, 0, 12));
        aiImportBtn.setPadding(dp(12), dp(11), dp(12), dp(11));
        aiImportBtn.setOnClickListener(v -> launchModelPicker());
        LinearLayout.LayoutParams impLp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        impLp.topMargin = dp(12);
        modelCard.addView(aiImportBtn, impLp);

        // Secondary model controls (shown when imported)
        aiModelActionsRow = new LinearLayout(this);
        aiModelActionsRow.setOrientation(LinearLayout.HORIZONTAL);
        aiModelActionsRow.setPadding(0, dp(8), 0, 0);

        aiLoadBtn = makeAiActionBtn("Test Load", false, () -> {
            aiLoadBtn.setEnabled(false);
            aiLoadBtn.setAlpha(0.55f);
            aiStatusPill.setText("Loading…");
            aiEngine.loadModel(new LocalAiEngine.LoadCallback() {
                @Override public void onSuccess(String backendLabel) {
                    Toast.makeText(MainActivity.this, "Loaded on " + backendLabel, Toast.LENGTH_SHORT).show();
                    renderAiTab();
                }
                @Override public void onError(String message) {
                    Toast.makeText(MainActivity.this, message, Toast.LENGTH_LONG).show();
                    renderAiTab();
                }
            });
        });

        aiUnloadBtn = makeAiActionBtn("Unload", false, () -> {
            aiEngine.unload();
            aiSandboxRunning = false;
            Toast.makeText(this, "Model unloaded from RAM", Toast.LENGTH_SHORT).show();
            renderAiTab();
        });

        aiRemoveBtn = makeAiActionBtn("Remove", true, () -> {
            aiEngine.deleteModel(() -> {
                Toast.makeText(this, "Imported model removed", Toast.LENGTH_SHORT).show();
                renderAiTab();
            });
        });

        LinearLayout.LayoutParams a1 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        a1.setMarginEnd(dp(4));
        LinearLayout.LayoutParams a2 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        a2.setMarginEnd(dp(4));
        LinearLayout.LayoutParams a3 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        aiModelActionsRow.addView(aiLoadBtn, a1);
        aiModelActionsRow.addView(aiUnloadBtn, a2);
        aiModelActionsRow.addView(aiRemoveBtn, a3);
        modelCard.addView(aiModelActionsRow);

        TextView recTv = new TextView(this);
        recTv.setText("Or pick any .litertlm file already saved on your phone using the button above.");
        recTv.setTextSize(11f);
        recTv.setTextColor(INK_MUTED);
        recTv.setPadding(0, dp(9), 0, 0);
        modelCard.addView(recTv);
        addCard(page, modelCard, 16);

        // 1b. One-Tap Model Downloader Card (Hugging Face)
        page.addView(sectionLabel("Download a Model (One-Tap)"));
        LinearLayout dlCard = makeCard(16, 10);
        aiCatalogWrap = new LinearLayout(this);
        aiCatalogWrap.setOrientation(LinearLayout.VERTICAL);
        dlCard.addView(aiCatalogWrap);
        TextView dlFoot = new TextView(this);
        dlFoot.setText("Downloads directly from Hugging Face over HTTPS into private app storage. Supports Pause & Resume.");
        dlFoot.setTextSize(11f);
        dlFoot.setTextColor(INK_MUTED);
        dlFoot.setPadding(0, dp(10), 0, dp(4));
        dlCard.addView(dlFoot);
        addCard(page, dlCard, 16);

        // 2. Engine Settings
        page.addView(sectionLabel("Runtime Settings"));
        LinearLayout cfgCard = makeCard(16, 12);
        aiBackendRow = addChoiceSection(cfgCard, "Backend Acceleration", false);
        aiProfileRow = addChoiceSection(cfgCard, "Writing Profile", true);
        aiUnloadRow = addChoiceSection(cfgCard, "Idle Auto-Unload", true);
        TextView cfgHint = new TextView(this);
        cfgHint.setText("Auto tries GPU (OpenCL) first and falls back to CPU if unsupported. Auto-unload frees memory when AI isn't in use.");
        cfgHint.setTextSize(11f);
        cfgHint.setTextColor(INK_MUTED);
        cfgHint.setPadding(0, dp(10), 0, 2);
        cfgCard.addView(cfgHint);
        addCard(page, cfgCard, 16);

        // 3. Quick AI Sandbox
        page.addView(sectionLabel("Quick AI Sandbox"));
        LinearLayout sbCard = makeCard(16, 14);
        aiSandboxInput = new EditText(this);
        aiSandboxInput.setHint("e.g. kal meeting me thoda late ho jaunga pls wait");
        aiSandboxInput.setMinLines(2);
        aiSandboxInput.setTextSize(13.5f);
        aiSandboxInput.setTextColor(INK_DARK);
        aiSandboxInput.setHintTextColor(INK_SOFT);
        aiSandboxInput.setBackground(roundBg(BG_PAGE, 0, 0, 12));
        aiSandboxInput.setPadding(dp(12), dp(10), dp(12), dp(10));
        sbCard.addView(aiSandboxInput);

        LinearLayout customRow = new LinearLayout(this);
        customRow.setOrientation(LinearLayout.HORIZONTAL);
        customRow.setGravity(Gravity.CENTER_VERTICAL);
        customRow.setPadding(0, dp(8), 0, 0);
        aiCustomPromptInput = new EditText(this);
        aiCustomPromptInput.setHint("Custom instruction (optional), e.g. Translate to Hindi");
        aiCustomPromptInput.setSingleLine(true);
        aiCustomPromptInput.setTextSize(12f);
        aiCustomPromptInput.setTextColor(INK_DARK);
        aiCustomPromptInput.setHintTextColor(INK_SOFT);
        aiCustomPromptInput.setBackground(roundBg(BG_PAGE, 0, 0, 10));
        aiCustomPromptInput.setPadding(dp(10), dp(8), dp(10), dp(8));
        TextView askBtn = makeAiActionBtn("Ask AI", false, () -> runAiSandbox("custom"));
        askBtn.setTextColor(Color.WHITE);
        askBtn.setBackground(roundBg(ACCENT, 0, 0, 10));
        askBtn.setPadding(dp(12), dp(8), dp(12), dp(8));
        LinearLayout.LayoutParams cpLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        cpLp.setMarginEnd(dp(6));
        customRow.addView(aiCustomPromptInput, cpLp);
        customRow.addView(askBtn);
        sbCard.addView(customRow);

        HorizontalScrollView sbScroll = new HorizontalScrollView(this);
        sbScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout sbBtns = new LinearLayout(this);
        sbBtns.setOrientation(LinearLayout.HORIZONTAL);
        sbBtns.setPadding(0, dp(10), 0, dp(8));

        String[][] sbActions = {
            {"fix", "Fix"}, {"rewrite", "Rewrite"}, {"professional", "Pro"},
            {"friendly", "Friendly"}, {"reply", "Reply"}, {"expand", "Expand"},
            {"translate", "Translate"}, {"simplify", "Simplify"}, {"complete", "Complete"},
            {"bullets", "Bullets"}, {"hinglish", "Hinglish"}, {"summarize", "Summary"}
        };
        for (int i = 0; i < sbActions.length; i++) {
            final String aid = sbActions[i][0];
            TextView b = makeAiActionBtn(sbActions[i][1], false, () -> runAiSandbox(aid));
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            blp.setMarginEnd(dp(5));
            sbBtns.addView(b, blp);
        }
        aiSandboxStopBtn = makeAiActionBtn("■ Stop", true, () -> {
            aiEngine.cancel();
            aiSandboxRunning = false;
            renderAiTab();
        });
        aiSandboxStopBtn.setVisibility(View.GONE);
        sbBtns.addView(aiSandboxStopBtn);
        sbScroll.addView(sbBtns);
        sbCard.addView(sbScroll);

        aiSandboxOutput = new TextView(this);
        aiSandboxOutput.setText("Import a .litertlm model above, then tap any action (Fix, Simplify, Complete, Bullets, Hinglish…) or enter a custom instruction.");
        aiSandboxOutput.setTextSize(12.5f);
        aiSandboxOutput.setTextColor(INK_MUTED);
        aiSandboxOutput.setBackground(roundBg(BG_SUBTLE, BORDER_CARD, dp(1), 12));
        aiSandboxOutput.setPadding(dp(12), dp(10), dp(12), dp(10));
        sbCard.addView(aiSandboxOutput);
        addCard(page, sbCard, 16);

        // 4. Privacy Card
        LinearLayout pCard = makeCard(16, 12);
        TextView pT = new TextView(this);
        pT.setText("100% On-Device Privacy");
        pT.setTextSize(13.5f);
        pT.setTypeface(Typeface.DEFAULT_BOLD);
        pT.setTextColor(INK_DARK);
        TextView pB = new TextView(this);
        pB.setText("Typewriter Keyboard runs LiteRT-LM 0.20.0 locally on your device. Your model stays in private app storage (never in the APK, never in git). Tapping Download fetches only from Hugging Face over HTTPS; no AI server ever receives your typed text. Tap ✨ AI on the toolbar (or Tools Hub → ✨ AI Write) to use it in any app.");
        pB.setTextSize(11.5f);
        pB.setTextColor(INK_MUTED);
        pB.setLineSpacing(dpf(2f), 1f);
        pB.setPadding(0, dp(3), 0, 0);
        pCard.addView(pT);
        pCard.addView(pB);
        addCard(page, pCard, 8);

        page.addView(buildFooter());
        return page;
    }

    private TextView makeAiActionBtn(String label, boolean danger, Runnable onClick) {
        TextView b = new TextView(this);
        b.setText(label);
        b.setTextSize(12f);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setGravity(Gravity.CENTER);
        b.setSingleLine(true);
        b.setTextColor(danger ? 0xFFDC2626 : INK_DARK);
        b.setBackground(roundBg(BG_SUBTLE, BORDER_CARD, dp(1), 10));
        b.setPadding(dp(8), dp(9), dp(8), dp(9));
        b.setOnClickListener(v -> onClick.run());
        return b;
    }

    private void launchModelPicker() {
        if (aiEngine.isImporting()) {
            Toast.makeText(this, "Import already in progress", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivityForResult(intent, REQ_PICK_MODEL);
        } catch (Exception e) {
            Toast.makeText(this, "No file picker available on this device", Toast.LENGTH_SHORT).show();
        }
    }

    private void runAiSandbox(String action) {
        String txt = aiSandboxInput.getText() != null ? aiSandboxInput.getText().toString().trim() : "";
        String payload = txt;
        if ("custom".equals(action)) {
            String instr = aiCustomPromptInput != null && aiCustomPromptInput.getText() != null
                ? aiCustomPromptInput.getText().toString().trim() : "";
            if (instr.isEmpty()) {
                Toast.makeText(this, "Enter a custom instruction first", Toast.LENGTH_SHORT).show();
                return;
            }
            payload = txt.isEmpty() ? instr : (instr + "\n\nText:\n" + txt);
        } else if (txt.isEmpty()) {
            Toast.makeText(this, "Type something in the sandbox first", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!aiEngine.hasImportedModel()) {
            Toast.makeText(this, "Import a .litertlm model first", Toast.LENGTH_SHORT).show();
            return;
        }
        aiSandboxRunning = true;
        aiSandboxOutput.setTextColor(INK_MUTED);
        aiSandboxOutput.setText("Starting…");
        renderAiTab();

        aiEngine.generate(action, payload, new LocalAiEngine.GenerateCallback() {
            @Override public void onStatus(String status) {
                aiSandboxOutput.setTextColor(INK_MUTED);
                aiSandboxOutput.setText(status);
                renderAiTab();
            }
            @Override public void onPartial(String fullText) {
                aiSandboxOutput.setTextColor(INK_DARK);
                aiSandboxOutput.setText(fullText);
            }
            @Override public void onComplete(String fullText) {
                aiSandboxRunning = false;
                aiSandboxOutput.setTextColor(INK_DARK);
                aiSandboxOutput.setText(fullText);
                renderAiTab();
            }
            @Override public void onError(String message) {
                aiSandboxRunning = false;
                aiSandboxOutput.setTextColor(0xFFDC2626);
                aiSandboxOutput.setText(message);
                renderAiTab();
            }
            @Override public void onCancelled() {
                aiSandboxRunning = false;
                renderAiTab();
            }
        });
    }

    private LocalAiEngine.ImportCallback makeModelTransferCallback(final boolean isDownload, final String label) {
        return new LocalAiEngine.ImportCallback() {
            @Override public void onProgress(long copiedBytes, long totalBytes, int percent) {
                if (aiProgressWrap == null) return;
                aiProgressWrap.setVisibility(View.VISIBLE);
                if (percent >= 0) {
                    aiProgressBar.setIndeterminate(false);
                    aiProgressBar.setProgress(percent);
                    String verb = isDownload ? "Downloading " : "";
                    aiProgressTv.setText(verb + LocalAiEngine.formatBytes(copiedBytes) + " / "
                        + LocalAiEngine.formatBytes(totalBytes) + " (" + percent + "%)");
                } else {
                    aiProgressBar.setIndeterminate(true);
                    aiProgressTv.setText((isDownload ? "Downloaded " : "Copied ")
                        + LocalAiEngine.formatBytes(copiedBytes) + "…");
                }
            }
            @Override public void onComplete(String path, String displayName, long sizeBytes) {
                if (aiProgressWrap != null) aiProgressWrap.setVisibility(View.GONE);
                Toast.makeText(MainActivity.this,
                    (isDownload ? "Ready: " : "Imported ") + displayName, Toast.LENGTH_SHORT).show();
                renderAiTab();
            }
            @Override public void onError(String message) {
                if (aiProgressWrap != null) aiProgressWrap.setVisibility(View.GONE);
                Toast.makeText(MainActivity.this, message, Toast.LENGTH_LONG).show();
                renderAiTab();
            }
            @Override public void onCancelled() {
                if (aiProgressWrap != null) aiProgressWrap.setVisibility(View.GONE);
                Toast.makeText(MainActivity.this,
                    isDownload ? "Download paused (tap Resume anytime)" : "Import cancelled",
                    Toast.LENGTH_SHORT).show();
                renderAiTab();
            }
        };
    }

    private void startCatalogDownload(LocalAiEngine.CatalogModel model) {
        if (aiEngine.isImporting()) {
            Toast.makeText(this, "A download or import is already running", Toast.LENGTH_SHORT).show();
            return;
        }
        aiProgressWrap.setVisibility(View.VISIBLE);
        long existing = aiEngine.hasPartialDownload(model.getId());
        if (existing > 0L && model.getApproxBytes() > 0L) {
            int pct = (int) Math.min(99L, (existing * 100L) / model.getApproxBytes());
            aiProgressBar.setIndeterminate(false);
            aiProgressBar.setProgress(pct);
            aiProgressTv.setText("Resuming " + model.getName() + " from " + LocalAiEngine.formatBytes(existing) + "…");
        } else {
            aiProgressBar.setIndeterminate(true);
            aiProgressTv.setText("Connecting to Hugging Face…");
        }
        if (scroll != null) scroll.smoothScrollTo(0, 0);
        aiEngine.downloadModel(model, makeModelTransferCallback(true, model.getName()));
        renderAiTab();
    }

    private void openExternalUrl(String url) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, "Could not open browser for " + url, Toast.LENGTH_SHORT).show();
        }
    }

    private void renderAiCatalog() {
        if (aiCatalogWrap == null || aiEngine == null) return;
        aiCatalogWrap.removeAllViews();
        boolean busy = aiEngine.isImporting();
        String activeDlId = aiEngine.getActiveDownloadModelId();

        for (int i = 0; i < LocalAiEngine.MODEL_CATALOG.size(); i++) {
            final LocalAiEngine.CatalogModel m = LocalAiEngine.MODEL_CATALOG.get(i);
            if (i > 0) {
                aiCatalogWrap.addView(hairline(), new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(1)));
            }

            boolean installed = aiEngine.isCatalogModelInstalled(m);
            boolean downloadingThis = aiEngine.isDownloading() && m.getId().equals(activeDlId);
            long partialBytes = aiEngine.hasPartialDownload(m.getId());

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(11), 0, dp(11));

            LinearLayout info = new LinearLayout(this);
            info.setOrientation(LinearLayout.VERTICAL);

            LinearLayout titleLine = new LinearLayout(this);
            titleLine.setOrientation(LinearLayout.HORIZONTAL);
            titleLine.setGravity(Gravity.CENTER_VERTICAL);

            TextView nm = new TextView(this);
            nm.setText(m.getName());
            nm.setTextSize(13.5f);
            nm.setTypeface(Typeface.DEFAULT_BOLD);
            nm.setTextColor(INK_DARK);
            titleLine.addView(nm);

            TextView sz = new TextView(this);
            sz.setText("  ·  " + m.getSizeLabel());
            sz.setTextSize(11.5f);
            sz.setTextColor(INK_MUTED);
            titleLine.addView(sz);
            info.addView(titleLine);

            TextView badge = new TextView(this);
            badge.setText(m.getBadge());
            badge.setTextSize(10.5f);
            badge.setTypeface(Typeface.DEFAULT_BOLD);
            badge.setTextColor(m.getGated() ? 0xFFB45309 : ACCENT_DARK);
            badge.setPadding(0, dp(1.5f), 0, dp(1.5f));
            info.addView(badge);

            TextView desc = new TextView(this);
            String descText = m.getDescription();
            if (partialBytes > 0L && !installed && !downloadingThis) {
                descText = "Paused at " + LocalAiEngine.formatBytes(partialBytes) + " · " + descText;
            }
            desc.setText(descText);
            desc.setTextSize(11f);
            desc.setTextColor(INK_MUTED);
            desc.setLineSpacing(dpf(1.5f), 1f);
            info.addView(desc);

            TextView btn = new TextView(this);
            btn.setTextSize(11.5f);
            btn.setTypeface(Typeface.DEFAULT_BOLD);
            btn.setGravity(Gravity.CENTER);
            btn.setSingleLine(true);
            btn.setPadding(dp(11), dp(7), dp(11), dp(7));

            if (installed) {
                btn.setText("✓ Installed");
                btn.setTextColor(ACCENT_DARK);
                btn.setBackground(roundBg(ACCENT_SOFT, 0, 0, 10));
                btn.setEnabled(false);
            } else if (downloadingThis) {
                btn.setText("Active…");
                btn.setTextColor(0xFFB45309);
                btn.setBackground(roundBg(0xFFFEF3C7, 0, 0, 10));
                btn.setEnabled(false);
            } else if (m.getGated()) {
                btn.setText("Open HF ↗");
                btn.setTextColor(INK_DARK);
                btn.setBackground(roundBg(BG_SUBTLE, BORDER_CARD, dp(1), 10));
                btn.setOnClickListener(v -> openExternalUrl(m.getPageUrl()));
            } else {
                btn.setText(partialBytes > 0L ? "Resume" : "Download");
                btn.setTextColor(Color.WHITE);
                btn.setBackground(roundBg(ACCENT, 0, 0, 10));
                btn.setEnabled(!busy);
                btn.setAlpha(busy ? 0.45f : 1f);
                btn.setOnClickListener(v -> startCatalogDownload(m));
            }

            LinearLayout.LayoutParams infoLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            infoLp.setMarginEnd(dp(10));
            row.addView(info, infoLp);
            row.addView(btn);
            aiCatalogWrap.addView(row);
        }
    }

    private void renderAiTab() {
        if (aiStatusPill == null || aiEngine == null) return;
        boolean hasModel = aiEngine.hasImportedModel();
        boolean ready = aiEngine.isReady();
        boolean importing = aiEngine.isImporting();
        boolean downloading = aiEngine.isDownloading();

        aiStatusPill.setText(aiEngine.getStatusSummary());
        aiStatusPill.setTextColor(ready ? ACCENT_DARK : (importing ? 0xFFB45309 : INK_MUTED));
        aiStatusPill.setBackground(roundBg(ready ? ACCENT_SOFT : (importing ? 0xFFFEF3C7 : BG_SUBTLE), 0, 0, 12));

        if (hasModel) {
            aiModelNameTv.setText(aiEngine.getImportedModelDisplayName());
            String sizeStr = LocalAiEngine.formatBytes(aiEngine.getImportedModelSizeBytes());
            String err = aiEngine.getLastError();
            String meta = sizeStr + " · Stored privately on device" + (err.isEmpty() ? "" : ("\nLast error: " + err));
            aiModelMetaTv.setText(meta);
        } else {
            aiModelNameTv.setText("No model installed yet");
            String err = aiEngine.getLastError();
            aiModelMetaTv.setText(err.isEmpty()
                ? "Download a model below with one tap, or import your own .litertlm file."
                : err);
        }

        aiImportBtn.setEnabled(!importing);
        aiImportBtn.setAlpha(importing ? 0.55f : 1f);
        aiImportBtn.setText(hasModel ? "Import Different .litertlm File" : "Import .litertlm File");
        aiProgressWrap.setVisibility(importing ? View.VISIBLE : View.GONE);
        if (aiCancelImportBtn != null) {
            aiCancelImportBtn.setText(downloading ? "Pause" : "Cancel");
        }
        if (importing) {
            int pct = aiEngine.getLastProgressPct();
            long copied = aiEngine.getLastProgressBytes();
            long total = aiEngine.getLastProgressTotal();
            if (pct >= 0 && total > 0L) {
                aiProgressBar.setIndeterminate(false);
                aiProgressBar.setProgress(pct);
                aiProgressTv.setText((downloading ? "Downloading " : "") + LocalAiEngine.formatBytes(copied)
                    + " / " + LocalAiEngine.formatBytes(total) + " (" + pct + "%)");
            }
        }
        aiModelActionsRow.setVisibility(hasModel && !importing ? View.VISIBLE : View.GONE);

        aiLoadBtn.setEnabled(!aiEngine.isLoading() && !importing);
        aiLoadBtn.setAlpha(aiLoadBtn.isEnabled() ? 1f : 0.5f);
        aiUnloadBtn.setEnabled(ready || aiEngine.isLoading());
        aiUnloadBtn.setAlpha(aiUnloadBtn.isEnabled() ? 1f : 0.45f);
        aiRemoveBtn.setEnabled(!importing);
        aiRemoveBtn.setAlpha(aiRemoveBtn.isEnabled() ? 1f : 0.5f);

        if (aiSandboxStopBtn != null) {
            aiSandboxStopBtn.setVisibility(aiSandboxRunning ? View.VISIBLE : View.GONE);
        }

        renderAiCatalog();

        renderChoiceRow(aiBackendRow,
            new String[]{"auto", "gpu", "cpu"},
            new String[]{"Auto", "GPU", "CPU"},
            prefs.getAiBackend(),
            id -> {
                prefs.setAiBackend(id);
                if (aiEngine.isReady()) {
                    aiEngine.unload();
                    Toast.makeText(this, "Backend changed — reload to apply", Toast.LENGTH_SHORT).show();
                }
                renderAiTab();
            }, 12f);

        renderChoiceRow(aiProfileRow,
            new String[]{"standard", "concise", "detailed", "polite", "direct"},
            new String[]{"Std", "Short", "Full", "Polite", "Direct"},
            prefs.getAiProfile(),
            id -> {
                prefs.setAiProfile(id);
                renderAiTab();
            }, 10.5f);

        renderChoiceRow(aiUnloadRow,
            new String[]{"30", "60", "120", "300", "600"},
            new String[]{"30s", "60s", "2m", "5m", "10m"},
            String.valueOf(prefs.getAiIdleUnloadSec()),
            id -> {
                try { prefs.setAiIdleUnloadSec(Integer.parseInt(id)); } catch (Exception ignored) {}
                renderAiTab();
            }, 11.5f);
        refreshHomeSummary();
    }

    // ─────────────────────────── TAB 4: SETTINGS ───────────────────────────
    private LinearLayout buildSettingsPage() {
        LinearLayout page = makePage();

        // Voice & GIFs
        page.addView(sectionLabel("Voice & Media"));
        LinearLayout vgCard = makeCard(16, 12);
        LinearLayout vgHead = new LinearLayout(this);
        vgHead.setOrientation(LinearLayout.HORIZONTAL);
        vgHead.setGravity(Gravity.CENTER_VERTICAL);
        TextView vgTitle = new TextView(this);
        vgTitle.setText("Flow Voice Dictation");
        vgTitle.setTextSize(14f);
        vgTitle.setTypeface(Typeface.DEFAULT_BOLD);
        vgTitle.setTextColor(INK_DARK);
        micPermBtn = new TextView(this);
        micPermBtn.setTextSize(11f);
        micPermBtn.setTypeface(Typeface.DEFAULT_BOLD);
        micPermBtn.setPadding(dp(10), dp(4.5f), dp(10), dp(4.5f));
        micPermBtn.setOnClickListener(v -> requestMicPermission());
        vgHead.addView(vgTitle, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        vgHead.addView(micPermBtn);
        vgCard.addView(vgHead);

        voiceModeRow = addChoiceSection(vgCard, "Language Mode", true);
        voiceStyleRow = addChoiceSection(vgCard, "Output Style", true);
        voiceTogglesWrap = new LinearLayout(this);
        voiceTogglesWrap.setOrientation(LinearLayout.VERTICAL);
        voiceTogglesWrap.setPadding(0, dp(6), 0, dp(2));
        vgCard.addView(voiceTogglesWrap);

        vgCard.addView(hairline(), new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)));
        LinearLayout gRow = new LinearLayout(this);
        gRow.setOrientation(LinearLayout.HORIZONTAL);
        gRow.setGravity(Gravity.CENTER_VERTICAL);
        gRow.setPadding(0, dp(11), 0, dp(2));
        TextView gLbl = new TextView(this);
        gLbl.setText("GIPHY Search & Stickers");
        gLbl.setTextSize(13.5f);
        gLbl.setTextColor(INK_BODY);
        TextView gBadge = new TextView(this);
        gBadge.setText("✓ Ready");
        gBadge.setTextSize(11f);
        gBadge.setTypeface(Typeface.DEFAULT_BOLD);
        gBadge.setTextColor(ACCENT_DARK);
        gBadge.setBackground(roundBg(ACCENT_SOFT, 0, 0, 10));
        gBadge.setPadding(dp(9), dp(3), dp(9), dp(3));
        gRow.addView(gLbl, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        gRow.addView(gBadge);
        vgCard.addView(gRow);
        addCard(page, vgCard, 16);

        // Sound & Feel
        page.addView(sectionLabel("Sound & Haptics"));
        LinearLayout sCard = makeCard(16, 12);
        soundPackRow = addChoiceSection(sCard, "Switch Sound", false);
        TextView[] volHolder = new TextView[1];
        soundVolBar = addSliderSection(sCard, "Key Sound Volume", 0, 100, prefs.getSoundVolumePct(), "%", volHolder,
            val -> prefs.setSoundVolumePct(val),
            () -> { sound.refreshPrefs(); sound.playPreviewClick(); });
        soundVolPctTv = volHolder[0];
        TextView[] hapHolder = new TextView[1];
        hapticStrBar = addSliderSection(sCard, "Haptic Strength", 0, 100, prefs.getHapticStrength(), "%", hapHolder,
            val -> prefs.setHapticStrength(val),
            () -> Haptics.trigger(hapticStrBar, this, prefs, "key"));
        hapticStrPctTv = hapHolder[0];
        feelRow = addChoiceSection(sCard, "Key Feel", true);
        soundTogglesWrap = new LinearLayout(this);
        soundTogglesWrap.setOrientation(LinearLayout.VERTICAL);
        soundTogglesWrap.setPadding(0, dp(6), 0, 0);
        sCard.addView(soundTogglesWrap);
        addCard(page, sCard, 16);

        // Typing & Layout
        page.addView(sectionLabel("Typing & Layout"));
        LinearLayout tCard = makeCard(16, 12);
        spaceRow = addChoiceSection(tCard, "Spacebar Swipe", false);
        oneHandRow = addChoiceSection(tCard, "One-Handed Mode", true);
        TextView[] scHolder = new TextView[1];
        kbScaleBar = addSliderSection(tCard, "Keyboard Height Scale", 85, 130, prefs.getKbHeightScale(), "%", scHolder,
            val -> prefs.setKbHeightScale(val),
            () -> { if (preview != null) preview.refreshTheme(); });
        kbScaleValTv = scHolder[0];
        TextView[] crHolder = new TextView[1];
        cornerRadBar = addSliderSection(tCard, "Key Corner Radius", 4, 22, prefs.getKeyCornerRadiusDp(), " dp", crHolder,
            val -> prefs.setKeyCornerRadiusDp(val),
            () -> { if (preview != null) preview.refreshTheme(); });
        cornerRadValTv = crHolder[0];
        TextView[] bmHolder = new TextView[1];
        botMarginBar = addSliderSection(tCard, "Bottom Margin", 0, 24, prefs.getKbBottomPadDp(), " dp", bmHolder,
            val -> prefs.setKbBottomPadDp(val),
            () -> { if (preview != null) preview.refreshTheme(); });
        botMarginValTv = bmHolder[0];
        typingTogglesWrap = new LinearLayout(this);
        typingTogglesWrap.setOrientation(LinearLayout.VERTICAL);
        typingTogglesWrap.setPadding(0, dp(6), 0, 0);
        tCard.addView(typingTogglesWrap);
        addCard(page, tCard, 14);

        // Productivity & Data (Roadmap Priority 1)
        page.addView(sectionLabel("Productivity & Data"));
        LinearLayout pCard = makeCard(16, 12);
        addActionRow(pCard, "Text Expansion Shortcuts", "Auto-expand ty, omw, {date}, {time}", "Manage ›", () -> showTextExpansionDialog());
        pCard.addView(hairline(), new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)));
        addActionRow(pCard, "Personal Dictionary", "Add or remove custom words per language", "Manage ›", () -> showPersonalDictDialog());
        pCard.addView(hairline(), new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)));
        addActionRow(pCard, "Clipboard Manager", "Search, edit, pin & filter saved clips", "Open ›", () -> showClipboardManagerDialog());
        clipExpiryRow = addChoiceSection(pCard, "Unpinned Clip Expiry", true);
        addCard(page, pCard, 16);

        // Local Backup & Restore (Roadmap §14)
        page.addView(sectionLabel("Backup & Restore"));
        LinearLayout bCard = makeCard(16, 12);
        TextView bHint = new TextView(this);
        bHint.setText("Save themes, settings, shortcuts, dictionary, snippets & pinned clips to a local JSON file (API keys & model paths excluded).");
        bHint.setTextSize(11.5f);
        bHint.setTextColor(INK_MUTED);
        bHint.setPadding(0, 0, 0, dp(10));
        bCard.addView(bHint);
        LinearLayout bRow = new LinearLayout(this);
        bRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView expBtn = makePillAction("Export Backup", true);
        expBtn.setOnClickListener(v -> launchExportBackup());
        TextView impBtn = makePillAction("Restore Backup", false);
        impBtn.setOnClickListener(v -> launchImportBackup());
        LinearLayout.LayoutParams eLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        eLp.setMarginEnd(dp(8));
        bRow.addView(expBtn, eLp);
        bRow.addView(impBtn, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        bCard.addView(bRow);
        addCard(page, bCard, 14);

        // Reset dictionary button (with confirmation)
        TextView resetWordsBtn = new TextView(this);
        resetWordsBtn.setText("Reset Learned Dictionary");
        resetWordsBtn.setTextSize(13f);
        resetWordsBtn.setTypeface(Typeface.DEFAULT_BOLD);
        resetWordsBtn.setGravity(Gravity.CENTER);
        resetWordsBtn.setTextColor(0xFF475569);
        resetWordsBtn.setBackground(roundBg(BG_CARD, BORDER_CARD, dp(1), 14));
        resetWordsBtn.setPadding(dp(12), dp(12), dp(12), dp(12));
        resetWordsBtn.setOnClickListener(v -> new AlertDialog.Builder(this)
            .setTitle("Reset Learned Dictionary?")
            .setMessage("This removes all learned and custom words across every language. Consider exporting a backup first.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Reset", (d, w) -> {
                PredictionEngine.clearUserWords(prefs);
                Toast.makeText(this, "Learned dictionary cleared", Toast.LENGTH_SHORT).show();
            })
            .show());
        addCard(page, resetWordsBtn, 10);

        // Open-Source Licenses & Ownership button
        TextView licensesBtn = new TextView(this);
        licensesBtn.setText("Open-Source Licenses & Notices");
        licensesBtn.setTextSize(13f);
        licensesBtn.setTypeface(Typeface.DEFAULT_BOLD);
        licensesBtn.setGravity(Gravity.CENTER);
        licensesBtn.setTextColor(ACCENT_DARK);
        licensesBtn.setBackground(roundBg(BG_CARD, BORDER_CARD, dp(1), 14));
        licensesBtn.setPadding(dp(12), dp(12), dp(12), dp(12));
        licensesBtn.setOnClickListener(v -> showLicensesDialog());
        addCard(page, licensesBtn, 14);

        TextView priv = new TextView(this);
        priv.setText("Clipboard history, snippets, and learned words stay strictly on your device (Auto Backup disabled). Password fields, Incognito Mode, OTP codes, and Android sensitive-clipboard flags pause capture.");
        priv.setTextSize(11.5f);
        priv.setTextColor(INK_MUTED);
        priv.setGravity(Gravity.CENTER);
        priv.setPadding(dp(10), 0, dp(10), dp(4));
        page.addView(priv);

        page.addView(buildFooter());
        return page;
    }

    private void addActionRow(LinearLayout parent, String title, String sub, String cta, Runnable onClick) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(10), 0, dp(10));
        row.setOnClickListener(v -> onClick.run());
        LinearLayout text = new LinearLayout(this);
        text.setOrientation(LinearLayout.VERTICAL);
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextSize(13.5f);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(INK_DARK);
        TextView s = new TextView(this);
        s.setText(sub);
        s.setTextSize(11.5f);
        s.setTextColor(INK_MUTED);
        text.addView(t);
        text.addView(s);
        TextView b = new TextView(this);
        b.setText(cta);
        b.setTextSize(12f);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(ACCENT_DARK);
        row.addView(text, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(b);
        parent.addView(row);
    }

    private TextView makePillAction(String label, boolean primary) {
        TextView btn = new TextView(this);
        btn.setText(label);
        btn.setTextSize(12.5f);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        btn.setGravity(Gravity.CENTER);
        btn.setTextColor(primary ? Color.WHITE : ACCENT_DARK);
        btn.setBackground(roundBg(primary ? ACCENT : ACCENT_SOFT, primary ? 0 : ACCENT, primary ? 0 : dp(1), 12));
        btn.setPadding(dp(10), dp(10), dp(10), dp(10));
        return btn;
    }

    private void launchExportBackup() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        intent.putExtra(Intent.EXTRA_TITLE, "typewriter-keyboard-backup.json");
        try {
            startActivityForResult(intent, REQ_EXPORT_BACKUP);
        } catch (Exception e) {
            Toast.makeText(this, "No file saver available", Toast.LENGTH_SHORT).show();
        }
    }

    private void launchImportBackup() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/json", "text/plain", "application/octet-stream"});
        try {
            startActivityForResult(intent, REQ_IMPORT_BACKUP);
        } catch (Exception e) {
            Toast.makeText(this, "No file picker available", Toast.LENGTH_SHORT).show();
        }
    }

    private void showCustomThemeDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(14), dp(18), dp(6));

        LinearLayout previewStrip = new LinearLayout(this);
        previewStrip.setOrientation(LinearLayout.HORIZONTAL);
        previewStrip.setGravity(Gravity.CENTER);
        previewStrip.setPadding(dp(12), dp(14), dp(12), dp(14));
        TextView pKey1 = new TextView(this); pKey1.setText("Q"); pKey1.setTextSize(15f); pKey1.setTypeface(Typeface.DEFAULT_BOLD); pKey1.setGravity(Gravity.CENTER);
        TextView pKey2 = new TextView(this); pKey2.setText("W"); pKey2.setTextSize(15f); pKey2.setTypeface(Typeface.DEFAULT_BOLD); pKey2.setGravity(Gravity.CENTER);
        TextView pKey3 = new TextView(this); pKey3.setText("⌫"); pKey3.setTextSize(15f); pKey3.setTypeface(Typeface.DEFAULT_BOLD); pKey3.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams kLp = new LinearLayout.LayoutParams(dp(42), dp(42));
        kLp.setMarginEnd(dp(8));
        previewStrip.addView(pKey1, kLp);
        previewStrip.addView(pKey2, kLp);
        previewStrip.addView(pKey3, new LinearLayout.LayoutParams(dp(48), dp(42)));
        LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        pLp.bottomMargin = dp(12);
        box.addView(previewStrip, pLp);

        EditText nameIn = makeDialogInput("Theme Name", prefs.getCustomThemeName());
        EditText bgIn = makeDialogInput("Background HEX (e.g. #141821)", prefs.getCustomThemeBg());
        EditText keyIn = makeDialogInput("Key Color HEX (e.g. #2A3242)", prefs.getCustomThemeKey());
        EditText accIn = makeDialogInput("Accent HEX (e.g. #38BDF8)", prefs.getCustomThemeAccent());
        box.addView(nameIn);
        box.addView(bgIn);
        box.addView(keyIn);
        box.addView(accIn);

        Runnable updatePreview = () -> {
            TypewriterTheme t = TypewriterTheme.buildCustom(
                nameIn.getText().toString(), bgIn.getText().toString(),
                keyIn.getText().toString(), accIn.getText().toString());
            previewStrip.setBackground(roundBg(t.deckTop, t.accent, dp(1), 12));
            pKey1.setTextColor(t.keyInk); pKey1.setBackground(roundBg(t.capCenter, t.rimMid, dp(1.5f), 10));
            pKey2.setTextColor(t.keyInk); pKey2.setBackground(roundBg(t.capCenter, t.rimMid, dp(1.5f), 10));
            pKey3.setTextColor(t.bsInk); pKey3.setBackground(roundBg(t.bsMid, t.bsTop, dp(1.5f), 10));
        };
        TextWatcher watcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { updatePreview.run(); }
            @Override public void afterTextChanged(Editable s) {}
        };
        bgIn.addTextChangedListener(watcher);
        keyIn.addTextChangedListener(watcher);
        accIn.addTextChangedListener(watcher);
        updatePreview.run();

        // Quick preset chips
        TextView pLbl = new TextView(this);
        pLbl.setText("Quick Presets:");
        pLbl.setTextSize(11f);
        pLbl.setTextColor(INK_MUTED);
        pLbl.setPadding(0, dp(6), 0, dp(4));
        box.addView(pLbl);
        HorizontalScrollView hs = new HorizontalScrollView(this);
        LinearLayout presetsRow = new LinearLayout(this);
        presetsRow.setOrientation(LinearLayout.HORIZONTAL);
        String[][] presets = {
            {"Cyberpunk", "#130F24", "#35205C", "#FF4FD8"},
            {"Emerald", "#10241C", "#244D3A", "#64DDA0"},
            {"Arctic", "#172633", "#29465B", "#8DDCFF"},
            {"Sunset", "#38201E", "#743C35", "#FFA66E"},
            {"Ivory", "#E8DDC6", "#F7F1E3", "#654F39"},
            {"Rose", "#35232D", "#65424F", "#E6A6B9"}
        };
        for (String[] pr : presets) {
            TextView chip = new TextView(this);
            chip.setText(pr[0]);
            chip.setTextSize(11f);
            chip.setTextColor(Color.WHITE);
            chip.setBackground(roundBg(TypewriterTheme.safeParseHex(pr[2], 0xFF334155),
                TypewriterTheme.safeParseHex(pr[3], ACCENT), dp(1.5f), 10));
            chip.setPadding(dp(10), dp(5), dp(10), dp(5));
            chip.setOnClickListener(v -> {
                nameIn.setText(pr[0]);
                bgIn.setText(pr[1]);
                keyIn.setText(pr[2]);
                accIn.setText(pr[3]);
                updatePreview.run();
            });
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            cLp.setMarginEnd(dp(6));
            presetsRow.addView(chip, cLp);
        }
        hs.addView(presetsRow);
        box.addView(hs);

        ScrollView sc = new ScrollView(this);
        sc.addView(box);
        new AlertDialog.Builder(this)
            .setTitle("Custom Theme Creator")
            .setView(sc)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save & Apply", (d, w) -> {
                String bg = normalizeHex(bgIn.getText().toString(), "#141821");
                String key = normalizeHex(keyIn.getText().toString(), "#2A3242");
                String acc = normalizeHex(accIn.getText().toString(), "#38BDF8");
                prefs.setCustomTheme(nameIn.getText().toString(), bg, key, acc);
                refreshAll();
                Toast.makeText(this, "Custom theme applied!", Toast.LENGTH_SHORT).show();
            })
            .show();
    }

    private EditText makeDialogInput(String hint, String value) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setText(value);
        et.setSingleLine(true);
        et.setTextSize(13f);
        et.setPadding(dp(10), dp(8), dp(10), dp(8));
        et.setBackground(roundBg(BG_SUBTLE, BORDER_CARD, dp(1), 10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        et.setLayoutParams(lp);
        return et;
    }

    private String normalizeHex(String raw, String fallback) {
        int c = TypewriterTheme.safeParseHex(raw, Color.parseColor(fallback));
        return String.format(Locale.US, "#%06X", (0xFFFFFF & c));
    }

    private void showTextExpansionDialog() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(12), dp(16), dp(6));

        TextView tip = new TextView(this);
        tip.setText("Type shortcut + Space to expand. Variables: {date}, {time}, {datetime}, {iso}.");
        tip.setTextSize(11.5f);
        tip.setTextColor(INK_MUTED);
        tip.setPadding(0, 0, 0, dp(8));
        root.addView(tip);

        EditText scIn = makeDialogInput("Shortcut (e.g. @@ or addr)", "");
        EditText exIn = makeDialogInput("Expanded text (e.g. me@example.com)", "");
        TextView addBtn = makePillAction("+ Save Shortcut", true);
        LinearLayout listWrap = new LinearLayout(this);
        listWrap.setOrientation(LinearLayout.VERTICAL);
        listWrap.setPadding(0, dp(10), 0, 0);

        Runnable[] rebuild = new Runnable[1];
        rebuild[0] = () -> {
            listWrap.removeAllViews();
            List<Prefs.ExpansionItem> items = prefs.getTextExpansions();
            for (int i = 0; i < items.size(); i++) {
                final int idx = i;
                Prefs.ExpansionItem it = items.get(i);
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setBackground(roundBg(BG_SUBTLE, BORDER_CARD, dp(1), 10));
                row.setPadding(dp(10), dp(7), dp(6), dp(7));
                TextView tv = new TextView(this);
                tv.setText(it.shortcut + "  →  " + it.expansion);
                tv.setTextSize(12.5f);
                tv.setTextColor(INK_DARK);
                tv.setMaxLines(2);
                tv.setEllipsize(TextUtils.TruncateAt.END);
                tv.setOnClickListener(v -> {
                    scIn.setText(it.shortcut);
                    exIn.setText(it.expansion);
                });
                TextView del = new TextView(this);
                del.setText("✕");
                del.setTextSize(13f);
                del.setTextColor(INK_MUTED);
                del.setPadding(dp(8), dp(4), dp(8), dp(4));
                del.setOnClickListener(v -> {
                    List<Prefs.ExpansionItem> cur = prefs.getTextExpansions();
                    if (idx < cur.size()) cur.remove(idx);
                    prefs.saveTextExpansions(cur);
                    rebuild[0].run();
                });
                row.addView(tv, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                row.addView(del);
                LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                rLp.bottomMargin = dp(6);
                listWrap.addView(row, rLp);
            }
        };

        addBtn.setOnClickListener(v -> {
            String sc = scIn.getText().toString().trim().replaceAll("\\s+", "");
            String ex = exIn.getText().toString();
            if (sc.isEmpty() || ex.trim().isEmpty()) {
                Toast.makeText(this, "Enter both shortcut and expansion", Toast.LENGTH_SHORT).show();
                return;
            }
            List<Prefs.ExpansionItem> cur = prefs.getTextExpansions();
            cur.removeIf(item -> item.shortcut.equalsIgnoreCase(sc));
            cur.add(0, new Prefs.ExpansionItem(sc, ex));
            prefs.saveTextExpansions(cur);
            scIn.setText("");
            exIn.setText("");
            rebuild[0].run();
        });

        root.addView(scIn);
        root.addView(exIn);
        root.addView(addBtn);
        root.addView(listWrap);
        rebuild[0].run();

        ScrollView sc = new ScrollView(this);
        sc.addView(root);
        new AlertDialog.Builder(this)
            .setTitle("Text Expansion Shortcuts")
            .setView(sc)
            .setPositiveButton("Done", null)
            .show();
    }

    private void showPersonalDictDialog() {
        String lang = prefs.getActiveLang();
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(12), dp(16), dp(6));

        TextView info = new TextView(this);
        info.setTextSize(11.5f);
        info.setTextColor(INK_MUTED);
        info.setPadding(0, 0, 0, dp(8));
        root.addView(info);

        EditText wordIn = makeDialogInput("Add name, slang, or tech term (2–32 chars)", "");
        TextView addBtn = makePillAction("+ Add Word (" + lang.toUpperCase(Locale.US) + ")", true);
        LinearLayout listWrap = new LinearLayout(this);
        listWrap.setOrientation(LinearLayout.VERTICAL);
        listWrap.setPadding(0, dp(10), 0, 0);

        Runnable[] rebuild = new Runnable[1];
        rebuild[0] = () -> {
            List<String> words = prefs.getUserWords(lang);
            Collections.sort(words, String::compareToIgnoreCase);
            info.setText("Active language: " + lang.toUpperCase(Locale.US) + " · " + words.size() + " custom/learned word(s)");
            listWrap.removeAllViews();
            if (words.isEmpty()) {
                TextView empty = new TextView(this);
                empty.setText("No custom words saved for " + lang.toUpperCase(Locale.US) + " yet.");
                empty.setTextSize(12f);
                empty.setTextColor(INK_MUTED);
                empty.setPadding(0, dp(8), 0, dp(8));
                listWrap.addView(empty);
                return;
            }
            for (String w : words) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setBackground(roundBg(BG_SUBTLE, BORDER_CARD, dp(1), 10));
                row.setPadding(dp(10), dp(6), dp(6), dp(6));
                TextView tv = new TextView(this);
                tv.setText(w);
                tv.setTextSize(13f);
                tv.setTextColor(INK_DARK);
                TextView del = new TextView(this);
                del.setText("✕");
                del.setTextSize(13f);
                del.setTextColor(INK_MUTED);
                del.setPadding(dp(8), dp(4), dp(8), dp(4));
                del.setOnClickListener(v -> {
                    PredictionEngine.removeUserWord(prefs, lang, w);
                    rebuild[0].run();
                });
                row.addView(tv, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                row.addView(del);
                LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                rLp.bottomMargin = dp(5);
                listWrap.addView(row, rLp);
            }
        };

        addBtn.setOnClickListener(v -> {
            String w = wordIn.getText().toString().trim();
            if (w.length() < 2 || w.length() > 32) {
                Toast.makeText(this, "Enter 2 to 32 characters", Toast.LENGTH_SHORT).show();
                return;
            }
            if (PredictionEngine.isExplicit(w.toLowerCase(Locale.ROOT))) {
                Toast.makeText(this, "Word is blocked by Explicit filter", Toast.LENGTH_SHORT).show();
                return;
            }
            PredictionEngine.learnWordExplicit(prefs, lang, w);
            wordIn.setText("");
            rebuild[0].run();
        });

        root.addView(wordIn);
        root.addView(addBtn);
        root.addView(listWrap);
        rebuild[0].run();

        ScrollView sc = new ScrollView(this);
        sc.addView(root);
        new AlertDialog.Builder(this)
            .setTitle("Personal Dictionary")
            .setView(sc)
            .setPositiveButton("Done", null)
            .show();
    }

    private void showClipboardManagerDialog() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(12), dp(16), dp(6));

        EditText searchIn = makeDialogInput("Search clipboard history…", "");
        LinearLayout listWrap = new LinearLayout(this);
        listWrap.setOrientation(LinearLayout.VERTICAL);
        listWrap.setPadding(0, dp(4), 0, 0);

        Runnable[] rebuild = new Runnable[1];
        rebuild[0] = () -> {
            String q = searchIn.getText().toString().trim().toLowerCase(Locale.ROOT);
            listWrap.removeAllViews();
            List<Prefs.ClipItem> clips = prefs.getClips();
            Collections.sort(clips, (a, b) -> a.pinned != b.pinned ? (a.pinned ? -1 : 1) : Long.compare(b.timestamp, a.timestamp));
            int shown = 0;
            for (Prefs.ClipItem item : clips) {
                if (!q.isEmpty() && !item.text.toLowerCase(Locale.ROOT).contains(q)) continue;
                shown++;
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setBackground(roundBg(BG_SUBTLE, BORDER_CARD, dp(1), 10));
                row.setPadding(dp(10), dp(7), dp(6), dp(7));
                LinearLayout col = new LinearLayout(this);
                col.setOrientation(LinearLayout.VERTICAL);
                col.setOnClickListener(v -> showEditClipDialog(item, rebuild[0]));
                TextView catTv = new TextView(this);
                catTv.setText(Prefs.classifyClip(item.text).toUpperCase(Locale.US) + (item.pinned ? " · PINNED" : ""));
                catTv.setTextSize(9.5f);
                catTv.setTypeface(Typeface.DEFAULT_BOLD);
                catTv.setTextColor(ACCENT_DARK);
                TextView tv = new TextView(this);
                tv.setText(item.text);
                tv.setTextSize(12.5f);
                tv.setTextColor(INK_DARK);
                tv.setMaxLines(2);
                tv.setEllipsize(TextUtils.TruncateAt.END);
                col.addView(catTv);
                col.addView(tv);

                TextView pin = new TextView(this);
                pin.setText(item.pinned ? "📌" : "📍");
                pin.setTextSize(14f);
                pin.setAlpha(item.pinned ? 1f : 0.45f);
                pin.setPadding(dp(6), dp(4), dp(6), dp(4));
                pin.setOnClickListener(v -> {
                    List<Prefs.ClipItem> all = prefs.getClips();
                    for (Prefs.ClipItem c : all) if (c.id.equals(item.id)) c.pinned = !c.pinned;
                    prefs.saveClips(all);
                    rebuild[0].run();
                });
                TextView del = new TextView(this);
                del.setText("✕");
                del.setTextSize(13f);
                del.setTextColor(INK_MUTED);
                del.setPadding(dp(6), dp(4), dp(6), dp(4));
                del.setOnClickListener(v -> {
                    List<Prefs.ClipItem> keep = new ArrayList<>();
                    for (Prefs.ClipItem c : prefs.getClips()) if (!c.id.equals(item.id)) keep.add(c);
                    prefs.saveClips(keep);
                    rebuild[0].run();
                });
                row.addView(col, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                row.addView(pin);
                row.addView(del);
                LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                rLp.bottomMargin = dp(6);
                listWrap.addView(row, rLp);
            }
            if (shown == 0) {
                TextView empty = new TextView(this);
                empty.setText(q.isEmpty() ? "No saved clips." : "No clips matching \"" + q + "\".");
                empty.setTextSize(12f);
                empty.setTextColor(INK_MUTED);
                empty.setPadding(0, dp(10), 0, dp(10));
                listWrap.addView(empty);
            }
        };

        searchIn.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { rebuild[0].run(); }
            @Override public void afterTextChanged(Editable s) {}
        });

        root.addView(searchIn);
        root.addView(listWrap);
        rebuild[0].run();

        ScrollView sc = new ScrollView(this);
        sc.addView(root);
        new AlertDialog.Builder(this)
            .setTitle("Clipboard Manager (Tap to Edit)")
            .setView(sc)
            .setPositiveButton("Done", null)
            .show();
    }

    private void showEditClipDialog(Prefs.ClipItem item, Runnable onSaved) {
        EditText et = makeDialogInput("Edit clip text", item.text);
        et.setSingleLine(false);
        et.setMinLines(2);
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(dp(16), dp(12), dp(16), dp(4));
        wrap.addView(et);
        new AlertDialog.Builder(this)
            .setTitle("Edit Saved Clip")
            .setView(wrap)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save", (d, w) -> {
                String txt = et.getText().toString().trim();
                if (!txt.isEmpty()) {
                    prefs.updateClipText(item.id, txt);
                    onSaved.run();
                }
            })
            .show();
    }

    private void showLicensesDialog() {
        String msg = "Typewriter Keyboard v2.8.0\n"
            + "Copyright © 2026 Md Shahid\n\n"
            + "• App License (v2.5.0+): GNU GPL v3.0 or later (GPL-3.0-or-later).\n"
            + "• Historical Releases (v1.0.0–v2.4.0): MIT License (permissions remain intact).\n"
            + "• Release Signing: Persistent RSA-4096 certificate from v2.6.0 onward for conflict-free updates.\n"
            + "• Licensing Policy & Commercial Edition: See LICENSING.md on GitHub.\n\n"
            + "Third-Party Components:\n"
            + "• Wordlists (en, es, fr, de, pt, it, tr, id, ru, ar, hi, bn, ta, te, ur): "
            + "hermitdave/FrequencyWords (OpenSubtitles 2018) — CC BY-SA 4.0 (content) / MIT (code).\n"
            + "• Wordlists (mr, gu, pa): Wikimedia Foundation Wikipedia dumps (2026-12) — CC BY-SA 4.0.\n"
            + "• Local AI Runtime: Google AI Edge LiteRT-LM 0.20.0 — Apache License 2.0 "
            + "(no model weights bundled; downloaded models keep their own upstream terms).\n"
            + "• Cinematic Dark Themes: Unofficial fan-inspired original palettes; no third-party artwork or affiliation.";
        new AlertDialog.Builder(this)
            .setTitle("Open-Source Licenses")
            .setMessage(msg)
            .setPositiveButton("Close", null)
            .setNeutralButton("View on GitHub", (d, w) ->
                openExternalUrl("https://github.com/altshahid786-debug/TypewriterKeyboard/blob/main/THIRD_PARTY_NOTICES.md"))
            .show();
    }

    // ─────────────────────────── INTRO CONTROL ───────────────────────────
    private void showIntro() {
        if (hostFrame == null) return;
        dismissIntroNow();
        final TypewriterIntroView view = new TypewriterIntroView(this, sound, this::dismissIntroNow);
        introOverlay = view;
        hostFrame.addView(view, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
    }

    private void dismissIntroNow() {
        if (introOverlay == null || hostFrame == null) return;
        View old = introOverlay;
        introOverlay = null;
        if (old instanceof TypewriterIntroView) ((TypewriterIntroView) old).cancel();
        try { hostFrame.removeView(old); } catch (Exception ignored) {}
    }

    // ─────────────────────────── INTENTS / LIFECYCLE ───────────────────────────
    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleLaunchIntent(intent);
    }

    private void handleLaunchIntent(Intent intent) {
        if (intent == null) return;
        if (intent.getBooleanExtra("open_ai_tab", false)) {
            intent.removeExtra("open_ai_tab");
            dismissIntroNow();
            selectTab(3, true);
            renderAiTab();
        }
        if (intent.getBooleanExtra("request_mic", false)) {
            intent.removeExtra("request_mic");
            requestMicPermission();
        }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (requestCode == REQ_PICK_MODEL) {
            aiProgressWrap.setVisibility(View.VISIBLE);
            aiProgressBar.setIndeterminate(true);
            aiProgressTv.setText("Preparing copy…");
            aiEngine.importModelFromUri(uri, makeModelTransferCallback(false, "model"));
            renderAiTab();
        } else if (requestCode == REQ_EXPORT_BACKUP) {
            try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                if (os == null) throw new IllegalStateException("Unable to open output stream");
                String json = prefs.exportBackupJson();
                os.write(json.getBytes(StandardCharsets.UTF_8));
                os.flush();
                Toast.makeText(this, "Backup saved!", Toast.LENGTH_LONG).show();
            } catch (Exception e) {
                Toast.makeText(this, "Export failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        } else if (requestCode == REQ_IMPORT_BACKUP) {
            try (InputStream is = getContentResolver().openInputStream(uri)) {
                if (is == null) throw new IllegalStateException("Unable to open input stream");
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                int n;
                int total = 0;
                while ((n = is.read(buf)) != -1) {
                    total += n;
                    if (total > 4 * 1024 * 1024) {
                        throw new IllegalArgumentException("Backup file exceeds 4 MB limit.");
                    }
                    bos.write(buf, 0, n);
                }
                String summary = prefs.importBackupJson(bos.toString("UTF-8"));
                refreshAll();
                Toast.makeText(this, "Restored: " + summary, Toast.LENGTH_LONG).show();
            } catch (Exception e) {
                Toast.makeText(this, "Restore failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        }
    }

    private void requestMicPermission() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "Mic permission already granted", Toast.LENGTH_SHORT).show();
            updateMicStatus();
            return;
        }
        requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC);
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_MIC) {
            boolean ok = grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED;
            Toast.makeText(this, ok ? "Mic enabled" : "Mic permission denied", Toast.LENGTH_SHORT).show();
            updateMicStatus();
        }
    }

    @Override protected void onResume() {
        super.onResume();
        if (aiEngine != null && aiEngine.isImporting()) {
            aiEngine.setImportListener(makeModelTransferCallback(aiEngine.isDownloading(), "model"));
        }
        updateStatus();
        updateMicStatus();
        refreshAll();
    }

    @Override protected void onDestroy() {
        if (aiEngine != null) aiEngine.setImportListener(null);
        dismissIntroNow();
        sound.release();
        super.onDestroy();
    }

    // ─────────────────────────── REFRESHERS ───────────────────────────
    private void updateStatus() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        boolean enabled = false;
        if (imm != null) {
            for (InputMethodInfo info : imm.getEnabledInputMethodList()) {
                if (getPackageName().equals(info.getPackageName())) { enabled = true; break; }
            }
        }
        statusTv.setText(enabled ? "● Enabled" : "● Not Enabled");
        statusTv.setTextColor(Color.parseColor(enabled ? "#0F766E" : "#B45309"));
        statusTv.setBackground(roundBg(Color.parseColor(enabled ? "#CCFBF1" : "#FEF3C7"), 0, 0, 12));
    }

    private void updateMicStatus() {
        boolean ok = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
        if (micPermBtn != null) {
            micPermBtn.setText(ok ? "✓ Ready" : "Grant Mic");
            micPermBtn.setTextColor(ok ? ACCENT_DARK : Color.WHITE);
            micPermBtn.setBackground(roundBg(ok ? ACCENT_SOFT : ACCENT, 0, 0, 12));
        }
        if (homeMicVal != null) {
            homeMicVal.setText(ok ? "Ready" : "Grant");
            homeMicVal.setTextColor(ok ? ACCENT_DARK : INK_DARK);
        }
    }

    private void refreshHomeSummary() {
        if (homeThemeVal != null) homeThemeVal.setText(prefs.getTheme().name);
        if (homeLangVal != null) {
            KeyboardLayouts.Layout l = KeyboardLayouts.byCode(prefs.getActiveLang());
            homeLangVal.setText(l.shortCode + " · " + l.name);
        }
        if (homeAiVal != null && aiEngine != null) {
            if (aiEngine.isReady()) {
                homeAiVal.setText("Ready · " + aiEngine.getActiveBackendLabel());
                homeAiVal.setTextColor(ACCENT_DARK);
            } else if (aiEngine.isDownloading()) {
                homeAiVal.setText("Downloading…");
                homeAiVal.setTextColor(0xFFB45309);
            } else if (aiEngine.isImporting()) {
                homeAiVal.setText("Importing…");
                homeAiVal.setTextColor(0xFFB45309);
            } else if (aiEngine.hasImportedModel()) {
                homeAiVal.setText("Imported");
                homeAiVal.setTextColor(INK_DARK);
            } else {
                homeAiVal.setText("Set up");
                homeAiVal.setTextColor(INK_MUTED);
            }
        }
        if (themeHeroName != null) {
            TypewriterTheme t = prefs.getTheme();
            themeHeroName.setText(t.name);
            themeHeroTag.setText(t.tag + " · " + prefs.getBsAccent().label + " backspace");
            GradientDrawable cap = new GradientDrawable();
            cap.setShape(GradientDrawable.OVAL);
            cap.setColor(t.capCenter);
            cap.setStroke(dp(1.8f), t.rimMid);
            themeHeroDot.setBackground(cap);
            themeHeroBs.setBackground(roundBg(prefs.getBsAccent().id.equals("classic") ? t.bsMid : prefs.getBsAccent().mid, 0, 0, 4));
        }
    }

    private void refreshAll() {
        sound.refreshPrefs();
        if (preview != null) preview.refreshTheme();
        refreshHomeSummary();
        renderStyleControls();
        renderThemes();
        renderBsColors();
        renderLanguages();
        renderAiTab();
        renderVoiceControls();
        renderSoundControls();
        renderTypingControls();
        updateMicStatus();
    }

    // ─────────────────────────── CLEAN CONTROLS ───────────────────────────
    private View makeSwitch(boolean on) {
        FrameLayout track = new FrameLayout(this);
        track.setBackground(roundBg(on ? ACCENT : 0xFFE2E8F0, 0, 0, 12));
        View thumb = new View(this);
        thumb.setBackground(roundBg(Color.WHITE, 0x18000000, dp(0.6f), 10));
        thumb.setElevation(dpf(1.5f));
        FrameLayout.LayoutParams tLp = new FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER_VERTICAL);
        if (on) {
            tLp.gravity = Gravity.CENTER_VERTICAL | Gravity.END;
            tLp.setMarginEnd(dp(3));
        } else {
            tLp.gravity = Gravity.CENTER_VERTICAL | Gravity.START;
            tLp.setMarginStart(dp(3));
        }
        track.addView(thumb, tLp);
        track.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(24)));
        return track;
    }

    private void addSwitchList(LinearLayout container, String[] labels, boolean[] vals, Runnable[] acts, Runnable after) {
        container.removeAllViews();
        for (int i = 0; i < labels.length; i++) {
            final String lbl = labels[i];
            final Runnable act = acts[i];
            LinearLayout r = new LinearLayout(this);
            r.setOrientation(LinearLayout.HORIZONTAL);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(0, dp(10.5f), 0, dp(10.5f));
            TextView tv = new TextView(this);
            tv.setText(lbl);
            tv.setTextSize(13.5f);
            tv.setTextColor(INK_BODY);
            r.addView(tv, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            r.addView(makeSwitch(vals[i]));
            r.setOnClickListener(v -> {
                act.run();
                if ("Clack & Bell Sound".equals(lbl) && prefs.isSoundEnabled()) sound.playBellOnly();
                if ("Haptic Feedback".equals(lbl) && prefs.isHapticEnabled()) Haptics.trigger(v, this, prefs, "key");
                if (after != null) after.run();
                else refreshAll();
            });
            container.addView(r);
            if (i < labels.length - 1) {
                container.addView(hairline(), new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(1)));
            }
        }
    }

    private LinearLayout addChoiceSection(LinearLayout parent, String title, boolean topSpace) {
        TextView lbl = new TextView(this);
        lbl.setText(title);
        lbl.setTextSize(12f);
        lbl.setTypeface(Typeface.DEFAULT_BOLD);
        lbl.setTextColor(INK_MUTED);
        lbl.setPadding(0, dp(topSpace ? 12 : 2), 0, dp(6));
        parent.addView(lbl);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setBackground(roundBg(BG_SUBTLE, 0, 0, 11));
        row.setPadding(dp(3), dp(3), dp(3), dp(3));
        parent.addView(row);
        return row;
    }

    private interface IntConsumerCompat { void accept(int val); }

    private SeekBar addSliderSection(LinearLayout parent, String title, int minVal, int maxVal,
                                     int current, String suffix, TextView[] valOut,
                                     IntConsumerCompat onSlide, Runnable onRelease) {
        LinearLayout hdr = new LinearLayout(this);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        hdr.setPadding(0, dp(12), 0, dp(2));

        TextView lbl = new TextView(this);
        lbl.setText(title);
        lbl.setTextSize(12f);
        lbl.setTypeface(Typeface.DEFAULT_BOLD);
        lbl.setTextColor(INK_MUTED);

        TextView valTv = new TextView(this);
        valTv.setText(current + suffix);
        valTv.setTextSize(12f);
        valTv.setTypeface(Typeface.DEFAULT_BOLD);
        valTv.setTextColor(ACCENT_DARK);
        if (valOut != null && valOut.length > 0) valOut[0] = valTv;

        hdr.addView(lbl, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        hdr.addView(valTv);
        parent.addView(hdr);

        SeekBar bar = new SeekBar(this);
        bar.setMax(Math.max(1, maxVal - minVal));
        bar.setProgress(Math.max(0, Math.min(maxVal - minVal, current - minVal)));
        if (Build.VERSION.SDK_INT >= 21) {
            bar.setProgressTintList(android.content.res.ColorStateList.valueOf(ACCENT));
            bar.setThumbTintList(android.content.res.ColorStateList.valueOf(ACCENT));
        }
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int p, boolean fromUser) {
                int v = minVal + p;
                valTv.setText(v + suffix);
                if (fromUser && onSlide != null) onSlide.accept(v);
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {
                if (onRelease != null) onRelease.run();
            }
        });
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        bp.bottomMargin = dp(2);
        parent.addView(bar, bp);
        return bar;
    }

    private void renderChoiceRow(LinearLayout row, String[] ids, String[] lbls, String current,
                                 KeyboardDrawers.StringCallback onPick, float textSp) {
        row.removeAllViews();
        for (int i = 0; i < ids.length; i++) {
            final String id = ids[i];
            boolean active = id.equals(current);
            TextView btn = new TextView(this);
            btn.setText(lbls[i]);
            btn.setTextSize(textSp);
            btn.setTypeface(active ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            btn.setGravity(Gravity.CENTER);
            btn.setSingleLine(true);
            btn.setEllipsize(TextUtils.TruncateAt.END);
            btn.setTextColor(active ? INK_DARK : INK_MUTED);
            btn.setBackground(active ? roundBg(Color.WHITE, BORDER_CARD, dp(0.8f), 8) : roundBg(Color.TRANSPARENT, 0, 0, 8));
            if (active) btn.setElevation(dpf(1f));
            btn.setPadding(dp(4), dp(7), dp(4), dp(7));
            btn.setOnClickListener(v -> onPick.accept(id));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            row.addView(btn, lp);
        }
    }

    // ─────────────────────────── RENDERERS ───────────────────────────
    private void renderStyleControls() {
        renderChoiceRow(styleShapeRow,
            new String[]{"squircle", "round"},
            new String[]{"Squircle", "Classic Round"},
            prefs.getKeyShape(),
            id -> { prefs.setKeyShape(id); refreshAll(); }, 12f);

        renderChoiceRow(styleSpacingRow,
            new String[]{"wide", "normal"},
            new String[]{"Wide", "Normal"},
            prefs.getKeySpacing(),
            id -> { prefs.setKeySpacing(id); refreshAll(); }, 12f);

        renderChoiceRow(styleHeightRow,
            new String[]{"compact", "normal", "tall"},
            new String[]{"Compact", "Normal", "Tall"},
            prefs.getKbHeight(),
            id -> { prefs.setKbHeight(id); refreshAll(); }, 12f);

        addSwitchList(styleTogglesWrap,
            new String[]{
                "Steel Levers & Springs",
                "Always Uppercase Keycaps",
                "Auto-Dark Theme Match"
            },
            new boolean[]{
                prefs.isLeversEnabled(),
                prefs.isAlwaysUppercase(),
                prefs.isAutoDarkTheme()
            },
            new Runnable[]{
                () -> prefs.setLeversEnabled(!prefs.isLeversEnabled()),
                () -> prefs.setAlwaysUppercase(!prefs.isAlwaysUppercase()),
                () -> prefs.setAutoDarkTheme(!prefs.isAutoDarkTheme())
            },
            this::refreshAll);
    }

    private void renderThemes() {
        int cinematicCount = TypewriterTheme.ALL.size() - TypewriterTheme.CLASSIC_COUNT;
        if (themeFilterRow != null) {
            themeFilterRow.removeAllViews();
            String[] fIds = {"all", "classic", "cinematic"};
            String[] fLabels = {
                "All (" + TypewriterTheme.ALL.size() + ")",
                "Classic (" + TypewriterTheme.CLASSIC_COUNT + ")",
                "Cinematic (" + cinematicCount + ")"
            };
            for (int i = 0; i < fIds.length; i++) {
                final String fid = fIds[i];
                boolean active = fid.equals(themeFilter);
                TextView pill = new TextView(this);
                pill.setText(fLabels[i]);
                pill.setTextSize(11.5f);
                pill.setTypeface(Typeface.DEFAULT_BOLD);
                pill.setGravity(Gravity.CENTER);
                pill.setSingleLine(true);
                pill.setTextColor(active ? Color.WHITE : INK_MUTED);
                pill.setBackground(roundBg(active ? ACCENT : Color.TRANSPARENT, 0, 0, 9));
                pill.setPadding(dp(4), dp(8), dp(4), dp(8));
                pill.setOnClickListener(v -> {
                    sound.playKey();
                    themeFilter = fid;
                    renderThemes();
                });
                themeFilterRow.addView(pill, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            }
        }
        if (themeNoticeTv != null) {
            themeNoticeTv.setVisibility("classic".equals(themeFilter) ? View.GONE : View.VISIBLE);
        }

        java.util.List<TypewriterTheme> shown = new java.util.ArrayList<>();
        java.util.List<TypewriterTheme> rest = new java.util.ArrayList<>();
        if (!"cinematic".equals(themeFilter)) {
            TypewriterTheme.syncCustom(prefs);
            shown.add(TypewriterTheme.getCustom());
        }
        for (TypewriterTheme t : TypewriterTheme.ALL) {
            boolean isCin = TypewriterTheme.isCinematic(t);
            if ("classic".equals(themeFilter) && isCin) continue;
            if ("cinematic".equals(themeFilter) && !isCin) continue;
            if ("cinematic".equals(themeFilter)) {
                if (TypewriterTheme.isFeatured(t)) shown.add(t);
                else rest.add(t);
            } else {
                shown.add(t);
            }
        }
        shown.addAll(rest);

        themesWrap.removeAllViews();
        for (int i = 0; i < shown.size(); i += 2) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int c = 0; c < 2 && i + c < shown.size(); c++) {
                TypewriterTheme t = shown.get(i + c);
                boolean sel = t.id.equals(prefs.getThemeId());
                boolean feat = TypewriterTheme.isFeatured(t);
                LinearLayout card = new LinearLayout(this);
                card.setOrientation(LinearLayout.HORIZONTAL);
                card.setGravity(Gravity.CENTER_VERTICAL);
                card.setBackground(roundBg(
                    sel ? ACCENT_TINT : BG_CARD,
                    sel ? ACCENT : (feat ? t.accent : BORDER_CARD),
                    dp(sel ? 1.8f : (feat ? 1.2f : 1)), 14));
                card.setPadding(dp(10), dp(10), dp(10), dp(10));
                card.setOnClickListener(v -> {
                    sound.playKey();
                    prefs.setThemeId(t.id);
                    if (t.isDark) prefs.setDarkThemeId(t.id);
                    else prefs.setLightThemeId(t.id);
                    prefs.setBsAccentId("classic");
                    refreshAll();
                });

                LinearLayout sw = new LinearLayout(this);
                sw.setOrientation(LinearLayout.HORIZONTAL);
                sw.setGravity(Gravity.CENTER);
                sw.setBackground(roundBg(t.deckBottom, 0x22000000, dp(0.8f), 8));
                sw.setPadding(dp(5), dp(5), dp(5), dp(5));
                TextView mk = new TextView(this);
                mk.setText("A");
                mk.setTextSize(10f);
                mk.setGravity(Gravity.CENTER);
                mk.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
                mk.setTextColor(t.keyInk);
                GradientDrawable md = new GradientDrawable();
                md.setShape(GradientDrawable.OVAL);
                md.setColor(t.capCenter);
                md.setStroke(dp(1.4f), t.rimMid);
                mk.setBackground(md);
                View mb = new View(this);
                mb.setBackground(roundBg(t.bsMid, 0, 0, 4));
                sw.addView(mk, new LinearLayout.LayoutParams(dp(18), dp(18)));
                LinearLayout.LayoutParams mbLp = new LinearLayout.LayoutParams(dp(11), dp(9));
                mbLp.setMarginStart(dp(3));
                sw.addView(mb, mbLp);

                LinearLayout tc = new LinearLayout(this);
                tc.setOrientation(LinearLayout.VERTICAL);
                TextView nm = new TextView(this);
                nm.setText(t.name);
                nm.setTextSize(12.2f);
                nm.setTypeface(Typeface.DEFAULT_BOLD);
                nm.setMaxLines(1);
                nm.setEllipsize(TextUtils.TruncateAt.END);
                nm.setTextColor(sel ? ACCENT_DARK : INK_DARK);
                TextView tg = new TextView(this);
                tg.setText(t.tag);
                tg.setTextSize(10.5f);
                tg.setMaxLines(1);
                tg.setTextColor(feat && !sel ? ACCENT_DARK : INK_MUTED);
                tc.addView(nm);
                tc.addView(tg);

                card.addView(sw);
                LinearLayout.LayoutParams tcLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                tcLp.setMarginStart(dp(9));
                card.addView(tc, tcLp);

                LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                if (c == 0) cLp.setMarginEnd(dp(4)); else cLp.setMarginStart(dp(4));
                row.addView(card, cLp);
            }
            if (shown.size() % 2 == 1 && i + 1 == shown.size()) {
                LinearLayout.LayoutParams spLp = new LinearLayout.LayoutParams(0, 1, 1f);
                spLp.setMarginStart(dp(4));
                row.addView(new View(this), spLp);
            }
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rLp.bottomMargin = dp(8);
            themesWrap.addView(row, rLp);
        }
    }

    private void renderBsColors() {
        bsTitle.setText("BACKSPACE COLOR · " + prefs.getBsAccent().label.toUpperCase());
        bsWrap.removeAllViews();
        for (int rStart = 0; rStart < TypewriterTheme.BS_ACCENTS.size(); rStart += 6) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            for (int c = 0; c < 6 && rStart + c < TypewriterTheme.BS_ACCENTS.size(); c++) {
                TypewriterTheme.BackspaceAccent a = TypewriterTheme.BS_ACCENTS.get(rStart + c);
                boolean active = a.id.equals(prefs.getBsAccentId());
                FrameLayout slot = new FrameLayout(this);
                View dot = new View(this);
                GradientDrawable d = new GradientDrawable();
                d.setShape(GradientDrawable.OVAL);
                d.setColor(a.mid);
                d.setStroke(dp(active ? 2.6f : 1f), active ? INK_DARK : 0xFFCBD5E1);
                dot.setBackground(d);
                dot.setOnClickListener(v -> { sound.playKey(); prefs.setBsAccentId(a.id); refreshAll(); });
                int sz = dp(active ? 34 : 29);
                slot.addView(dot, new FrameLayout.LayoutParams(sz, sz, Gravity.CENTER));
                row.addView(slot, new LinearLayout.LayoutParams(0, dp(38), 1f));
            }
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            if (rStart + 6 < TypewriterTheme.BS_ACCENTS.size()) rLp.bottomMargin = dp(8);
            bsWrap.addView(row, rLp);
        }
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
                card.setOrientation(LinearLayout.HORIZONTAL);
                card.setGravity(Gravity.CENTER_VERTICAL);
                card.setBackground(roundBg(
                    isAct ? ACCENT_TINT : BG_CARD,
                    isAct ? ACCENT : BORDER_CARD,
                    dp(isAct ? 1.8f : 1), 14));
                card.setPadding(dp(11), dp(10), dp(9), dp(10));
                card.setOnClickListener(v -> {
                    sound.playKey();
                    prefs.setActiveLang(l.code);
                    if (preview != null) preview.reloadLanguage();
                    refreshHomeSummary();
                    renderLanguages();
                });

                LinearLayout info = new LinearLayout(this);
                info.setOrientation(LinearLayout.VERTICAL);
                TextView n1 = new TextView(this);
                n1.setText(l.nativeName);
                n1.setTextSize(13f);
                n1.setTypeface(Typeface.DEFAULT_BOLD);
                n1.setTextColor(isAct ? ACCENT_DARK : INK_DARK);
                n1.setMaxLines(1);
                TextView n2 = new TextView(this);
                n2.setText(l.name + (l.isRtl ? " · RTL" : ""));
                n2.setTextSize(10.5f);
                n2.setTextColor(INK_MUTED);
                n2.setMaxLines(1);
                info.addView(n1);
                info.addView(n2);

                TextView chip = new TextView(this);
                chip.setText(isEn ? "✓" : "+");
                chip.setTextSize(12.5f);
                chip.setTypeface(Typeface.DEFAULT_BOLD);
                chip.setGravity(Gravity.CENTER);
                chip.setTextColor(isEn ? Color.WHITE : INK_MUTED);
                chip.setBackground(roundBg(isEn ? ACCENT : BG_SUBTLE, 0, 0, 13));
                chip.setOnClickListener(v -> {
                    prefs.toggleEnabledLang(l.code);
                    if (preview != null) preview.refreshTheme();
                    renderLanguages();
                });

                card.addView(info, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                card.addView(chip, new LinearLayout.LayoutParams(dp(26), dp(26)));

                LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                if (c == 0) cLp.setMarginEnd(dp(4)); else cLp.setMarginStart(dp(4));
                row.addView(card, cLp);
            }
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rLp.bottomMargin = dp(8);
            langsWrap.addView(row, rLp);
        }
    }

    private void renderVoiceControls() {
        renderChoiceRow(voiceModeRow,
            new String[]{"hinglish", "hi", "en", "auto"},
            new String[]{"Hinglish", "हिन्दी", "English", "Auto"},
            prefs.getVoiceLangMode(),
            id -> { prefs.setVoiceLangMode(id); renderVoiceControls(); }, 11f);

        renderChoiceRow(voiceStyleRow,
            new String[]{"polish", "chat", "formal", "bullets"},
            new String[]{"Polish", "Chat", "Formal", "Bullets"},
            prefs.getVoiceStyle(),
            id -> { prefs.setVoiceStyle(id); renderVoiceControls(); }, 11f);

        addSwitchList(voiceTogglesWrap,
            new String[]{
                "DSP Noise Cancel (Opt-in, API 33+)",
                "Whisper Boost (Soft Speech)",
                "Auto-Listen (Continuous)",
                "Remove Fillers & Stutters",
                "Smart Grammar & Punctuation",
                "AI Voice Grammar Fix (Local LLM)"
            },
            new boolean[]{
                prefs.isVoiceDspNc(),
                prefs.isWhisperMode(),
                prefs.isContinuousVoice(),
                prefs.isVoiceCleanFillers(),
                prefs.isVoiceAutoPunct(),
                prefs.isVoiceAiPolish()
            },
            new Runnable[]{
                () -> prefs.setVoiceDspNc(!prefs.isVoiceDspNc()),
                () -> prefs.setWhisperMode(!prefs.isWhisperMode()),
                () -> prefs.setContinuousVoice(!prefs.isContinuousVoice()),
                () -> prefs.setVoiceCleanFillers(!prefs.isVoiceCleanFillers()),
                () -> prefs.setVoiceAutoPunct(!prefs.isVoiceAutoPunct()),
                () -> prefs.setVoiceAiPolish(!prefs.isVoiceAiPolish())
            },
            this::renderVoiceControls);
    }

    private void renderSoundControls() {
        renderChoiceRow(soundPackRow,
            SoundEngine.PACK_IDS,
            new String[]{"Typewr.", "Blue", "Thock", "Soft", "Bell+"},
            prefs.getSoundPack(),
            id -> {
                prefs.setSoundPack(id);
                sound.refreshPrefs();
                if ("bell".equals(id)) sound.playEnterBell();
                else sound.playKey();
                renderSoundControls();
            }, 10.5f);

        if (soundVolBar != null) {
            int vp = prefs.getSoundVolumePct();
            soundVolBar.setProgress(vp);
            if (soundVolPctTv != null) soundVolPctTv.setText(vp + "%");
        }
        if (hapticStrBar != null) {
            int hp = prefs.getHapticStrength();
            hapticStrBar.setProgress(hp);
            if (hapticStrPctTv != null) hapticStrPctTv.setText(hp + "%");
        }

        renderChoiceRow(feelRow,
            new String[]{"soft", "crisp", "heavy"},
            new String[]{"Soft", "Crisp", "Heavy"},
            prefs.getKeyFeel(),
            id -> {
                prefs.setKeyFeel(id);
                sound.refreshPrefs();
                sound.playKey();
                Haptics.trigger(feelRow, this, prefs, "key");
                renderSoundControls();
                if (preview != null) preview.refreshTheme();
            }, 12f);

        addSwitchList(soundTogglesWrap,
            new String[]{"Clack & Bell Sound", "Pitch Variation per Key", "Enter Carriage Bell", "Haptic Feedback"},
            new boolean[]{prefs.isSoundEnabled(), prefs.isSoundPitchVary(), prefs.isEnterBellEnabled(), prefs.isHapticEnabled()},
            new Runnable[]{
                () -> prefs.setSoundEnabled(!prefs.isSoundEnabled()),
                () -> prefs.setSoundPitchVary(!prefs.isSoundPitchVary()),
                () -> prefs.setEnterBellEnabled(!prefs.isEnterBellEnabled()),
                () -> prefs.setHapticEnabled(!prefs.isHapticEnabled())
            },
            this::refreshAll);
    }

    private void renderTypingControls() {
        renderChoiceRow(spaceRow,
            new String[]{"cursor", "lang"},
            new String[]{"Cursor Trackpad", "Language Swipe"},
            prefs.getSpacebarMode(),
            id -> { prefs.setSpacebarMode(id); renderTypingControls(); }, 11.5f);

        renderChoiceRow(oneHandRow,
            new String[]{"off", "left", "right"},
            new String[]{"Off", "Left", "Right"},
            prefs.getOneHandedMode(),
            id -> { prefs.setOneHandedMode(id); refreshAll(); }, 11.5f);

        if (kbScaleBar != null) {
            int sc = prefs.getKbHeightScale();
            kbScaleBar.setProgress(Math.max(0, sc - 85));
            if (kbScaleValTv != null) kbScaleValTv.setText(sc + "%");
        }
        if (cornerRadBar != null) {
            int cr = prefs.getKeyCornerRadiusDp();
            cornerRadBar.setProgress(Math.max(0, cr - 4));
            if (cornerRadValTv != null) cornerRadValTv.setText(cr + " dp");
        }
        if (botMarginBar != null) {
            int bm = prefs.getKbBottomPadDp();
            botMarginBar.setProgress(bm);
            if (botMarginValTv != null) botMarginValTv.setText(bm + " dp");
        }

        renderChoiceRow(clipExpiryRow,
            new String[]{"0", "1", "7", "30"},
            new String[]{"Off", "24h", "7d", "30d"},
            String.valueOf(prefs.getClipExpiryDays()),
            id -> {
                try { prefs.setClipExpiryDays(Integer.parseInt(id)); } catch (Exception ignored) {}
                renderTypingControls();
            }, 11.5f);

        addSwitchList(typingTogglesWrap,
            new String[]{
                "Auto-Correct & Contractions",
                "Text Expansion on Space",
                "Skip OTP Codes in Clipboard",
                "Smart Tap Border Correction",
                "Block Explicit Words",
                "Long-Press Symbol Hints",
                "Key Pop-up Preview",
                "Glide / Swipe-to-Type",
                "Double-Space Period (. )",
                "Smart Punctuation Pull-Back",
                "Emoji Suggestion Hints",
                "Top Number Row (1–0)",
                "Split Landscape Keyboard",
                "Fullscreen Landscape Box",
                "Online Translation",
                "Incognito Mode"
            },
            new boolean[]{
                prefs.isAutoCorrectEnabled(),
                prefs.isTextExpandEnabled(),
                prefs.isClipSkipOtp(),
                prefs.isSmartTapEnabled(),
                prefs.isBlockExplicitEnabled(),
                prefs.isKeyHintsEnabled(),
                prefs.isPopupEnabled(),
                prefs.isGlideTypeEnabled(),
                prefs.isDoubleSpacePeriod(),
                prefs.isSmartPunctuation(),
                prefs.isEmojiSuggestEnabled(),
                prefs.isNumberRowEnabled(),
                prefs.isSplitLandscape(),
                prefs.isLandscapeFullscreen(),
                prefs.isOnlineTranslate(),
                prefs.isIncognitoMode()
            },
            new Runnable[]{
                () -> prefs.setAutoCorrectEnabled(!prefs.isAutoCorrectEnabled()),
                () -> prefs.setTextExpandEnabled(!prefs.isTextExpandEnabled()),
                () -> prefs.setClipSkipOtp(!prefs.isClipSkipOtp()),
                () -> prefs.setSmartTapEnabled(!prefs.isSmartTapEnabled()),
                () -> {
                    boolean next = !prefs.isBlockExplicitEnabled();
                    prefs.setBlockExplicitEnabled(next);
                    PredictionEngine.blockExplicit = next;
                },
                () -> prefs.setKeyHintsEnabled(!prefs.isKeyHintsEnabled()),
                () -> prefs.setPopupEnabled(!prefs.isPopupEnabled()),
                () -> prefs.setGlideTypeEnabled(!prefs.isGlideTypeEnabled()),
                () -> prefs.setDoubleSpacePeriod(!prefs.isDoubleSpacePeriod()),
                () -> prefs.setSmartPunctuation(!prefs.isSmartPunctuation()),
                () -> prefs.setEmojiSuggestEnabled(!prefs.isEmojiSuggestEnabled()),
                () -> prefs.setNumberRowEnabled(!prefs.isNumberRowEnabled()),
                () -> prefs.setSplitLandscape(!prefs.isSplitLandscape()),
                () -> prefs.setLandscapeFullscreen(!prefs.isLandscapeFullscreen()),
                () -> prefs.setOnlineTranslate(!prefs.isOnlineTranslate()),
                () -> prefs.setIncognitoMode(!prefs.isIncognitoMode())
            },
            this::refreshAll);
    }
}
