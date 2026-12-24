package com.typewriter.keyboard;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class KeyboardDrawers {
    public interface StringCallback { void accept(String s); }

    private static int dp(Context c, float v) { return (int) (v * c.getResources().getDisplayMetrics().density); }
    private static float dpf(Context c, float v) { return v * c.getResources().getDisplayMetrics().density; }

    static GradientDrawable roundBg(int fill, int stroke, int strokePx, float radiusPx) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setColor(fill);
        g.setCornerRadius(radiusPx);
        if (strokePx > 0) g.setStroke(strokePx, stroke);
        return g;
    }

    // -------------------------------------------------------------
    // 1. Inline Live Translation Bar (IME-safe inline language picker!)
    // -------------------------------------------------------------
    public static class TranslateBarView extends LinearLayout {
        private final Prefs prefs;
        private final Handler handler = new Handler(Looper.getMainLooper());
        private final TextView srcBtn, tgtBtn, swapBtn, modeBtn, closeBtn, outputTv, insertBtn, statusTv;
        private final LinearLayout outputBox, phraseRow, langPickerRow;
        private final HorizontalScrollView langPickerScroll;
        private String pickingTarget = null; // null | "src" | "tgt"
        private String lastTranslated = "", lastRaw = "";
        private final StringCallback onQuickRef;

        public TranslateBarView(Context ctx, Prefs prefs, StringCallback onInsert, StringCallback onQuick, Runnable onClose) {
            super(ctx);
            this.prefs = prefs;
            this.onQuickRef = onQuick;
            setOrientation(VERTICAL);
            setPadding(dp(ctx, 8), dp(ctx, 7), dp(ctx, 8), dp(ctx, 6));

            LinearLayout top = new LinearLayout(ctx);
            top.setOrientation(HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);

            srcBtn = new TextView(ctx);
            srcBtn.setTextSize(12f); srcBtn.setTypeface(Typeface.DEFAULT_BOLD);
            srcBtn.setGravity(Gravity.CENTER); srcBtn.setSingleLine(true);
            srcBtn.setPadding(dp(ctx, 8), dp(ctx, 5), dp(ctx, 8), dp(ctx, 5));
            srcBtn.setOnClickListener(v -> togglePicker("src"));

            tgtBtn = new TextView(ctx);
            tgtBtn.setTextSize(12f); tgtBtn.setTypeface(Typeface.DEFAULT_BOLD);
            tgtBtn.setGravity(Gravity.CENTER); tgtBtn.setSingleLine(true);
            tgtBtn.setPadding(dp(ctx, 8), dp(ctx, 5), dp(ctx, 8), dp(ctx, 5));
            tgtBtn.setOnClickListener(v -> togglePicker("tgt"));

            swapBtn = new TextView(ctx);
            swapBtn.setText("⇄"); swapBtn.setTextSize(14f); swapBtn.setGravity(Gravity.CENTER);
            swapBtn.setOnClickListener(v -> {
                String oldSrc = prefs.getSrcLang();
                String oldTgt = prefs.getTgtLang();
                prefs.setSrcLang(oldTgt);
                prefs.setTgtLang("auto".equals(oldSrc) ? "en" : oldSrc);
                pickingTarget = null;
                applyTheme();
                updateTranslation(lastRaw);
            });

            modeBtn = new TextView(ctx);
            modeBtn.setTextSize(11f); modeBtn.setTypeface(Typeface.DEFAULT_BOLD); modeBtn.setGravity(Gravity.CENTER);
            modeBtn.setPadding(dp(ctx, 8), dp(ctx, 4), dp(ctx, 8), dp(ctx, 4));
            modeBtn.setOnClickListener(v -> {
                prefs.setOnlineTranslate(!prefs.isOnlineTranslate());
                applyTheme();
                updateTranslation(lastRaw);
            });

            closeBtn = new TextView(ctx);
            closeBtn.setText("✕"); closeBtn.setTextSize(14f); closeBtn.setGravity(Gravity.CENTER);
            closeBtn.setOnClickListener(v -> onClose.run());

            top.addView(srcBtn, new LayoutParams(0, dp(ctx, 30), 1f));
            LayoutParams swLp = new LayoutParams(dp(ctx, 30), dp(ctx, 30));
            swLp.setMargins(dp(ctx, 3), 0, dp(ctx, 3), 0);
            top.addView(swapBtn, swLp);
            top.addView(tgtBtn, new LayoutParams(0, dp(ctx, 30), 1f));
            LayoutParams mLp = new LayoutParams(LayoutParams.WRAP_CONTENT, dp(ctx, 28));
            mLp.setMarginStart(dp(ctx, 4));
            top.addView(modeBtn, mLp);
            top.addView(closeBtn, new LayoutParams(dp(ctx, 28), dp(ctx, 28)));
            addView(top);

            // Inline horizontal language picker (replaces PopupWindow Spinner so IME never crashes!)
            langPickerScroll = new HorizontalScrollView(ctx);
            langPickerScroll.setHorizontalScrollBarEnabled(false);
            langPickerRow = new LinearLayout(ctx);
            langPickerRow.setOrientation(HORIZONTAL);
            langPickerScroll.addView(langPickerRow);
            langPickerScroll.setVisibility(GONE);
            LayoutParams lpLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            lpLp.topMargin = dp(ctx, 5);
            addView(langPickerScroll, lpLp);

            outputBox = new LinearLayout(ctx);
            outputBox.setOrientation(HORIZONTAL);
            outputBox.setGravity(Gravity.CENTER_VERTICAL);
            outputBox.setPadding(dp(ctx, 10), dp(ctx, 6), dp(ctx, 6), dp(ctx, 6));

            outputTv = new TextView(ctx);
            outputTv.setTextSize(13f);
            outputTv.setText("Type on keys or tap a phrase below…");

            insertBtn = new TextView(ctx);
            insertBtn.setText("Insert"); insertBtn.setTextSize(12f); insertBtn.setTypeface(Typeface.DEFAULT_BOLD);
            insertBtn.setTextColor(Color.WHITE);
            insertBtn.setPadding(dp(ctx, 10), dp(ctx, 5), dp(ctx, 10), dp(ctx, 5));
            insertBtn.setOnClickListener(v -> { if (!lastTranslated.isEmpty()) onInsert.accept(lastTranslated); });

            outputBox.addView(outputTv, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
            LayoutParams iLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            iLp.setMarginStart(dp(ctx, 6));
            outputBox.addView(insertBtn, iLp);
            LayoutParams boxLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            boxLp.topMargin = dp(ctx, 5);
            addView(outputBox, boxLp);

            HorizontalScrollView hs = new HorizontalScrollView(ctx);
            hs.setHorizontalScrollBarEnabled(false);
            phraseRow = new LinearLayout(ctx);
            phraseRow.setOrientation(HORIZONTAL);
            hs.addView(phraseRow);
            LayoutParams hsLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            hsLp.topMargin = dp(ctx, 5);
            addView(hs, hsLp);

            statusTv = new TextView(ctx);
            statusTv.setTextSize(10.5f);
            statusTv.setPadding(dp(ctx, 2), dp(ctx, 3), dp(ctx, 2), 0);
            addView(statusTv);

            applyTheme();
        }

        private void togglePicker(String which) {
            pickingTarget = which.equals(pickingTarget) ? null : which;
            applyTheme();
        }

        private String labelFor(String code) {
            return TranslatorEngine.labelFor(code);
        }

        private void buildPickerRow() {
            Context ctx = getContext();
            TypewriterTheme t = prefs.getTheme();
            langPickerRow.removeAllViews();
            if (pickingTarget == null) {
                langPickerScroll.setVisibility(GONE);
                return;
            }
            langPickerScroll.setVisibility(VISIBLE);
            boolean isSrc = "src".equals(pickingTarget);
            String current = isSrc ? prefs.getSrcLang() : prefs.getTgtLang();
            List<TranslatorEngine.LangItem> list = isSrc ? TranslatorEngine.SOURCE_LANGUAGES : TranslatorEngine.LANGUAGES;
            for (TranslatorEngine.LangItem item : list) {
                boolean sel = item.code.equals(current);
                TextView pill = new TextView(ctx);
                pill.setText(item.label); pill.setTextSize(11.5f);
                if (sel) pill.setTypeface(Typeface.DEFAULT_BOLD);
                pill.setTextColor(sel ? Color.WHITE : t.text);
                pill.setBackground(roundBg(sel ? t.accent : t.drawerCard, sel ? t.accent : t.drawerBorder, dp(ctx, 1), dpf(ctx, 13)));
                pill.setPadding(dp(ctx, 10), dp(ctx, 5), dp(ctx, 10), dp(ctx, 5));
                pill.setOnClickListener(v -> {
                    if (isSrc) prefs.setSrcLang(item.code);
                    else prefs.setTgtLang(item.code);
                    pickingTarget = null;
                    applyTheme();
                    updateTranslation(lastRaw);
                });
                LayoutParams lp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
                lp.setMarginEnd(dp(ctx, 5));
                langPickerRow.addView(pill, lp);
            }
        }

        private void buildChips() {
            Context ctx = getContext();
            TypewriterTheme t = prefs.getTheme();
            phraseRow.removeAllViews();
            for (String p : TranslatorEngine.QUICK_PHRASES) {
                TextView chip = new TextView(ctx);
                chip.setText(p); chip.setTextSize(11.5f); chip.setTextColor(t.text);
                chip.setBackground(roundBg(t.drawerCard, t.drawerBorder, dp(ctx, 1), dpf(ctx, 14)));
                chip.setPadding(dp(ctx, 10), dp(ctx, 4), dp(ctx, 10), dp(ctx, 4));
                chip.setOnClickListener(v -> { onQuickRef.accept(p); updateTranslation(p); });
                LayoutParams lp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
                lp.setMarginEnd(dp(ctx, 6));
                phraseRow.addView(chip, lp);
            }
        }

        public void updateTranslation(String raw) {
            lastRaw = raw == null ? "" : raw;
            String trimmed = lastRaw.trim();
            TypewriterTheme t = prefs.getTheme();
            if (trimmed.isEmpty()) {
                lastTranslated = "";
                outputTv.setText("Type on keys or tap a phrase below…");
                outputTv.setTextColor(t.muted);
                outputTv.setTextDirection(TEXT_DIRECTION_LTR);
                return;
            }
            String from = prefs.getSrcLang(), to = prefs.getTgtLang();
            TranslatorEngine.translateAsync(trimmed, from, to, prefs.isOnlineTranslate(), (res, online) -> handler.post(() -> {
                if (!lastRaw.trim().equals(trimmed)) return;
                lastTranslated = res;
                outputTv.setText(res);
                outputTv.setTextColor(t.text);
                outputTv.setTextDirection(TranslatorEngine.isRtl(to) ? TEXT_DIRECTION_RTL : TEXT_DIRECTION_LTR);
                statusTv.setText(online ? "Online translation · 13 languages" : "Offline phrase & word engine · 13 languages");
            }));
        }

        public void applyTheme() {
            Context ctx = getContext();
            TypewriterTheme t = prefs.getTheme();
            setBackgroundColor(t.drawerBg);
            boolean srcOpen = "src".equals(pickingTarget);
            boolean tgtOpen = "tgt".equals(pickingTarget);
            srcBtn.setText(labelFor(prefs.getSrcLang()) + " ▾");
            srcBtn.setTextColor(srcOpen ? t.accentInk : t.text);
            srcBtn.setBackground(roundBg(srcOpen ? t.accentSoft : t.drawerCard, srcOpen ? t.accent : t.drawerBorder, dp(ctx, 1), dpf(ctx, 10)));
            tgtBtn.setText(labelFor(prefs.getTgtLang()) + " ▾");
            tgtBtn.setTextColor(tgtOpen ? t.accentInk : t.text);
            tgtBtn.setBackground(roundBg(tgtOpen ? t.accentSoft : t.drawerCard, tgtOpen ? t.accent : t.drawerBorder, dp(ctx, 1), dpf(ctx, 10)));
            swapBtn.setTextColor(t.text);
            swapBtn.setBackground(roundBg(t.drawerCard, t.drawerBorder, dp(ctx, 1), dpf(ctx, 15)));
            closeBtn.setTextColor(t.muted);
            boolean on = prefs.isOnlineTranslate();
            modeBtn.setText(on ? "Online" : "Offline");
            modeBtn.setTextColor(on ? t.accentInk : t.muted);
            modeBtn.setBackground(roundBg(on ? t.accentSoft : t.drawerCard, on ? t.accent : t.drawerBorder, dp(ctx, 1), dpf(ctx, 10)));
            outputBox.setBackground(roundBg(t.drawerCard, t.drawerBorder, dp(ctx, 1), dpf(ctx, 10)));
            insertBtn.setBackground(roundBg(t.accent, 0, 0, dpf(ctx, 8)));
            outputTv.setTextColor(lastTranslated.isEmpty() ? t.muted : t.text);
            statusTv.setTextColor(t.muted);
            statusTv.setText(on ? "Online mode · 36 languages (falls back offline)" : "Offline glossary · 36 languages in Online mode");
            buildPickerRow();
            buildChips();
        }
    }

    // -------------------------------------------------------------
    // 2. Clipboard Manager Drawer
    // -------------------------------------------------------------
    public static class ClipboardDrawerView extends LinearLayout {
        private final Prefs prefs;
        private final StringCallback onInsert;
        private final TextView backBtn, titleTv, saveBtn, clearBtn;
        private final LinearLayout listWrap;

        public ClipboardDrawerView(Context ctx, Prefs prefs, StringCallback onInsert, Runnable onSaveCurrent, Runnable onClose) {
            super(ctx);
            this.prefs = prefs;
            this.onInsert = onInsert;
            setOrientation(VERTICAL);
            setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, dp(ctx, 256)));

            LinearLayout header = new LinearLayout(ctx);
            header.setOrientation(HORIZONTAL);
            header.setGravity(Gravity.CENTER_VERTICAL);
            header.setPadding(dp(ctx, 10), dp(ctx, 8), dp(ctx, 10), dp(ctx, 8));

            backBtn = new TextView(ctx);
            backBtn.setText("← Keys"); backBtn.setTextSize(12.5f); backBtn.setTypeface(Typeface.DEFAULT_BOLD);
            backBtn.setPadding(dp(ctx, 10), dp(ctx, 5), dp(ctx, 10), dp(ctx, 5));
            backBtn.setOnClickListener(v -> onClose.run());

            titleTv = new TextView(ctx);
            titleTv.setText("Clipboard"); titleTv.setTextSize(13.5f); titleTv.setTypeface(Typeface.DEFAULT_BOLD);
            titleTv.setPadding(dp(ctx, 10), 0, 0, 0);

            saveBtn = new TextView(ctx);
            saveBtn.setText("+ Pin Text"); saveBtn.setTextSize(12f); saveBtn.setTypeface(Typeface.DEFAULT_BOLD);
            saveBtn.setPadding(dp(ctx, 9), dp(ctx, 5), dp(ctx, 9), dp(ctx, 5));
            saveBtn.setOnClickListener(v -> { onSaveCurrent.run(); refresh(); });

            clearBtn = new TextView(ctx);
            clearBtn.setText("Clear"); clearBtn.setTextSize(12f);
            clearBtn.setPadding(dp(ctx, 9), dp(ctx, 5), dp(ctx, 9), dp(ctx, 5));
            clearBtn.setOnClickListener(v -> {
                List<Prefs.ClipItem> keep = new ArrayList<>();
                for (Prefs.ClipItem it : prefs.getClips()) if (it.pinned) keep.add(it);
                prefs.saveClips(keep);
                refresh();
            });

            header.addView(backBtn);
            header.addView(titleTv, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
            LayoutParams sLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            sLp.setMarginEnd(dp(ctx, 6));
            header.addView(saveBtn, sLp);
            header.addView(clearBtn);
            addView(header);

            ScrollView scroll = new ScrollView(ctx);
            listWrap = new LinearLayout(ctx);
            listWrap.setOrientation(VERTICAL);
            listWrap.setPadding(dp(ctx, 10), dp(ctx, 6), dp(ctx, 10), dp(ctx, 10));
            scroll.addView(listWrap);
            addView(scroll, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
            refresh();
        }

        public void refresh() {
            Context ctx = getContext();
            TypewriterTheme t = prefs.getTheme();
            setBackgroundColor(t.drawerBg);
            backBtn.setTextColor(t.text);
            backBtn.setBackground(roundBg(t.drawerCard, t.drawerBorder, dp(ctx, 1), dpf(ctx, 8)));
            titleTv.setTextColor(t.text);
            saveBtn.setTextColor(t.accentInk);
            saveBtn.setBackground(roundBg(t.accentSoft, t.accent, dp(ctx, 1), dpf(ctx, 8)));
            clearBtn.setTextColor(t.muted);
            clearBtn.setBackground(roundBg(t.drawerCard, t.drawerBorder, dp(ctx, 1), dpf(ctx, 8)));

            listWrap.removeAllViews();
            List<Prefs.ClipItem> clips = prefs.getClips();
            Collections.sort(clips, (a, b) -> a.pinned != b.pinned ? (a.pinned ? -1 : 1) : Long.compare(b.timestamp, a.timestamp));
            if (clips.isEmpty()) {
                TextView empty = new TextView(ctx);
                empty.setText("Copy text in any app to save it here automatically.");
                empty.setTextSize(12.5f); empty.setGravity(Gravity.CENTER); empty.setTextColor(t.muted);
                empty.setPadding(dp(ctx, 16), dp(ctx, 36), dp(ctx, 16), dp(ctx, 36));
                listWrap.addView(empty);
                return;
            }
            for (Prefs.ClipItem item : clips) {
                LinearLayout row = new LinearLayout(ctx);
                row.setOrientation(HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setBackground(roundBg(t.drawerCard, t.drawerBorder, dp(ctx, 1), dpf(ctx, 11)));
                row.setPadding(dp(ctx, 10), dp(ctx, 8), dp(ctx, 6), dp(ctx, 8));

                TextView txt = new TextView(ctx);
                txt.setText(item.text); txt.setTextSize(12.5f); txt.setMaxLines(2); txt.setTextColor(t.text);
                txt.setOnClickListener(v -> onInsert.accept(item.text));

                TextView pin = new TextView(ctx);
                pin.setText(item.pinned ? "📌" : "📍"); pin.setTextSize(14f); pin.setAlpha(item.pinned ? 1f : 0.45f);
                pin.setPadding(dp(ctx, 6), dp(ctx, 4), dp(ctx, 6), dp(ctx, 4));
                pin.setOnClickListener(v -> {
                    List<Prefs.ClipItem> all = prefs.getClips();
                    for (Prefs.ClipItem c : all) if (c.id.equals(item.id)) c.pinned = !c.pinned;
                    prefs.saveClips(all);
                    refresh();
                });

                TextView del = new TextView(ctx);
                del.setText("✕"); del.setTextSize(13f); del.setTextColor(t.muted);
                del.setPadding(dp(ctx, 6), dp(ctx, 4), dp(ctx, 6), dp(ctx, 4));
                del.setOnClickListener(v -> {
                    List<Prefs.ClipItem> keep = new ArrayList<>();
                    for (Prefs.ClipItem c : prefs.getClips()) if (!c.id.equals(item.id)) keep.add(c);
                    prefs.saveClips(keep);
                    refresh();
                });

                row.addView(txt, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
                row.addView(pin);
                row.addView(del);
                LayoutParams rLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                rLp.bottomMargin = dp(ctx, 6);
                listWrap.addView(row, rLp);
            }
        }
    }

    // -------------------------------------------------------------
    // 3. iOS-Style Emoji Picker Drawer
    // -------------------------------------------------------------
    public static class EmojiDrawerView extends LinearLayout {
        private final Prefs prefs;
        private final StringCallback onEmoji;
        private String activeCat = "smileys";
        private final TextView catLabel, abcBtn, bsBtn;
        private final LinearLayout toneBar, gridWrap, tabRow, bottomBar;

        public EmojiDrawerView(Context ctx, Prefs prefs, StringCallback onEmoji, Runnable onBackspace, Runnable onClose) {
            super(ctx);
            this.prefs = prefs;
            this.onEmoji = onEmoji;
            setOrientation(VERTICAL);
            setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, dp(ctx, 256)));

            LinearLayout top = new LinearLayout(ctx);
            top.setOrientation(HORIZONTAL); top.setGravity(Gravity.CENTER_VERTICAL);
            top.setPadding(dp(ctx, 12), dp(ctx, 6), dp(ctx, 10), dp(ctx, 4));
            catLabel = new TextView(ctx);
            catLabel.setTextSize(11.5f); catLabel.setTypeface(Typeface.DEFAULT_BOLD);
            toneBar = new LinearLayout(ctx);
            toneBar.setOrientation(HORIZONTAL); toneBar.setGravity(Gravity.CENTER_VERTICAL);
            top.addView(catLabel, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
            top.addView(toneBar);
            addView(top);

            ScrollView scroll = new ScrollView(ctx);
            gridWrap = new LinearLayout(ctx);
            gridWrap.setOrientation(VERTICAL);
            gridWrap.setPadding(dp(ctx, 6), dp(ctx, 2), dp(ctx, 6), dp(ctx, 6));
            scroll.addView(gridWrap);
            addView(scroll, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));

            bottomBar = new LinearLayout(ctx);
            bottomBar.setOrientation(HORIZONTAL); bottomBar.setGravity(Gravity.CENTER_VERTICAL);
            bottomBar.setPadding(dp(ctx, 8), dp(ctx, 5), dp(ctx, 8), dp(ctx, 7));

            abcBtn = new TextView(ctx);
            abcBtn.setText("ABC"); abcBtn.setTextSize(12.5f);
            abcBtn.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
            abcBtn.setGravity(Gravity.CENTER);
            abcBtn.setPadding(dp(ctx, 11), dp(ctx, 6), dp(ctx, 11), dp(ctx, 6));
            abcBtn.setOnClickListener(v -> onClose.run());

            HorizontalScrollView tabScroll = new HorizontalScrollView(ctx);
            tabScroll.setHorizontalScrollBarEnabled(false);
            tabRow = new LinearLayout(ctx);
            tabRow.setOrientation(HORIZONTAL); tabRow.setGravity(Gravity.CENTER_VERTICAL);
            tabScroll.addView(tabRow);

            bsBtn = new TextView(ctx);
            bsBtn.setText("⌫"); bsBtn.setTextSize(15f); bsBtn.setGravity(Gravity.CENTER);
            bsBtn.setPadding(dp(ctx, 11), dp(ctx, 4), dp(ctx, 11), dp(ctx, 4));
            bsBtn.setOnClickListener(v -> onBackspace.run());

            bottomBar.addView(abcBtn);
            LayoutParams tsLp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
            tsLp.setMargins(dp(ctx, 4), 0, dp(ctx, 4), 0);
            bottomBar.addView(tabScroll, tsLp);
            bottomBar.addView(bsBtn);
            addView(bottomBar);
            refresh();
        }

        public void refresh() {
            Context ctx = getContext();
            TypewriterTheme t = prefs.getTheme();
            TypewriterTheme.BackspaceAccent bs = prefs.getBsAccent();
            boolean customBs = !"classic".equals(prefs.getBsAccentId()) || "ivory".equals(t.id);
            setBackgroundColor(t.drawerBg);
            bottomBar.setBackgroundColor(t.toolbarBg);
            abcBtn.setTextColor(t.text);
            abcBtn.setBackground(roundBg(t.drawerCard, t.drawerBorder, dp(ctx, 1), dpf(ctx, 14)));
            bsBtn.setTextColor(customBs ? bs.ink : t.bsInk);
            bsBtn.setBackground(roundBg(customBs ? bs.mid : t.bsMid, 0, 0, dpf(ctx, 14)));

            toneBar.removeAllViews();
            for (EmojiData.SkinTone st : EmojiData.SKIN_TONES) {
                boolean sel = st.code.equals(prefs.getSkinTone());
                View dot = new View(ctx);
                GradientDrawable d = new GradientDrawable();
                d.setShape(GradientDrawable.OVAL);
                d.setColor(st.hex);
                d.setStroke(dp(ctx, sel ? 2f : 1f), sel ? t.accent : 0x33000000);
                dot.setBackground(d);
                dot.setOnClickListener(v -> { prefs.setSkinTone(st.code); refresh(); });
                int sz = dp(ctx, sel ? 17 : 14);
                LayoutParams lp = new LayoutParams(sz, sz);
                lp.setMarginStart(dp(ctx, 4));
                toneBar.addView(dot, lp);
            }

            tabRow.removeAllViews();
            for (EmojiData.Category c : EmojiData.CATEGORIES) {
                boolean sel = c.id.equals(activeCat);
                TextView tab = new TextView(ctx);
                tab.setText(c.icon); tab.setTextSize(17f); tab.setGravity(Gravity.CENTER);
                tab.setAlpha(sel ? 1f : 0.58f);
                if (sel) tab.setBackground(roundBg(t.accentSoft, 0, 0, dpf(ctx, 8)));
                tab.setPadding(dp(ctx, 7), dp(ctx, 4), dp(ctx, 7), dp(ctx, 4));
                tab.setOnClickListener(v -> { activeCat = c.id; refresh(); });
                LayoutParams lp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
                lp.setMarginEnd(dp(ctx, 2));
                tabRow.addView(tab, lp);
            }

            EmojiData.Category cat = EmojiData.CATEGORIES.get(1);
            for (EmojiData.Category c : EmojiData.CATEGORIES) if (c.id.equals(activeCat)) { cat = c; break; }
            catLabel.setText(cat.title.toUpperCase());
            catLabel.setTextColor(t.muted);

            List<String> items = "recent".equals(cat.id) ? prefs.getRecentEmojis() : cat.items;
            gridWrap.removeAllViews();
            int cols = 8;
            for (int i = 0; i < items.size(); i += cols) {
                LinearLayout row = new LinearLayout(ctx);
                row.setOrientation(HORIZONTAL);
                for (int c = 0; c < cols; c++) {
                    TextView cell = new TextView(ctx);
                    cell.setGravity(Gravity.CENTER); cell.setTextSize(23f);
                    cell.setLayoutParams(new LayoutParams(0, dp(ctx, 39), 1f));
                    int idx = i + c;
                    if (idx < items.size()) {
                        String raw = items.get(idx);
                        String disp = EmojiData.applyTone(raw, prefs.getSkinTone());
                        cell.setText(disp);
                        cell.setOnClickListener(v -> { prefs.recordRecentEmoji(raw); onEmoji.accept(disp); });
                    }
                    row.addView(cell);
                }
                gridWrap.addView(row);
            }
        }
    }

    // -------------------------------------------------------------
    // 4. Themes & Feel Drawer (10 themes + 6 BS accents)
    // -------------------------------------------------------------
    public static class ThemesDrawerView extends LinearLayout {
        private final Prefs prefs;
        private final Runnable onChanged;
        private final TextView backBtn, titleTv, badgeTv;
        private final LinearLayout body;
        public Runnable onOpenLanguages;

        public ThemesDrawerView(Context ctx, Prefs prefs, Runnable onChanged, Runnable onClose) {
            super(ctx);
            this.prefs = prefs;
            this.onChanged = onChanged;
            setOrientation(VERTICAL);
            setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, dp(ctx, 256)));

            LinearLayout header = new LinearLayout(ctx);
            header.setOrientation(HORIZONTAL); header.setGravity(Gravity.CENTER_VERTICAL);
            header.setPadding(dp(ctx, 10), dp(ctx, 8), dp(ctx, 10), dp(ctx, 8));

            backBtn = new TextView(ctx);
            backBtn.setText("← Keys"); backBtn.setTextSize(12.5f); backBtn.setTypeface(Typeface.DEFAULT_BOLD);
            backBtn.setPadding(dp(ctx, 10), dp(ctx, 5), dp(ctx, 10), dp(ctx, 5));
            backBtn.setOnClickListener(v -> onClose.run());

            titleTv = new TextView(ctx);
            titleTv.setText("Themes & Feel"); titleTv.setTextSize(13.5f); titleTv.setTypeface(Typeface.DEFAULT_BOLD);
            titleTv.setPadding(dp(ctx, 10), 0, 0, 0);

            badgeTv = new TextView(ctx);
            badgeTv.setTextSize(11.5f); badgeTv.setTypeface(Typeface.DEFAULT_BOLD);
            badgeTv.setPadding(dp(ctx, 9), dp(ctx, 4), dp(ctx, 9), dp(ctx, 4));
            badgeTv.setOnClickListener(v -> { if (onOpenLanguages != null) onOpenLanguages.run(); });

            header.addView(backBtn);
            header.addView(titleTv, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
            header.addView(badgeTv);
            addView(header);

            ScrollView scroll = new ScrollView(ctx);
            body = new LinearLayout(ctx);
            body.setOrientation(VERTICAL);
            body.setPadding(dp(ctx, 10), dp(ctx, 4), dp(ctx, 10), dp(ctx, 12));
            scroll.addView(body);
            addView(scroll, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
            refresh();
        }

        public void refresh() {
            Context ctx = getContext();
            TypewriterTheme t = prefs.getTheme();
            setBackgroundColor(t.drawerBg);
            backBtn.setTextColor(t.text);
            backBtn.setBackground(roundBg(t.drawerCard, t.drawerBorder, dp(ctx, 1), dpf(ctx, 8)));
            titleTv.setTextColor(t.text);
            badgeTv.setText("🌐 " + KeyboardLayouts.byCode(prefs.getActiveLang()).shortCode); badgeTv.setTextColor(t.accentInk);
            badgeTv.setBackground(roundBg(t.accentSoft, 0, 0, dpf(ctx, 12)));

            body.removeAllViews();
            TextView h1 = new TextView(ctx);
            h1.setText("COLOR THEMES (10)"); h1.setTextSize(11f); h1.setTypeface(Typeface.DEFAULT_BOLD);
            h1.setTextColor(t.muted); h1.setPadding(dp(ctx, 2), 0, 0, dp(ctx, 6));
            body.addView(h1);

            for (int i = 0; i < TypewriterTheme.ALL.size(); i += 2) {
                LinearLayout row = new LinearLayout(ctx);
                row.setOrientation(HORIZONTAL);
                for (int col = 0; col < 2; col++) {
                    if (i + col >= TypewriterTheme.ALL.size()) break;
                    TypewriterTheme th = TypewriterTheme.ALL.get(i + col);
                    boolean sel = th.id.equals(prefs.getThemeId());
                    LinearLayout card = new LinearLayout(ctx);
                    card.setOrientation(HORIZONTAL); card.setGravity(Gravity.CENTER_VERTICAL);
                    card.setBackground(roundBg(t.drawerCard, sel ? t.accent : t.drawerBorder, dp(ctx, sel ? 2 : 1), dpf(ctx, 11)));
                    card.setPadding(dp(ctx, 8), dp(ctx, 7), dp(ctx, 8), dp(ctx, 7));
                    card.setOnClickListener(v -> {
                        prefs.setThemeId(th.id);
                        prefs.setBsAccentId("classic");
                        onChanged.run();
                        refresh();
                    });

                    LinearLayout prev = new LinearLayout(ctx);
                    prev.setOrientation(HORIZONTAL); prev.setGravity(Gravity.CENTER);
                    prev.setBackground(roundBg(th.deckBottom, 0x33000000, dp(ctx, 1), dpf(ctx, 7)));
                    prev.setPadding(dp(ctx, 4), dp(ctx, 4), dp(ctx, 4), dp(ctx, 4));
                    TextView mk = new TextView(ctx);
                    mk.setText("A"); mk.setTextSize(9f); mk.setGravity(Gravity.CENTER);
                    mk.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD)); mk.setTextColor(th.keyInk);
                    GradientDrawable md = new GradientDrawable();
                    md.setShape(GradientDrawable.OVAL); md.setColor(th.capCenter); md.setStroke(dp(ctx, 1.5f), th.rimMid);
                    mk.setBackground(md);
                    View mbs = new View(ctx);
                    mbs.setBackground(roundBg(th.bsMid, 0, 0, dpf(ctx, 4)));
                    prev.addView(mk, new LayoutParams(dp(ctx, 15), dp(ctx, 15)));
                    LayoutParams mbLp = new LayoutParams(dp(ctx, 10), dp(ctx, 8));
                    mbLp.setMarginStart(dp(ctx, 3));
                    prev.addView(mbs, mbLp);

                    LinearLayout tc = new LinearLayout(ctx);
                    tc.setOrientation(VERTICAL);
                    TextView nm = new TextView(ctx);
                    nm.setText(th.name); nm.setTextSize(11.5f); nm.setTypeface(Typeface.DEFAULT_BOLD);
                    nm.setMaxLines(1); nm.setTextColor(t.text);
                    TextView tg = new TextView(ctx);
                    tg.setText(th.tag); tg.setTextSize(10f); tg.setMaxLines(1); tg.setTextColor(t.muted);
                    tc.addView(nm); tc.addView(tg);

                    card.addView(prev);
                    LayoutParams tcLp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
                    tcLp.setMarginStart(dp(ctx, 7));
                    card.addView(tc, tcLp);

                    LayoutParams cLp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
                    if (col == 0) cLp.setMarginEnd(dp(ctx, 3)); else cLp.setMarginStart(dp(ctx, 3));
                    row.addView(card, cLp);
                }
                LayoutParams rLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                rLp.bottomMargin = dp(ctx, 6);
                body.addView(row, rLp);
            }

            TextView h2 = new TextView(ctx);
            h2.setText("BACKSPACE KEY COLOR"); h2.setTextSize(11f); h2.setTypeface(Typeface.DEFAULT_BOLD);
            h2.setTextColor(t.muted); h2.setPadding(dp(ctx, 2), dp(ctx, 6), 0, dp(ctx, 6));
            body.addView(h2);

            LinearLayout bsRow = new LinearLayout(ctx);
            bsRow.setOrientation(HORIZONTAL);
            for (TypewriterTheme.BackspaceAccent a : TypewriterTheme.BS_ACCENTS) {
                boolean active = a.id.equals(prefs.getBsAccentId());
                View dot = new View(ctx);
                GradientDrawable d = new GradientDrawable();
                d.setShape(GradientDrawable.OVAL); d.setColor(a.mid);
                d.setStroke(dp(ctx, active ? 2.5f : 1f), active ? t.text : 0x55FFFFFF);
                dot.setBackground(d);
                dot.setOnClickListener(v -> { prefs.setBsAccentId(a.id); onChanged.run(); refresh(); });
                int sz = dp(ctx, active ? 28 : 25);
                LayoutParams lp = new LayoutParams(sz, sz);
                lp.setMarginEnd(dp(ctx, 9));
                bsRow.addView(dot, lp);
            }
            body.addView(bsRow);

            TextView h3 = new TextView(ctx);
            h3.setText("SOUND & MECHANICAL FX"); h3.setTextSize(11f); h3.setTypeface(Typeface.DEFAULT_BOLD);
            h3.setTextColor(t.muted); h3.setPadding(dp(ctx, 2), dp(ctx, 10), 0, dp(ctx, 6));
            body.addView(h3);

            LinearLayout fxRow = new LinearLayout(ctx);
            fxRow.setOrientation(HORIZONTAL);
            String[] labels = {"Sound", "Levers", "Pop-up", "Caps"};
            boolean[] vals = {prefs.isSoundEnabled(), prefs.isLeversEnabled(), prefs.isPopupEnabled(), prefs.isAlwaysUppercase()};
            Runnable[] acts = {
                () -> prefs.setSoundEnabled(!prefs.isSoundEnabled()),
                () -> prefs.setLeversEnabled(!prefs.isLeversEnabled()),
                () -> prefs.setPopupEnabled(!prefs.isPopupEnabled()),
                () -> prefs.setAlwaysUppercase(!prefs.isAlwaysUppercase())
            };
            for (int i = 0; i < 4; i++) {
                final Runnable act = acts[i];
                boolean on = vals[i];
                TextView pill = new TextView(ctx);
                pill.setText(labels[i] + ": " + (on ? "ON" : "OFF"));
                pill.setTextSize(11f); pill.setTypeface(Typeface.DEFAULT_BOLD); pill.setGravity(Gravity.CENTER);
                pill.setTextColor(on ? Color.WHITE : t.muted);
                pill.setBackground(roundBg(on ? t.accent : t.drawerCard, t.drawerBorder, dp(ctx, 1), dpf(ctx, 14)));
                pill.setPadding(dp(ctx, 4), dp(ctx, 6), dp(ctx, 4), dp(ctx, 6));
                pill.setOnClickListener(v -> { act.run(); onChanged.run(); refresh(); });
                LayoutParams lp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
                if (i < 3) lp.setMarginEnd(dp(ctx, 4));
                fxRow.addView(pill, lp);
            }
            body.addView(fxRow);

            LinearLayout typingRow = new LinearLayout(ctx);
            typingRow.setOrientation(HORIZONTAL);
            String[] tLabels = {"Auto-Correct", "Hold Key Hints"};
            boolean[] tVals = {prefs.isAutoCorrectEnabled(), prefs.isKeyHintsEnabled()};
            Runnable[] tActs = {
                () -> prefs.setAutoCorrectEnabled(!prefs.isAutoCorrectEnabled()),
                () -> prefs.setKeyHintsEnabled(!prefs.isKeyHintsEnabled())
            };
            for (int i = 0; i < 2; i++) {
                final Runnable act = tActs[i];
                boolean on = tVals[i];
                TextView pill = new TextView(ctx);
                pill.setText(tLabels[i] + ": " + (on ? "ON" : "OFF"));
                pill.setTextSize(11f); pill.setTypeface(Typeface.DEFAULT_BOLD); pill.setGravity(Gravity.CENTER);
                pill.setTextColor(on ? Color.WHITE : t.muted);
                pill.setBackground(roundBg(on ? t.accent : t.drawerCard, t.drawerBorder, dp(ctx, 1), dpf(ctx, 14)));
                pill.setPadding(dp(ctx, 6), dp(ctx, 6), dp(ctx, 6), dp(ctx, 6));
                pill.setOnClickListener(v -> { act.run(); onChanged.run(); refresh(); });
                LayoutParams lp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
                if (i == 0) lp.setMarginEnd(dp(ctx, 5));
                typingRow.addView(pill, lp);
            }
            LayoutParams trLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            trLp.topMargin = dp(ctx, 6);
            body.addView(typingRow, trLp);
        }
    }

    // -------------------------------------------------------------
    // 5. Ghost Kaomoji & Stamps Drawer
    // -------------------------------------------------------------
    public static class GhostDrawerView extends LinearLayout {
        private final Prefs prefs;
        private final StringCallback onInsert;
        private final TextView backBtn, titleTv, bellBtn;
        private final LinearLayout body;

        public GhostDrawerView(Context ctx, Prefs prefs, StringCallback onInsert, Runnable onBell, Runnable onClose) {
            super(ctx);
            this.prefs = prefs;
            this.onInsert = onInsert;
            setOrientation(VERTICAL);
            setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, dp(ctx, 256)));

            LinearLayout header = new LinearLayout(ctx);
            header.setOrientation(HORIZONTAL); header.setGravity(Gravity.CENTER_VERTICAL);
            header.setPadding(dp(ctx, 10), dp(ctx, 8), dp(ctx, 10), dp(ctx, 8));

            backBtn = new TextView(ctx);
            backBtn.setText("← Keys"); backBtn.setTextSize(12.5f); backBtn.setTypeface(Typeface.DEFAULT_BOLD);
            backBtn.setPadding(dp(ctx, 10), dp(ctx, 5), dp(ctx, 10), dp(ctx, 5));
            backBtn.setOnClickListener(v -> onClose.run());

            titleTv = new TextView(ctx);
            titleTv.setText("Ghost Kaomoji & FX"); titleTv.setTextSize(13.5f); titleTv.setTypeface(Typeface.DEFAULT_BOLD);
            titleTv.setPadding(dp(ctx, 10), 0, 0, 0);

            bellBtn = new TextView(ctx);
            bellBtn.setText("🔔 Ding!"); bellBtn.setTextSize(12f); bellBtn.setTypeface(Typeface.DEFAULT_BOLD);
            bellBtn.setPadding(dp(ctx, 10), dp(ctx, 5), dp(ctx, 10), dp(ctx, 5));
            bellBtn.setOnClickListener(v -> onBell.run());

            header.addView(backBtn);
            header.addView(titleTv, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
            header.addView(bellBtn);
            addView(header);

            ScrollView scroll = new ScrollView(ctx);
            body = new LinearLayout(ctx);
            body.setOrientation(VERTICAL);
            body.setPadding(dp(ctx, 10), dp(ctx, 4), dp(ctx, 10), dp(ctx, 12));
            scroll.addView(body);
            addView(scroll, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
            refresh();
        }

        public void refresh() {
            Context ctx = getContext();
            TypewriterTheme t = prefs.getTheme();
            setBackgroundColor(t.drawerBg);
            backBtn.setTextColor(t.text);
            backBtn.setBackground(roundBg(t.drawerCard, t.drawerBorder, dp(ctx, 1), dpf(ctx, 8)));
            titleTv.setTextColor(t.text);
            bellBtn.setTextColor(t.accentInk);
            bellBtn.setBackground(roundBg(t.drawerCard, t.drawerBorder, dp(ctx, 1), dpf(ctx, 8)));

            body.removeAllViews();
            TextView h1 = new TextView(ctx);
            h1.setText("CUTE & SPOOKY KAOMOJI"); h1.setTextSize(11f); h1.setTypeface(Typeface.DEFAULT_BOLD);
            h1.setTextColor(t.muted); h1.setPadding(dp(ctx, 2), 0, 0, dp(ctx, 6));
            body.addView(h1);

            for (int i = 0; i < EmojiData.KAOMOJIS.size(); i += 3) {
                LinearLayout row = new LinearLayout(ctx);
                row.setOrientation(HORIZONTAL);
                for (int c = 0; c < 3 && i + c < EmojiData.KAOMOJIS.size(); c++) {
                    String k = EmojiData.KAOMOJIS.get(i + c);
                    TextView b = new TextView(ctx);
                    b.setText(k); b.setTextSize(11.5f); b.setMaxLines(1); b.setGravity(Gravity.CENTER);
                    b.setTextColor(t.text);
                    b.setBackground(roundBg(t.drawerCard, t.drawerBorder, dp(ctx, 1), dpf(ctx, 9)));
                    b.setPadding(dp(ctx, 4), dp(ctx, 9), dp(ctx, 4), dp(ctx, 9));
                    b.setOnClickListener(v -> onInsert.accept(k + " "));
                    LayoutParams lp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
                    if (c < 2) lp.setMarginEnd(dp(ctx, 5));
                    row.addView(b, lp);
                }
                LayoutParams rLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                rLp.bottomMargin = dp(ctx, 5);
                body.addView(row, rLp);
            }

            TextView h2 = new TextView(ctx);
            h2.setText("VINTAGE TEXT STAMPS"); h2.setTextSize(11f); h2.setTypeface(Typeface.DEFAULT_BOLD);
            h2.setTextColor(t.muted); h2.setPadding(dp(ctx, 2), dp(ctx, 6), 0, dp(ctx, 6));
            body.addView(h2);

            for (int i = 0; i < EmojiData.STAMPS.size(); i += 2) {
                LinearLayout row = new LinearLayout(ctx);
                row.setOrientation(HORIZONTAL);
                for (int c = 0; c < 2 && i + c < EmojiData.STAMPS.size(); c++) {
                    String s = EmojiData.STAMPS.get(i + c);
                    TextView b = new TextView(ctx);
                    b.setText(s); b.setTextSize(11.5f); b.setMaxLines(1); b.setGravity(Gravity.CENTER);
                    b.setTypeface(Typeface.create(Typeface.SERIF, Typeface.NORMAL));
                    b.setTextColor(t.text);
                    b.setBackground(roundBg(t.drawerCard, t.drawerBorder, dp(ctx, 1), dpf(ctx, 9)));
                    b.setPadding(dp(ctx, 6), dp(ctx, 8), dp(ctx, 6), dp(ctx, 8));
                    b.setOnClickListener(v -> onInsert.accept(s));
                    LayoutParams lp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
                    if (c == 0) lp.setMarginEnd(dp(ctx, 5));
                    row.addView(b, lp);
                }
                LayoutParams rLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                rLp.bottomMargin = dp(ctx, 5);
                body.addView(row, rLp);
            }
        }
    }

    // -------------------------------------------------------------
    // 6. Universal Language Picker Drawer (18 Keyboard Layouts!)
    // -------------------------------------------------------------
    public static class LanguageDrawerView extends LinearLayout {
        private final Prefs prefs;
        private final Runnable onLangSelected;
        private final TextView backBtn, titleTv, hintTv;
        private final LinearLayout body;

        public LanguageDrawerView(Context ctx, Prefs prefs, Runnable onLangSelected, Runnable onClose) {
            super(ctx);
            this.prefs = prefs;
            this.onLangSelected = onLangSelected;
            setOrientation(VERTICAL);
            setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, dp(ctx, 256)));

            LinearLayout header = new LinearLayout(ctx);
            header.setOrientation(HORIZONTAL); header.setGravity(Gravity.CENTER_VERTICAL);
            header.setPadding(dp(ctx, 10), dp(ctx, 8), dp(ctx, 10), dp(ctx, 6));

            backBtn = new TextView(ctx);
            backBtn.setText("← Keys"); backBtn.setTextSize(12.5f); backBtn.setTypeface(Typeface.DEFAULT_BOLD);
            backBtn.setPadding(dp(ctx, 10), dp(ctx, 5), dp(ctx, 10), dp(ctx, 5));
            backBtn.setOnClickListener(v -> onClose.run());

            titleTv = new TextView(ctx);
            titleTv.setText("Languages (18)"); titleTv.setTextSize(13.5f); titleTv.setTypeface(Typeface.DEFAULT_BOLD);
            titleTv.setPadding(dp(ctx, 10), 0, 0, 0);

            hintTv = new TextView(ctx);
            hintTv.setText("Swipe Spacebar ⇄"); hintTv.setTextSize(11f);

            header.addView(backBtn);
            header.addView(titleTv, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
            header.addView(hintTv);
            addView(header);

            ScrollView scroll = new ScrollView(ctx);
            body = new LinearLayout(ctx);
            body.setOrientation(VERTICAL);
            body.setPadding(dp(ctx, 10), dp(ctx, 4), dp(ctx, 10), dp(ctx, 12));
            scroll.addView(body);
            addView(scroll, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
            refresh();
        }

        public void refresh() {
            Context ctx = getContext();
            TypewriterTheme t = prefs.getTheme();
            setBackgroundColor(t.drawerBg);
            backBtn.setTextColor(t.text);
            backBtn.setBackground(roundBg(t.drawerCard, t.drawerBorder, dp(ctx, 1), dpf(ctx, 8)));
            titleTv.setTextColor(t.text);
            hintTv.setTextColor(t.muted);

            body.removeAllViews();
            String active = prefs.getActiveLang();
            List<String> enabled = prefs.getEnabledLangs();

            for (int i = 0; i < KeyboardLayouts.ALL.size(); i += 2) {
                LinearLayout row = new LinearLayout(ctx);
                row.setOrientation(HORIZONTAL);
                for (int c = 0; c < 2 && i + c < KeyboardLayouts.ALL.size(); c++) {
                    KeyboardLayouts.Layout l = KeyboardLayouts.ALL.get(i + c);
                    boolean isAct = l.code.equals(active);
                    boolean isEn = enabled.contains(l.code);

                    LinearLayout card = new LinearLayout(ctx);
                    card.setOrientation(HORIZONTAL); card.setGravity(Gravity.CENTER_VERTICAL);
                    card.setBackground(roundBg(isAct ? t.accentSoft : t.drawerCard, isAct ? t.accent : t.drawerBorder, dp(ctx, isAct ? 2 : 1), dpf(ctx, 10)));
                    card.setPadding(dp(ctx, 8), dp(ctx, 7), dp(ctx, 6), dp(ctx, 7));
                    card.setOnClickListener(v -> {
                        prefs.setActiveLang(l.code);
                        onLangSelected.run();
                    });

                    LinearLayout info = new LinearLayout(ctx);
                    info.setOrientation(VERTICAL);
                    TextView n1 = new TextView(ctx);
                    n1.setText(l.nativeName); n1.setTextSize(12.5f); n1.setTypeface(Typeface.DEFAULT_BOLD);
                    n1.setTextColor(isAct ? t.accentInk : t.text); n1.setMaxLines(1);
                    TextView n2 = new TextView(ctx);
                    n2.setText(l.name + (l.isRtl ? " · RTL" : "")); n2.setTextSize(10.5f);
                    n2.setTextColor(t.muted); n2.setMaxLines(1);
                    info.addView(n1); info.addView(n2);

                    TextView pinToggle = new TextView(ctx);
                    pinToggle.setText(isEn ? "✓" : "+");
                    pinToggle.setTextSize(12f); pinToggle.setTypeface(Typeface.DEFAULT_BOLD);
                    pinToggle.setGravity(Gravity.CENTER);
                    pinToggle.setTextColor(isEn ? Color.WHITE : t.muted);
                    pinToggle.setBackground(roundBg(isEn ? t.accent : 0x18000000, 0, 0, dpf(ctx, 12)));
                    pinToggle.setOnClickListener(v -> {
                        prefs.toggleEnabledLang(l.code);
                        refresh();
                    });

                    card.addView(info, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
                    card.addView(pinToggle, new LayoutParams(dp(ctx, 22), dp(ctx, 22)));

                    LayoutParams cLp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
                    if (c == 0) cLp.setMarginEnd(dp(ctx, 3)); else cLp.setMarginStart(dp(ctx, 3));
                    row.addView(card, cLp);
                }
                LayoutParams rLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                rLp.bottomMargin = dp(ctx, 5);
                body.addView(row, rLp);
            }
        }
    }
}
