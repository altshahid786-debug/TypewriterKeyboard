package com.typewriter.keyboard;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.LruCache;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class KeyboardDrawers {
    public interface StringCallback { void accept(String s); }
    public interface StringSupplier { String get(); }
    public interface GifCallback { void accept(GifEngine.GifEntry entry); }

    private static int dp(Context c, float v) { return (int) (v * c.getResources().getDisplayMetrics().density); }
    private static float dpf(Context c, float v) { return v * c.getResources().getDisplayMetrics().density; }
    private static boolean isLand(Context c) {
        return c.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
    }

    static int drawerHeightPx(Context ctx, Prefs prefs) {
        return TypewriterKeyView.recommendedHeightPx(ctx, prefs, false);
    }

    static void syncDrawerHeight(View v, Prefs prefs) {
        int target = drawerHeightPx(v.getContext(), prefs);
        android.view.ViewGroup.LayoutParams lp = v.getLayoutParams();
        if (lp == null) {
            v.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, target));
        } else if (lp.height != target) {
            lp.height = target;
            v.setLayoutParams(lp);
        }
    }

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
                statusTv.setText(online ? "Online translation · 36 languages" : "Offline phrase & word engine · 36 languages online");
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
        private final LinearLayout filterBar, listWrap;
        private String activeCat = "all";
        private static final String[][] CATS = {
            {"all", "All"},
            {"pinned", "Pinned"},
            {"link", "Links"},
            {"email", "Email"},
            {"phone", "Phone"},
            {"code", "Code"},
            {"note", "Notes"}
        };

        public ClipboardDrawerView(Context ctx, Prefs prefs, StringCallback onInsert, Runnable onSaveCurrent, Runnable onClose) {
            super(ctx);
            this.prefs = prefs;
            this.onInsert = onInsert;
            setOrientation(VERTICAL);
            setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, drawerHeightPx(ctx, prefs)));

            LinearLayout header = new LinearLayout(ctx);
            header.setOrientation(HORIZONTAL);
            header.setGravity(Gravity.CENTER_VERTICAL);
            header.setPadding(dp(ctx, 10), dp(ctx, 7), dp(ctx, 10), dp(ctx, 6));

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

            HorizontalScrollView catScroll = new HorizontalScrollView(ctx);
            catScroll.setHorizontalScrollBarEnabled(false);
            filterBar = new LinearLayout(ctx);
            filterBar.setOrientation(HORIZONTAL);
            filterBar.setPadding(dp(ctx, 10), dp(ctx, 2), dp(ctx, 10), dp(ctx, 6));
            catScroll.addView(filterBar);
            addView(catScroll);

            ScrollView scroll = new ScrollView(ctx);
            listWrap = new LinearLayout(ctx);
            listWrap.setOrientation(VERTICAL);
            listWrap.setPadding(dp(ctx, 10), dp(ctx, 2), dp(ctx, 10), dp(ctx, 10));
            scroll.addView(listWrap);
            addView(scroll, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
            refresh();
        }

        private static String catBadge(String cat) {
            switch (cat) {
                case "link": return "LINK";
                case "email": return "MAIL";
                case "phone": return "TEL";
                case "code": return "CODE";
                default: return null;
            }
        }

        public void refresh() {
            syncDrawerHeight(this, prefs);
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

            // Category filter pills
            filterBar.removeAllViews();
            for (String[] c : CATS) {
                boolean active = c[0].equals(activeCat);
                TextView pill = new TextView(ctx);
                pill.setText(c[1]);
                pill.setTextSize(11f);
                pill.setTypeface(active ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
                pill.setTextColor(active ? t.accentInk : t.muted);
                pill.setBackground(roundBg(active ? t.accentSoft : t.drawerCard, active ? t.accent : t.drawerBorder, dp(ctx, 1), dpf(ctx, 14)));
                pill.setPadding(dp(ctx, 10), dp(ctx, 4), dp(ctx, 10), dp(ctx, 4));
                pill.setOnClickListener(v -> {
                    activeCat = c[0];
                    refresh();
                });
                LayoutParams pLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
                pLp.setMarginEnd(dp(ctx, 6));
                filterBar.addView(pill, pLp);
            }

            listWrap.removeAllViews();
            List<Prefs.ClipItem> allClips = prefs.getClips();
            Collections.sort(allClips, (a, b) -> a.pinned != b.pinned ? (a.pinned ? -1 : 1) : Long.compare(b.timestamp, a.timestamp));
            List<Prefs.ClipItem> clips = new ArrayList<>();
            for (Prefs.ClipItem item : allClips) {
                if ("all".equals(activeCat)) clips.add(item);
                else if ("pinned".equals(activeCat)) { if (item.pinned) clips.add(item); }
                else if (activeCat.equals(Prefs.classifyClip(item.text))) clips.add(item);
            }

            if (clips.isEmpty()) {
                TextView empty = new TextView(ctx);
                empty.setText("all".equals(activeCat)
                    ? "Copy text in any app to save it here (OTP & sensitive clips skipped)."
                    : "No clips in this category yet.");
                empty.setTextSize(12f); empty.setGravity(Gravity.CENTER); empty.setTextColor(t.muted);
                empty.setPadding(dp(ctx, 16), dp(ctx, 30), dp(ctx, 16), dp(ctx, 30));
                listWrap.addView(empty);
                return;
            }
            for (Prefs.ClipItem item : clips) {
                LinearLayout row = new LinearLayout(ctx);
                row.setOrientation(HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setBackground(roundBg(t.drawerCard, t.drawerBorder, dp(ctx, 1), dpf(ctx, 11)));
                row.setPadding(dp(ctx, 10), dp(ctx, 7), dp(ctx, 6), dp(ctx, 7));

                LinearLayout col = new LinearLayout(ctx);
                col.setOrientation(VERTICAL);
                col.setOnClickListener(v -> onInsert.accept(item.text));

                String badge = catBadge(Prefs.classifyClip(item.text));
                if (badge != null) {
                    TextView bTv = new TextView(ctx);
                    bTv.setText(badge);
                    bTv.setTextSize(9.5f);
                    bTv.setTypeface(Typeface.DEFAULT_BOLD);
                    bTv.setTextColor(t.accentInk);
                    bTv.setBackground(roundBg(t.accentSoft, 0, 0, dpf(ctx, 6)));
                    bTv.setPadding(dp(ctx, 5), dp(ctx, 1), dp(ctx, 5), dp(ctx, 1));
                    LayoutParams bLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
                    bLp.bottomMargin = dp(ctx, 2);
                    col.addView(bTv, bLp);
                }

                TextView txt = new TextView(ctx);
                txt.setText(item.text); txt.setTextSize(12.5f); txt.setMaxLines(2); txt.setTextColor(t.text);
                txt.setEllipsize(TextUtils.TruncateAt.END);
                col.addView(txt);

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

                row.addView(col, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
                row.addView(pin);
                row.addView(del);
                LayoutParams rLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                rLp.bottomMargin = dp(ctx, 6);
                listWrap.addView(row, rLp);
            }
        }
    }

    // -------------------------------------------------------------
    // 3. iOS-Style Emoji Picker Drawer (1,064 unique emojis + Mood Filters)
    // -------------------------------------------------------------
    public static class EmojiDrawerView extends LinearLayout {
        private final Prefs prefs;
        private final StringCallback onEmoji;
        private String activeCat = "smileys";
        private String activeFilter = null;
        private final TextView catLabel, gifJumpBtn, abcBtn, bsBtn;
        private final LinearLayout toneBar, filterRow, gridWrap, tabRow, bottomBar;
        public Runnable onOpenGif;

        public EmojiDrawerView(Context ctx, Prefs prefs, StringCallback onEmoji, Runnable onBackspace, Runnable onClose) {
            super(ctx);
            this.prefs = prefs;
            this.onEmoji = onEmoji;
            setOrientation(VERTICAL);
            setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, drawerHeightPx(ctx, prefs)));

            LinearLayout top = new LinearLayout(ctx);
            top.setOrientation(HORIZONTAL); top.setGravity(Gravity.CENTER_VERTICAL);
            top.setPadding(dp(ctx, 10), dp(ctx, 5), dp(ctx, 8), dp(ctx, 3));
            catLabel = new TextView(ctx);
            catLabel.setTextSize(10.5f); catLabel.setTypeface(Typeface.DEFAULT_BOLD);
            catLabel.setSingleLine(true); catLabel.setEllipsize(TextUtils.TruncateAt.END);

            gifJumpBtn = new TextView(ctx);
            gifJumpBtn.setText("GIF ▸"); gifJumpBtn.setTextSize(10.5f); gifJumpBtn.setTypeface(Typeface.DEFAULT_BOLD);
            gifJumpBtn.setPadding(dp(ctx, 7), dp(ctx, 2), dp(ctx, 7), dp(ctx, 2));
            gifJumpBtn.setOnClickListener(v -> { if (onOpenGif != null) onOpenGif.run(); });

            toneBar = new LinearLayout(ctx);
            toneBar.setOrientation(HORIZONTAL); toneBar.setGravity(Gravity.CENTER_VERTICAL);
            top.addView(catLabel, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
            LayoutParams gjLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            gjLp.setMarginEnd(dp(ctx, 4));
            top.addView(gifJumpBtn, gjLp);
            top.addView(toneBar);
            addView(top);

            HorizontalScrollView filterScroll = new HorizontalScrollView(ctx);
            filterScroll.setHorizontalScrollBarEnabled(false);
            filterRow = new LinearLayout(ctx);
            filterRow.setOrientation(HORIZONTAL);
            filterRow.setPadding(dp(ctx, 8), dp(ctx, 1), dp(ctx, 8), dp(ctx, 4));
            filterScroll.addView(filterRow);
            addView(filterScroll, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

            ScrollView scroll = new ScrollView(ctx);
            gridWrap = new LinearLayout(ctx);
            gridWrap.setOrientation(VERTICAL);
            gridWrap.setPadding(dp(ctx, 6), dp(ctx, 1), dp(ctx, 6), dp(ctx, 4));
            scroll.addView(gridWrap);
            addView(scroll, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));

            bottomBar = new LinearLayout(ctx);
            bottomBar.setOrientation(HORIZONTAL); bottomBar.setGravity(Gravity.CENTER_VERTICAL);
            bottomBar.setPadding(dp(ctx, 8), dp(ctx, 4), dp(ctx, 8), dp(ctx, 6));

            abcBtn = new TextView(ctx);
            abcBtn.setText("ABC"); abcBtn.setTextSize(12.5f);
            abcBtn.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
            abcBtn.setGravity(Gravity.CENTER);
            abcBtn.setPadding(dp(ctx, 11), dp(ctx, 5), dp(ctx, 11), dp(ctx, 5));
            abcBtn.setOnClickListener(v -> onClose.run());

            HorizontalScrollView tabScroll = new HorizontalScrollView(ctx);
            tabScroll.setHorizontalScrollBarEnabled(false);
            tabRow = new LinearLayout(ctx);
            tabRow.setOrientation(HORIZONTAL); tabRow.setGravity(Gravity.CENTER_VERTICAL);
            tabScroll.addView(tabRow);

            bsBtn = new TextView(ctx);
            bsBtn.setText("⌫"); bsBtn.setTextSize(15f); bsBtn.setGravity(Gravity.CENTER);
            bsBtn.setPadding(dp(ctx, 11), dp(ctx, 3), dp(ctx, 11), dp(ctx, 3));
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
            syncDrawerHeight(this, prefs);
            Context ctx = getContext();
            TypewriterTheme t = prefs.getTheme();
            TypewriterTheme.BackspaceAccent bs = prefs.getBsAccent();
            boolean customBs = !"classic".equals(prefs.getBsAccentId()) || "ivory".equals(t.id);
            setBackgroundColor(t.drawerBg);
            bottomBar.setBackgroundColor(t.toolbarBg);
            abcBtn.setTextColor(t.text);
            abcBtn.setBackground(roundBg(t.drawerCard, t.drawerBorder, dp(ctx, 1), dpf(ctx, 14)));
            gifJumpBtn.setTextColor(t.accentInk);
            gifJumpBtn.setBackground(roundBg(t.accentSoft, t.accent, dp(ctx, 1), dpf(ctx, 10)));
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
                int sz = dp(ctx, sel ? 16 : 13);
                LayoutParams lp = new LayoutParams(sz, sz);
                lp.setMarginStart(dp(ctx, 3));
                toneBar.addView(dot, lp);
            }

            filterRow.removeAllViews();
            addFilterPill(ctx, t, "All", activeFilter == null, () -> { activeFilter = null; refresh(); });
            for (Map.Entry<String, List<String>> e : EmojiData.QUICK_FILTERS.entrySet()) {
                final String key = e.getKey();
                addFilterPill(ctx, t, key, key.equals(activeFilter), () -> { activeFilter = key; refresh(); });
            }

            tabRow.removeAllViews();
            for (EmojiData.Category c : EmojiData.CATEGORIES) {
                boolean sel = (activeFilter == null) && c.id.equals(activeCat);
                TextView tab = new TextView(ctx);
                tab.setText(c.icon); tab.setTextSize(16.5f); tab.setGravity(Gravity.CENTER);
                tab.setAlpha(sel ? 1f : 0.56f);
                if (sel) tab.setBackground(roundBg(t.accentSoft, 0, 0, dpf(ctx, 8)));
                tab.setPadding(dp(ctx, 6), dp(ctx, 3), dp(ctx, 6), dp(ctx, 3));
                tab.setOnClickListener(v -> { activeFilter = null; activeCat = c.id; refresh(); });
                LayoutParams lp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
                lp.setMarginEnd(dp(ctx, 2));
                tabRow.addView(tab, lp);
            }

            List<String> items;
            if (activeFilter != null && EmojiData.QUICK_FILTERS.containsKey(activeFilter)) {
                items = EmojiData.QUICK_FILTERS.get(activeFilter);
                catLabel.setText(activeFilter.toUpperCase() + " · " + items.size());
            } else {
                EmojiData.Category cat = EmojiData.CATEGORIES.get(1);
                for (EmojiData.Category c : EmojiData.CATEGORIES) if (c.id.equals(activeCat)) { cat = c; break; }
                items = "recent".equals(cat.id) ? prefs.getRecentEmojis() : EmojiData.cleanItems(cat);
                catLabel.setText("recent".equals(cat.id) ? "RECENT" : cat.title.toUpperCase() + " · " + items.size());
            }
            catLabel.setTextColor(t.muted);

            gridWrap.removeAllViews();
            int cols = isLand(ctx) ? 10 : 8;
            int cellH = dp(ctx, isLand(ctx) ? 31 : 36);
            for (int i = 0; i < items.size(); i += cols) {
                LinearLayout row = new LinearLayout(ctx);
                row.setOrientation(HORIZONTAL);
                for (int c = 0; c < cols; c++) {
                    TextView cell = new TextView(ctx);
                    cell.setGravity(Gravity.CENTER); cell.setTextSize(isLand(ctx) ? 20f : 22f);
                    cell.setLayoutParams(new LayoutParams(0, cellH, 1f));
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

        private void addFilterPill(Context ctx, TypewriterTheme t, String label, boolean sel, Runnable onClick) {
            TextView pill = new TextView(ctx);
            pill.setText(label); pill.setTextSize(10.5f);
            if (sel) pill.setTypeface(Typeface.DEFAULT_BOLD);
            pill.setTextColor(sel ? Color.WHITE : t.text);
            pill.setBackground(roundBg(sel ? t.accent : t.drawerCard, sel ? t.accent : t.drawerBorder, dp(ctx, 1), dpf(ctx, 11)));
            pill.setPadding(dp(ctx, 9), dp(ctx, 3), dp(ctx, 9), dp(ctx, 3));
            pill.setOnClickListener(v -> onClick.run());
            LayoutParams lp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd(dp(ctx, 5));
            filterRow.addView(pill, lp);
        }
    }

    // -------------------------------------------------------------
    // 4. Themes & Feel Drawer (20 themes + 12 BS accents)
    // -------------------------------------------------------------
    public static class ThemesDrawerView extends LinearLayout {
        private final Prefs prefs;
        private final Runnable onChanged;
        private final TextView backBtn, titleTv, badgeTv;
        private final LinearLayout body;
        public Runnable onOpenLanguages;
        private Runnable previewSound;

        public void setPreviewSound(Runnable r) { this.previewSound = r; }

        public ThemesDrawerView(Context ctx, Prefs prefs, Runnable onChanged, Runnable onClose) {
            super(ctx);
            this.prefs = prefs;
            this.onChanged = onChanged;
            setOrientation(VERTICAL);
            setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, drawerHeightPx(ctx, prefs)));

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
            syncDrawerHeight(this, prefs);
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
            h1.setText("COLOR THEMES (" + TypewriterTheme.ALL.size() + " + Custom)"); h1.setTextSize(11f); h1.setTypeface(Typeface.DEFAULT_BOLD);
            h1.setTextColor(t.muted); h1.setPadding(dp(ctx, 2), 0, 0, dp(ctx, 6));
            body.addView(h1);

            // Include user's Custom Theme right at the top for instant 1-tap switching!
            {
                TypewriterTheme ct = TypewriterTheme.getCustom();
                boolean cSel = "custom".equals(prefs.getThemeId());
                LinearLayout cCard = new LinearLayout(ctx);
                cCard.setOrientation(HORIZONTAL); cCard.setGravity(Gravity.CENTER_VERTICAL);
                cCard.setBackground(roundBg(t.drawerCard, cSel ? t.accent : t.drawerBorder, dp(ctx, cSel ? 2 : 1), dpf(ctx, 11)));
                cCard.setPadding(dp(ctx, 9), dp(ctx, 7), dp(ctx, 9), dp(ctx, 7));
                cCard.setOnClickListener(v -> {
                    TypewriterTheme.syncCustom(prefs);
                    prefs.setThemeId("custom");
                    onChanged.run();
                    refresh();
                });
                LinearLayout cPrev = new LinearLayout(ctx);
                cPrev.setOrientation(HORIZONTAL); cPrev.setGravity(Gravity.CENTER);
                cPrev.setBackground(roundBg(ct.deckBottom, 0x33000000, dp(ctx, 1), dpf(ctx, 7)));
                cPrev.setPadding(dp(ctx, 4), dp(ctx, 4), dp(ctx, 4), dp(ctx, 4));
                TextView cmk = new TextView(ctx);
                cmk.setText("C"); cmk.setTextSize(9f); cmk.setGravity(Gravity.CENTER);
                cmk.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD)); cmk.setTextColor(ct.keyInk);
                GradientDrawable cmd = new GradientDrawable();
                cmd.setShape(GradientDrawable.OVAL); cmd.setColor(ct.capCenter); cmd.setStroke(dp(ctx, 1.5f), ct.rimMid);
                cmk.setBackground(cmd);
                View cmbs = new View(ctx);
                cmbs.setBackground(roundBg(ct.bsMid, 0, 0, dpf(ctx, 4)));
                cPrev.addView(cmk, new LayoutParams(dp(ctx, 15), dp(ctx, 15)));
                LayoutParams cmbLp = new LayoutParams(dp(ctx, 10), dp(ctx, 8));
                cmbLp.setMarginStart(dp(ctx, 3));
                cPrev.addView(cmbs, cmbLp);
                TextView cnm = new TextView(ctx);
                cnm.setText("★ " + ct.name + "  ·  Custom Theme");
                cnm.setTextSize(11.5f); cnm.setTypeface(Typeface.DEFAULT_BOLD); cnm.setTextColor(t.text);
                cCard.addView(cPrev);
                LayoutParams cnmLp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
                cnmLp.setMarginStart(dp(ctx, 8));
                cCard.addView(cnm, cnmLp);
                LayoutParams crLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                crLp.bottomMargin = dp(ctx, 6);
                body.addView(cCard, crLp);
            }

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
                        if (th.isDark) prefs.setDarkThemeId(th.id);
                        else prefs.setLightThemeId(th.id);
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
            h2.setText("BACKSPACE KEY COLOR · " + prefs.getBsAccent().label.toUpperCase());
            h2.setTextSize(11f); h2.setTypeface(Typeface.DEFAULT_BOLD);
            h2.setTextColor(t.muted); h2.setPadding(dp(ctx, 2), dp(ctx, 6), 0, dp(ctx, 6));
            body.addView(h2);

            LinearLayout bsWrap = new LinearLayout(ctx);
            bsWrap.setOrientation(VERTICAL);
            for (int rStart = 0; rStart < TypewriterTheme.BS_ACCENTS.size(); rStart += 6) {
                LinearLayout bsRow = new LinearLayout(ctx);
                bsRow.setOrientation(HORIZONTAL);
                bsRow.setGravity(Gravity.CENTER_VERTICAL);
                for (int c = 0; c < 6 && rStart + c < TypewriterTheme.BS_ACCENTS.size(); c++) {
                    TypewriterTheme.BackspaceAccent a = TypewriterTheme.BS_ACCENTS.get(rStart + c);
                    boolean active = a.id.equals(prefs.getBsAccentId());
                    View dot = new View(ctx);
                    GradientDrawable d = new GradientDrawable();
                    d.setShape(GradientDrawable.OVAL); d.setColor(a.mid);
                    d.setStroke(dp(ctx, active ? 2.5f : 1f), active ? t.text : 0x55FFFFFF);
                    dot.setBackground(d);
                    dot.setOnClickListener(v -> { prefs.setBsAccentId(a.id); onChanged.run(); refresh(); });
                    int sz = dp(ctx, active ? 29 : 25);
                    LayoutParams lp = new LayoutParams(sz, sz);
                    lp.setMarginEnd(dp(ctx, 12));
                    bsRow.addView(dot, lp);
                }
                LayoutParams brLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                brLp.bottomMargin = dp(ctx, 8);
                bsWrap.addView(bsRow, brLp);
            }
            body.addView(bsWrap);

            TextView h3 = new TextView(ctx);
            h3.setText("SOUND & MECHANICAL FX"); h3.setTextSize(11f); h3.setTypeface(Typeface.DEFAULT_BOLD);
            h3.setTextColor(t.muted); h3.setPadding(dp(ctx, 2), dp(ctx, 10), 0, dp(ctx, 6));
            body.addView(h3);

            LinearLayout fxRow = new LinearLayout(ctx);
            fxRow.setOrientation(HORIZONTAL);
            String[] labels = {"Sound", "Haptics", "Levers", "Pop-up"};
            boolean[] vals = {prefs.isSoundEnabled(), prefs.isHapticEnabled(), prefs.isLeversEnabled(), prefs.isPopupEnabled()};
            Runnable[] acts = {
                () -> prefs.setSoundEnabled(!prefs.isSoundEnabled()),
                () -> prefs.setHapticEnabled(!prefs.isHapticEnabled()),
                () -> prefs.setLeversEnabled(!prefs.isLeversEnabled()),
                () -> prefs.setPopupEnabled(!prefs.isPopupEnabled())
            };
            for (int i = 0; i < 4; i++) {
                final Runnable act = acts[i];
                final String lbl = labels[i];
                boolean on = vals[i];
                TextView pill = new TextView(ctx);
                pill.setText(lbl + ": " + (on ? "ON" : "OFF"));
                pill.setTextSize(10.5f); pill.setTypeface(Typeface.DEFAULT_BOLD); pill.setGravity(Gravity.CENTER);
                pill.setTextColor(on ? Color.WHITE : t.muted);
                pill.setBackground(roundBg(on ? t.accent : t.drawerCard, t.drawerBorder, dp(ctx, 1), dpf(ctx, 14)));
                pill.setPadding(dp(ctx, 3), dp(ctx, 6), dp(ctx, 3), dp(ctx, 6));
                pill.setOnClickListener(v -> {
                    act.run();
                    if ("Haptics".equals(lbl) && prefs.isHapticEnabled()) Haptics.trigger(v, ctx, prefs, "key");
                    onChanged.run();
                    refresh();
                });
                LayoutParams lp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
                if (i < 3) lp.setMarginEnd(dp(ctx, 4));
                fxRow.addView(pill, lp);
            }
            body.addView(fxRow);

            LinearLayout typingRow = new LinearLayout(ctx);
            typingRow.setOrientation(HORIZONTAL);
            String[] tLabels = {"Auto-Correct", "Key Hints", "Caps"};
            boolean[] tVals = {prefs.isAutoCorrectEnabled(), prefs.isKeyHintsEnabled(), prefs.isAlwaysUppercase()};
            Runnable[] tActs = {
                () -> prefs.setAutoCorrectEnabled(!prefs.isAutoCorrectEnabled()),
                () -> prefs.setKeyHintsEnabled(!prefs.isKeyHintsEnabled()),
                () -> prefs.setAlwaysUppercase(!prefs.isAlwaysUppercase())
            };
            for (int i = 0; i < 3; i++) {
                final Runnable act = tActs[i];
                boolean on = tVals[i];
                TextView pill = new TextView(ctx);
                pill.setText(tLabels[i] + ": " + (on ? "ON" : "OFF"));
                pill.setTextSize(10.5f); pill.setTypeface(Typeface.DEFAULT_BOLD); pill.setGravity(Gravity.CENTER);
                pill.setTextColor(on ? Color.WHITE : t.muted);
                pill.setBackground(roundBg(on ? t.accent : t.drawerCard, t.drawerBorder, dp(ctx, 1), dpf(ctx, 14)));
                pill.setPadding(dp(ctx, 4), dp(ctx, 6), dp(ctx, 4), dp(ctx, 6));
                pill.setOnClickListener(v -> { act.run(); onChanged.run(); refresh(); });
                LayoutParams lp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
                if (i < 2) lp.setMarginEnd(dp(ctx, 4));
                typingRow.addView(pill, lp);
            }
            LayoutParams trLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            trLp.topMargin = dp(ctx, 6);
            body.addView(typingRow, trLp);

            LinearLayout feelWrap = new LinearLayout(ctx);
            feelWrap.setOrientation(HORIZONTAL);
            String[] fIds = {"soft", "crisp", "heavy"};
            String[] fLbls = {"Soft Feel", "Crisp Feel", "Heavy Feel"};
            for (int i = 0; i < 3; i++) {
                final String fid = fIds[i];
                boolean sel = fid.equals(prefs.getKeyFeel());
                TextView fp = new TextView(ctx);
                fp.setText(fLbls[i]);
                fp.setTextSize(10.5f); fp.setTypeface(Typeface.DEFAULT_BOLD); fp.setGravity(Gravity.CENTER);
                fp.setTextColor(sel ? Color.WHITE : t.muted);
                fp.setBackground(roundBg(sel ? t.accent : t.drawerCard, t.drawerBorder, dp(ctx, 1), dpf(ctx, 14)));
                fp.setPadding(dp(ctx, 4), dp(ctx, 6), dp(ctx, 4), dp(ctx, 6));
                fp.setOnClickListener(v -> {
                    prefs.setKeyFeel(fid);
                    Haptics.trigger(v, ctx, prefs, "key");
                    onChanged.run();
                    refresh();
                });
                LayoutParams lp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
                if (i < 2) lp.setMarginEnd(dp(ctx, 4));
                feelWrap.addView(fp, lp);
            }
            LayoutParams fwLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            fwLp.topMargin = dp(ctx, 6);
            body.addView(feelWrap, fwLp);

            // Sound Pack, Continuous Volume Slider & Mechanical FX 2.0
            addSecHdr(ctx, body, t, "SWITCH SOUND PACK & VOLUME");
            addChoiceRow(ctx, body, t, SoundEngine.PACK_IDS, SoundEngine.PACK_NAMES, prefs.getSoundPack(), id -> {
                prefs.setSoundPack(id); onChanged.run(); if (previewSound != null) previewSound.run(); refresh();
            }, 9.5f);

            LinearLayout volWrap = new LinearLayout(ctx);
            volWrap.setOrientation(HORIZONTAL);
            volWrap.setGravity(Gravity.CENTER_VERTICAL);
            volWrap.setBackground(roundBg(t.drawerCard, t.drawerBorder, dp(ctx, 1), dpf(ctx, 12)));
            volWrap.setPadding(dp(ctx, 10), dp(ctx, 4), dp(ctx, 10), dp(ctx, 4));

            TextView volLbl = new TextView(ctx);
            volLbl.setText("🔊 Keys");
            volLbl.setTextSize(10.5f);
            volLbl.setTypeface(Typeface.DEFAULT_BOLD);
            volLbl.setTextColor(t.text);

            TextView volPct = new TextView(ctx);
            int curVol = prefs.getSoundVolumePct();
            volPct.setText(curVol + "%");
            volPct.setTextSize(10.5f);
            volPct.setTypeface(Typeface.DEFAULT_BOLD);
            volPct.setTextColor(t.accentInk);
            volPct.setMinWidth(dp(ctx, 36));
            volPct.setGravity(Gravity.END);

            SeekBar volBar = new SeekBar(ctx);
            volBar.setMax(100);
            volBar.setProgress(curVol);
            if (android.os.Build.VERSION.SDK_INT >= 21) {
                volBar.setProgressTintList(android.content.res.ColorStateList.valueOf(t.accent));
                volBar.setThumbTintList(android.content.res.ColorStateList.valueOf(t.accent));
            }
            volBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar sb, int p, boolean fromUser) {
                    volPct.setText(p + "%");
                    if (fromUser) prefs.setSoundVolumePct(p);
                }
                @Override public void onStartTrackingTouch(SeekBar sb) {}
                @Override public void onStopTrackingTouch(SeekBar sb) {
                    onChanged.run();
                    if (previewSound != null) previewSound.run();
                }
            });

            volWrap.addView(volLbl);
            LayoutParams sbLp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
            sbLp.setMargins(dp(ctx, 6), 0, dp(ctx, 4), 0);
            volWrap.addView(volBar, sbLp);
            volWrap.addView(volPct);
            LayoutParams vwLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            vwLp.bottomMargin = dp(ctx, 6);
            body.addView(volWrap, vwLp);

            addBoolRow(ctx, body, t,
                new String[]{"Pitch Vary", "Enter Bell"},
                new boolean[]{prefs.isSoundPitchVary(), prefs.isEnterBellEnabled()},
                new Runnable[]{
                    () -> prefs.setSoundPitchVary(!prefs.isSoundPitchVary()),
                    () -> prefs.setEnterBellEnabled(!prefs.isEnterBellEnabled())
                }, onChanged, this::refresh);

            // Layout & Landscape
            addSecHdr(ctx, body, t, "LAYOUT & LANDSCAPE");
            addChoiceRow(ctx, body, t, new String[]{"compact","normal","tall"}, new String[]{"Height: Compact","Height: Normal","Height: Tall"}, prefs.getKbHeight(), id -> {
                prefs.setKbHeight(id); onChanged.run(); refresh();
            }, 9.8f);
            addChoiceRow(ctx, body, t, new String[]{"off","left","right"}, new String[]{"1-Hand: Off","1-Hand: Left","1-Hand: Right"}, prefs.getOneHandedMode(), id -> {
                prefs.setOneHandedMode(id); onChanged.run(); refresh();
            }, 9.8f);
            addBoolRow(ctx, body, t,
                new String[]{"Num Row", "Split Land", "Land Full"},
                new boolean[]{prefs.isNumberRowEnabled(), prefs.isSplitLandscape(), prefs.isLandscapeFullscreen()},
                new Runnable[]{
                    () -> prefs.setNumberRowEnabled(!prefs.isNumberRowEnabled()),
                    () -> prefs.setSplitLandscape(!prefs.isSplitLandscape()),
                    () -> prefs.setLandscapeFullscreen(!prefs.isLandscapeFullscreen())
                }, onChanged, this::refresh);

            // Smart Typing & Privacy
            addSecHdr(ctx, body, t, "SMART TYPING & PRIVACY");
            addChoiceRow(ctx, body, t, new String[]{"cursor","lang"}, new String[]{"Spacebar: Cursor Pad","Spacebar: Lang Swipe"}, prefs.getSpacebarMode(), id -> {
                prefs.setSpacebarMode(id); onChanged.run(); refresh();
            }, 10f);
            addBoolRow(ctx, body, t,
                new String[]{"Glide", "2-Sp '.'", "Smart Punct"},
                new boolean[]{prefs.isGlideTypeEnabled(), prefs.isDoubleSpacePeriod(), prefs.isSmartPunctuation()},
                new Runnable[]{
                    () -> prefs.setGlideTypeEnabled(!prefs.isGlideTypeEnabled()),
                    () -> prefs.setDoubleSpacePeriod(!prefs.isDoubleSpacePeriod()),
                    () -> prefs.setSmartPunctuation(!prefs.isSmartPunctuation())
                }, onChanged, this::refresh);
            addBoolRow(ctx, body, t,
                new String[]{"Emoji Hint", "Auto-Dark", "Incognito"},
                new boolean[]{prefs.isEmojiSuggestEnabled(), prefs.isAutoDarkTheme(), prefs.isIncognitoMode()},
                new Runnable[]{
                    () -> prefs.setEmojiSuggestEnabled(!prefs.isEmojiSuggestEnabled()),
                    () -> prefs.setAutoDarkTheme(!prefs.isAutoDarkTheme()),
                    () -> prefs.setIncognitoMode(!prefs.isIncognitoMode())
                }, onChanged, this::refresh);

            addSecHdr(ctx, body, t, "KEY SPACING, ACCURACY & SAFETY");
            addChoiceRow(ctx, body, t, new String[]{"squircle","round"}, new String[]{"Shape: Squircle","Shape: Round"}, prefs.getKeyShape(), id -> {
                prefs.setKeyShape(id); onChanged.run(); refresh();
            }, 10f);
            addChoiceRow(ctx, body, t, new String[]{"wide","normal"}, new String[]{"Spacing: Wide","Spacing: Normal"}, prefs.getKeySpacing(), id -> {
                prefs.setKeySpacing(id); onChanged.run(); refresh();
            }, 10f);
            addBoolRow(ctx, body, t,
                new String[]{"Smart Tap", "No Explicit"},
                new boolean[]{prefs.isSmartTapEnabled(), prefs.isBlockExplicitEnabled()},
                new Runnable[]{
                    () -> prefs.setSmartTapEnabled(!prefs.isSmartTapEnabled()),
                    () -> {
                        boolean next = !prefs.isBlockExplicitEnabled();
                        prefs.setBlockExplicitEnabled(next);
                        PredictionEngine.blockExplicit = next;
                    }
                }, onChanged, this::refresh);

            TextView resetDict = new TextView(ctx);
            resetDict.setText("Reset Personal Learned Words");
            resetDict.setTextSize(10.5f); resetDict.setTypeface(Typeface.DEFAULT_BOLD); resetDict.setGravity(Gravity.CENTER);
            resetDict.setTextColor(t.muted);
            resetDict.setBackground(roundBg(t.drawerCard, t.drawerBorder, dp(ctx, 1), dpf(ctx, 12)));
            resetDict.setPadding(dp(ctx, 10), dp(ctx, 7), dp(ctx, 10), dp(ctx, 7));
            resetDict.setOnClickListener(v -> {
                PredictionEngine.clearUserWords(prefs);
                Toast.makeText(ctx, "Cleared personal learned words", Toast.LENGTH_SHORT).show();
            });
            LayoutParams rdLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            rdLp.topMargin = dp(ctx, 8);
            body.addView(resetDict, rdLp);
        }

        private static void addSecHdr(Context ctx, LinearLayout body, TypewriterTheme t, String label) {
            TextView h = new TextView(ctx);
            h.setText(label); h.setTextSize(11f); h.setTypeface(Typeface.DEFAULT_BOLD);
            h.setTextColor(t.muted); h.setPadding(dp(ctx, 2), dp(ctx, 10), 0, dp(ctx, 5));
            body.addView(h);
        }

        private static void addChoiceRow(Context ctx, LinearLayout body, TypewriterTheme t,
                                         String[] ids, String[] lbls, String current,
                                         StringCallback onPick, float textSp) {
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(HORIZONTAL);
            for (int i = 0; i < ids.length; i++) {
                final String id = ids[i];
                boolean sel = id.equals(current);
                TextView p = new TextView(ctx);
                p.setText(lbls[i]); p.setTextSize(textSp); p.setTypeface(Typeface.DEFAULT_BOLD);
                p.setGravity(Gravity.CENTER); p.setSingleLine(true); p.setEllipsize(TextUtils.TruncateAt.END);
                p.setTextColor(sel ? Color.WHITE : t.muted);
                p.setBackground(roundBg(sel ? t.accent : t.drawerCard, sel ? t.accent : t.drawerBorder, dp(ctx, 1), dpf(ctx, 12)));
                p.setPadding(dp(ctx, 3), dp(ctx, 6), dp(ctx, 3), dp(ctx, 6));
                p.setOnClickListener(v -> onPick.accept(id));
                LayoutParams lp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
                if (i < ids.length - 1) lp.setMarginEnd(dp(ctx, 4));
                row.addView(p, lp);
            }
            LayoutParams rp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            rp.bottomMargin = dp(ctx, 6);
            body.addView(row, rp);
        }

        private static void addBoolRow(Context ctx, LinearLayout body, TypewriterTheme t,
                                       String[] labels, boolean[] vals, Runnable[] acts,
                                       Runnable onChanged, Runnable refreshFn) {
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(HORIZONTAL);
            for (int i = 0; i < labels.length; i++) {
                final Runnable act = acts[i];
                boolean on = vals[i];
                TextView p = new TextView(ctx);
                p.setText(labels[i] + ": " + (on ? "ON" : "OFF"));
                p.setTextSize(10f); p.setTypeface(Typeface.DEFAULT_BOLD);
                p.setGravity(Gravity.CENTER); p.setSingleLine(true);
                p.setTextColor(on ? Color.WHITE : t.muted);
                p.setBackground(roundBg(on ? t.accent : t.drawerCard, on ? t.accent : t.drawerBorder, dp(ctx, 1), dpf(ctx, 12)));
                p.setPadding(dp(ctx, 3), dp(ctx, 6), dp(ctx, 3), dp(ctx, 6));
                p.setOnClickListener(v -> { act.run(); onChanged.run(); refreshFn.run(); });
                LayoutParams lp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
                if (i < labels.length - 1) lp.setMarginEnd(dp(ctx, 4));
                row.addView(p, lp);
            }
            LayoutParams rp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            rp.bottomMargin = dp(ctx, 6);
            body.addView(row, rp);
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
            setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, drawerHeightPx(ctx, prefs)));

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
            syncDrawerHeight(this, prefs);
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
            setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, drawerHeightPx(ctx, prefs)));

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
            syncDrawerHeight(this, prefs);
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

    // -------------------------------------------------------------
    // 7. GIFs & Stickers Drawer (Built-in Animated GIFs + Live GIPHY)
    // -------------------------------------------------------------
    public static class GifDrawerView extends LinearLayout {
        private static final ExecutorService THUMB_POOL = Executors.newFixedThreadPool(4);
        private static final LruCache<String, Bitmap> THUMB_CACHE = new LruCache<>(40);

        private final Prefs prefs;
        private final GifCallback onSelect;
        private final StringSupplier typedQuerySupplier;
        private final Runnable onOpenSettings;
        private final Handler uiHandler = new Handler(Looper.getMainLooper());

        private final TextView backBtn, titleTv, keyBtn, statusTv;
        private final LinearLayout tagRow, gridWrap;
        private String activeTag = "Trending";
        private List<GifEngine.GifEntry> currentItems = new ArrayList<>(GifEngine.LOCAL_PACK);
        private int loadGen = 0;

        public GifDrawerView(Context ctx, Prefs prefs, GifCallback onSelect, StringSupplier typedQuerySupplier, Runnable onOpenSettings, Runnable onClose) {
            super(ctx);
            this.prefs = prefs;
            this.onSelect = onSelect;
            this.typedQuerySupplier = typedQuerySupplier;
            this.onOpenSettings = onOpenSettings;
            setOrientation(VERTICAL);
            setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, drawerHeightPx(ctx, prefs)));

            LinearLayout header = new LinearLayout(ctx);
            header.setOrientation(HORIZONTAL); header.setGravity(Gravity.CENTER_VERTICAL);
            header.setPadding(dp(ctx, 10), dp(ctx, 6), dp(ctx, 10), dp(ctx, 4));

            backBtn = new TextView(ctx);
            backBtn.setText("← Keys"); backBtn.setTextSize(12f); backBtn.setTypeface(Typeface.DEFAULT_BOLD);
            backBtn.setPadding(dp(ctx, 9), dp(ctx, 4), dp(ctx, 9), dp(ctx, 4));
            backBtn.setOnClickListener(v -> onClose.run());

            titleTv = new TextView(ctx);
            titleTv.setText("GIFs & Stickers"); titleTv.setTextSize(13f); titleTv.setTypeface(Typeface.DEFAULT_BOLD);
            titleTv.setPadding(dp(ctx, 9), 0, 0, 0);

            keyBtn = new TextView(ctx);
            keyBtn.setTextSize(11f); keyBtn.setTypeface(Typeface.DEFAULT_BOLD);
            keyBtn.setPadding(dp(ctx, 8), dp(ctx, 4), dp(ctx, 8), dp(ctx, 4));
            keyBtn.setOnClickListener(v -> { if (onOpenSettings != null) onOpenSettings.run(); });

            header.addView(backBtn);
            header.addView(titleTv, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
            header.addView(keyBtn);
            addView(header);

            HorizontalScrollView tagScroll = new HorizontalScrollView(ctx);
            tagScroll.setHorizontalScrollBarEnabled(false);
            tagRow = new LinearLayout(ctx);
            tagRow.setOrientation(HORIZONTAL);
            tagRow.setPadding(dp(ctx, 10), dp(ctx, 2), dp(ctx, 10), dp(ctx, 4));
            tagScroll.addView(tagRow);
            addView(tagScroll, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

            statusTv = new TextView(ctx);
            statusTv.setTextSize(10f);
            statusTv.setSingleLine(true); statusTv.setEllipsize(TextUtils.TruncateAt.END);
            statusTv.setPadding(dp(ctx, 12), 0, dp(ctx, 12), dp(ctx, 3));
            addView(statusTv);

            ScrollView scroll = new ScrollView(ctx);
            gridWrap = new LinearLayout(ctx);
            gridWrap.setOrientation(VERTICAL);
            gridWrap.setPadding(dp(ctx, 8), dp(ctx, 2), dp(ctx, 8), dp(ctx, 8));
            scroll.addView(gridWrap);
            addView(scroll, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));

            applyChrome();
            buildTags();
            renderGrid();
        }

        public void refresh() {
            applyChrome();
            buildTags();
            runSearch(activeTag);
        }

        public void applyThemeOnly() {
            applyChrome();
            buildTags();
            renderGrid();
        }

        private void applyChrome() {
            syncDrawerHeight(this, prefs);
            Context ctx = getContext();
            TypewriterTheme t = prefs.getTheme();
            setBackgroundColor(t.drawerBg);
            backBtn.setTextColor(t.text);
            backBtn.setBackground(roundBg(t.drawerCard, t.drawerBorder, dp(ctx, 1), dpf(ctx, 8)));
            titleTv.setTextColor(t.text);
            keyBtn.setText("Powered by GIPHY");
            keyBtn.setTextColor(t.accentInk);
            keyBtn.setBackground(roundBg(t.accentSoft, t.accent, dp(ctx, 1), dpf(ctx, 9)));
            keyBtn.setClickable(false);
            statusTv.setTextColor(t.muted);
        }

        private void buildTags() {
            Context ctx = getContext();
            TypewriterTheme t = prefs.getTheme();
            tagRow.removeAllViews();

            String typed = typedQuerySupplier != null ? typedQuerySupplier.get() : "";
            if (typed != null) typed = typed.trim();
            if (typed != null && !typed.isEmpty()) {
                String q = typed.length() > 22 ? typed.substring(typed.length() - 22).trim() : typed;
                if (!q.isEmpty()) {
                    addTagPill(ctx, t, "Search: " + q, q.equalsIgnoreCase(activeTag), () -> {
                        activeTag = q;
                        buildTags();
                        runSearch(q);
                    });
                }
            }

            for (String tag : GifEngine.QUICK_TAGS) {
                addTagPill(ctx, t, tag, tag.equalsIgnoreCase(activeTag), () -> {
                    activeTag = tag;
                    buildTags();
                    runSearch(tag);
                });
            }
        }

        private void addTagPill(Context ctx, TypewriterTheme t, String label, boolean sel, Runnable onClick) {
            TextView pill = new TextView(ctx);
            pill.setText(label); pill.setTextSize(11f);
            if (sel) pill.setTypeface(Typeface.DEFAULT_BOLD);
            pill.setTextColor(sel ? Color.WHITE : t.text);
            pill.setBackground(roundBg(sel ? t.accent : t.drawerCard, sel ? t.accent : t.drawerBorder, dp(ctx, 1), dpf(ctx, 12)));
            pill.setPadding(dp(ctx, 9), dp(ctx, 4), dp(ctx, 9), dp(ctx, 4));
            pill.setOnClickListener(v -> onClick.run());
            LayoutParams lp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd(dp(ctx, 5));
            tagRow.addView(pill, lp);
        }

        private void runSearch(String query) {
            final int gen = ++loadGen;
            if ("Stickers".equalsIgnoreCase(query)) {
                currentItems = new ArrayList<>(GifEngine.LOCAL_PACK);
                statusTv.setText("12 built-in animated typewriter stickers (offline)");
                renderGrid();
                return;
            }
            statusTv.setText("Searching GIPHY for \"" + query + "\"…");
            GifEngine.searchGiphy(GifEngine.DEFAULT_API_KEY, query, (items, status) -> uiHandler.post(() -> {
                if (gen != loadGen) return;
                currentItems = items;
                statusTv.setText(status);
                renderGrid();
            }));
        }

        private List<GifEngine.GifEntry> orderLocalForQuery(String query) {
            String q = query == null ? "" : query.trim().toLowerCase();
            if (q.isEmpty() || "trending".equals(q)) return new ArrayList<>(GifEngine.LOCAL_PACK);
            List<GifEngine.GifEntry> first = new ArrayList<>();
            List<GifEngine.GifEntry> rest = new ArrayList<>();
            for (GifEngine.GifEntry e : GifEngine.LOCAL_PACK) {
                if (e.title.toLowerCase().contains(q) || e.webUrl.toLowerCase().contains(q)) first.add(e);
                else rest.add(e);
            }
            first.addAll(rest);
            return first;
        }

        private void renderGrid() {
            Context ctx = getContext();
            TypewriterTheme t = prefs.getTheme();
            gridWrap.removeAllViews();

            int cols = isLand(ctx) ? 5 : 3;
            int cardH = dp(ctx, isLand(ctx) ? 52 : 64);
            for (int i = 0; i < currentItems.size(); i += cols) {
                LinearLayout row = new LinearLayout(ctx);
                row.setOrientation(HORIZONTAL);
                for (int c = 0; c < cols; c++) {
                    int idx = i + c;
                    LayoutParams lp = new LayoutParams(0, cardH, 1f);
                    if (c < cols - 1) lp.setMarginEnd(dp(ctx, 6));
                    if (idx >= currentItems.size()) {
                        row.addView(new View(ctx), lp);
                        continue;
                    }
                    final GifEngine.GifEntry entry = currentItems.get(idx);
                    FrameLayout card = new FrameLayout(ctx);
                    card.setClickable(true);
                    card.setFocusable(true);
                    card.setOnClickListener(v -> { if (onSelect != null) onSelect.accept(entry); });

                    if (entry.isLocal) {
                        card.setBackground(roundBg(entry.accentColor, 0x44000000, dp(ctx, 1), dpf(ctx, 11)));
                        TextView tv = new TextView(ctx);
                        tv.setText(entry.title);
                        tv.setTextSize(14f);
                        tv.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
                        tv.setTextColor(Color.WHITE);
                        tv.setGravity(Gravity.CENTER);
                        tv.setShadowLayer(dpf(ctx, 2), 0f, dpf(ctx, 1), 0x66000000);
                        card.addView(tv, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
                    } else {
                        card.setBackground(roundBg(t.drawerCard, t.drawerBorder, dp(ctx, 1), dpf(ctx, 11)));
                        TextView fallback = new TextView(ctx);
                        fallback.setText(entry.title);
                        fallback.setTextSize(10f);
                        fallback.setTextColor(t.muted);
                        fallback.setGravity(Gravity.CENTER);
                        fallback.setMaxLines(2);
                        fallback.setEllipsize(TextUtils.TruncateAt.END);
                        fallback.setPadding(dp(ctx, 4), dp(ctx, 4), dp(ctx, 4), dp(ctx, 4));
                        card.addView(fallback, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

                        ImageView iv = new ImageView(ctx);
                        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                        card.addView(iv, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
                        loadThumb(entry.thumbUrl.isEmpty() ? entry.gifUrl : entry.thumbUrl, iv);
                    }

                    TextView badge = new TextView(ctx);
                    badge.setText("GIF");
                    badge.setTextSize(8.5f);
                    badge.setTypeface(Typeface.DEFAULT_BOLD);
                    badge.setTextColor(Color.WHITE);
                    badge.setBackground(roundBg(0x99000000, 0, 0, dpf(ctx, 4)));
                    badge.setPadding(dp(ctx, 4), dp(ctx, 1), dp(ctx, 4), dp(ctx, 1));
                    FrameLayout.LayoutParams bLp = new FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.END);
                    bLp.setMargins(dp(ctx, 4), dp(ctx, 4), dp(ctx, 4), dp(ctx, 4));
                    card.addView(badge, bLp);

                    row.addView(card, lp);
                }
                LayoutParams rLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                rLp.bottomMargin = dp(ctx, 6);
                gridWrap.addView(row, rLp);
            }
        }

        private void loadThumb(String url, ImageView target) {
            target.setTag(url);
            Bitmap cached = THUMB_CACHE.get(url);
            if (cached != null) {
                target.setImageBitmap(cached);
                return;
            }
            THUMB_POOL.execute(() -> {
                HttpURLConnection conn = null;
                try {
                    conn = (HttpURLConnection) new URL(url).openConnection();
                    conn.setConnectTimeout(4500);
                    conn.setReadTimeout(6000);
                    try (InputStream is = conn.getInputStream()) {
                        Bitmap bmp = BitmapFactory.decodeStream(is);
                        if (bmp != null) {
                            THUMB_CACHE.put(url, bmp);
                            uiHandler.post(() -> {
                                if (url.equals(target.getTag())) target.setImageBitmap(bmp);
                            });
                        }
                    }
                } catch (Exception ignored) {
                } finally {
                    if (conn != null) conn.disconnect();
                }
            });
        }
    }

    // -------------------------------------------------------------
    // 8. Whisper-Tuned Voice Dictation Drawer & RMS VU Meter
    // -------------------------------------------------------------
    public static class RmsMeterView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF bar = new RectF();
        private float level = 0f;
        private boolean active = false;
        private int idleColor = 0x3364748B;
        private int activeColor = 0xFF0D9488;
        private int peakColor = 0xFFEF4444;
        private int phase = 0;

        public RmsMeterView(Context ctx) { super(ctx); }

        public void setColors(int idle, int activeCol, int peak) {
            this.idleColor = idle; this.activeColor = activeCol; this.peakColor = peak;
            invalidate();
        }

        public void setLevel(float norm, boolean isActive) {
            this.level = Math.max(0f, Math.min(1f, norm));
            this.active = isActive;
            this.phase++;
            invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            int n = 21;
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            float slot = w / n;
            float bw = slot * 0.54f;
            float cy = h / 2f;
            float minH = h * 0.16f;
            float maxH = h * 0.88f;

            for (int i = 0; i < n; i++) {
                float dist = Math.abs(i - (n - 1) / 2f) / ((n - 1) / 2f);
                float bell = 1f - dist * dist * 0.72f;
                float ripple = active ? (float) (0.78 + 0.22 * Math.sin(phase * 0.7 + i * 0.85)) : 0f;
                float bh = minH + (maxH - minH) * level * bell * ripple;
                if (bh < minH) bh = minH;

                float x = i * slot + (slot - bw) / 2f;
                bar.set(x, cy - bh / 2f, x + bw, cy + bh / 2f);
                if (!active || level < 0.04f) paint.setColor(idleColor);
                else if (level > 0.72f && dist < 0.45f) paint.setColor(peakColor);
                else paint.setColor(activeColor);
                canvas.drawRoundRect(bar, bw / 2f, bw / 2f, paint);
            }
        }
    }

    public static class VoiceDrawerView extends LinearLayout {
        private final Prefs prefs;
        private final Runnable onToggleListen;
        private final Runnable onRequestPermission;
        private final StringCallback onPickAlternative;
        private final Runnable onUndoLast;

        private final TextView backBtn, titleTv, localeTv, statusTv, transcriptTv, altsLabel, actionBtn, aiBtn, undoBtn, permBtn, hintTv;
        public Runnable onAiPolish;
        public Runnable onSettingsChanged;
        private final TextView ncPill, whisperPill, contPill, fillersPill, punctPill, aiFixPill;
        private final TextView[] modePills = new TextView[4];
        private final TextView[] stylePills = new TextView[4];
        private final LinearLayout flowBar, styleRow, transcriptBox, altsWrap, altsRow;
        private final HorizontalScrollView altsScroll;
        private final RmsMeterView meter;

        private static final String[] MODE_IDS = {"hinglish", "hi", "en", "auto"};
        private static final String[] MODE_LBLS = {"Hinglish", "हिन्दी", "English", "Auto"};
        private static final String[] STYLE_IDS = {"polish", "chat", "formal", "bullets"};
        private static final String[] STYLE_LBLS = {"Polish", "Chat", "Formal", "Bullets"};

        private boolean listening = false;
        private boolean hasPermission = true;
        private String statusText = "Tap Speak or Whisper to begin dictating";
        private String transcriptText = "";
        private String lastRawTranscript = "";
        private String ncBadge = "NC DSP";
        private List<String> alternatives = Collections.emptyList();

        public VoiceDrawerView(Context ctx, Prefs prefs, Runnable onToggleListen, Runnable onRequestPermission,
                               StringCallback onPickAlternative, Runnable onUndoLast, Runnable onClose) {
            super(ctx);
            this.prefs = prefs;
            this.onToggleListen = onToggleListen;
            this.onRequestPermission = onRequestPermission;
            this.onPickAlternative = onPickAlternative;
            this.onUndoLast = onUndoLast;
            setOrientation(VERTICAL);
            setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, drawerHeightPx(ctx, prefs)));

            LinearLayout header = new LinearLayout(ctx);
            header.setOrientation(HORIZONTAL); header.setGravity(Gravity.CENTER_VERTICAL);
            header.setPadding(dp(ctx, 10), dp(ctx, 6), dp(ctx, 10), dp(ctx, 3));

            backBtn = new TextView(ctx);
            backBtn.setText("← Keys"); backBtn.setTextSize(11.5f); backBtn.setTypeface(Typeface.DEFAULT_BOLD);
            backBtn.setPadding(dp(ctx, 8), dp(ctx, 4), dp(ctx, 8), dp(ctx, 4));
            backBtn.setOnClickListener(v -> onClose.run());

            titleTv = new TextView(ctx);
            titleTv.setText("Flow Voice"); titleTv.setTextSize(13f); titleTv.setTypeface(Typeface.DEFAULT_BOLD);
            titleTv.setPadding(dp(ctx, 8), 0, 0, 0);

            localeTv = new TextView(ctx);
            localeTv.setTextSize(10f); localeTv.setTypeface(Typeface.DEFAULT_BOLD);
            localeTv.setPadding(dp(ctx, 8), dp(ctx, 3), dp(ctx, 8), dp(ctx, 3));

            header.addView(backBtn);
            header.addView(titleTv, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
            header.addView(localeTv);
            addView(header);

            // Language Mode row: Hinglish / हिन्दी / English / Auto
            flowBar = new LinearLayout(ctx);
            flowBar.setOrientation(HORIZONTAL);
            flowBar.setPadding(dp(ctx, 10), dp(ctx, 1), dp(ctx, 10), dp(ctx, 3));
            for (int i = 0; i < 4; i++) {
                final String mid = MODE_IDS[i];
                TextView p = new TextView(ctx);
                p.setText(MODE_LBLS[i]); p.setTextSize(10.5f); p.setTypeface(Typeface.DEFAULT_BOLD);
                p.setGravity(Gravity.CENTER); p.setPadding(dp(ctx, 4), dp(ctx, 4), dp(ctx, 4), dp(ctx, 4));
                p.setOnClickListener(v -> {
                    prefs.setVoiceLangMode(mid);
                    repolishDisplayed();
                    refresh();
                    if (onSettingsChanged != null) onSettingsChanged.run();
                });
                modePills[i] = p;
                LayoutParams lp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
                if (i < 3) lp.setMarginEnd(dp(ctx, 4));
                flowBar.addView(p, lp);
            }
            addView(flowBar);

            // Style row: Polish / Chat / Formal / Bullets
            styleRow = new LinearLayout(ctx);
            styleRow.setOrientation(HORIZONTAL);
            styleRow.setPadding(dp(ctx, 10), dp(ctx, 0), dp(ctx, 10), dp(ctx, 3));
            for (int i = 0; i < 4; i++) {
                final String sid = STYLE_IDS[i];
                TextView p = new TextView(ctx);
                p.setText(STYLE_LBLS[i]); p.setTextSize(10f); p.setTypeface(Typeface.DEFAULT_BOLD);
                p.setGravity(Gravity.CENTER); p.setPadding(dp(ctx, 4), dp(ctx, 3.5f), dp(ctx, 4), dp(ctx, 3.5f));
                p.setOnClickListener(v -> {
                    prefs.setVoiceStyle(sid);
                    repolishDisplayed();
                    refresh();
                });
                stylePills[i] = p;
                LayoutParams lp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
                if (i < 3) lp.setMarginEnd(dp(ctx, 4));
                styleRow.addView(p, lp);
            }
            addView(styleRow);

            // Compact toggle row: NC / Whisper / Cont / Fillers / Punct / AI Fix
            LinearLayout toggles = new LinearLayout(ctx);
            toggles.setOrientation(HORIZONTAL);
            toggles.setPadding(dp(ctx, 10), dp(ctx, 0), dp(ctx, 10), dp(ctx, 4));

            ncPill = makeMiniPill(ctx, () -> {
                prefs.setVoiceDspNc(!prefs.isVoiceDspNc());
                refresh();
                if (onSettingsChanged != null) onSettingsChanged.run();
            });
            whisperPill = makeMiniPill(ctx, () -> {
                prefs.setWhisperMode(!prefs.isWhisperMode());
                refresh();
                if (onSettingsChanged != null) onSettingsChanged.run();
            });
            contPill = makeMiniPill(ctx, () -> {
                prefs.setContinuousVoice(!prefs.isContinuousVoice());
                refresh();
            });
            fillersPill = makeMiniPill(ctx, () -> {
                prefs.setVoiceCleanFillers(!prefs.isVoiceCleanFillers());
                repolishDisplayed();
                refresh();
            });
            punctPill = makeMiniPill(ctx, () -> {
                prefs.setVoiceAutoPunct(!prefs.isVoiceAutoPunct());
                repolishDisplayed();
                refresh();
            });
            aiFixPill = makeMiniPill(ctx, () -> {
                prefs.setVoiceAiPolish(!prefs.isVoiceAiPolish());
                refresh();
            });

            TextView[] mini = {ncPill, whisperPill, contPill, fillersPill, punctPill, aiFixPill};
            for (int i = 0; i < mini.length; i++) {
                LayoutParams lp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
                if (i < mini.length - 1) lp.setMarginEnd(dp(ctx, 3));
                toggles.addView(mini[i], lp);
            }
            addView(toggles);

            meter = new RmsMeterView(ctx);
            LayoutParams mLp = new LayoutParams(LayoutParams.MATCH_PARENT, dp(ctx, 24));
            mLp.setMargins(dp(ctx, 14), dp(ctx, 0), dp(ctx, 14), dp(ctx, 4));
            addView(meter, mLp);

            transcriptBox = new LinearLayout(ctx);
            transcriptBox.setOrientation(VERTICAL);
            transcriptBox.setPadding(dp(ctx, 10), dp(ctx, 6), dp(ctx, 10), dp(ctx, 6));
            statusTv = new TextView(ctx);
            statusTv.setTextSize(10f); statusTv.setSingleLine(true); statusTv.setEllipsize(TextUtils.TruncateAt.END);
            transcriptTv = new TextView(ctx);
            transcriptTv.setTextSize(12.5f); transcriptTv.setTypeface(Typeface.DEFAULT_BOLD);
            transcriptTv.setMaxLines(3); transcriptTv.setEllipsize(TextUtils.TruncateAt.START);
            transcriptBox.addView(statusTv);
            LayoutParams ttLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            ttLp.topMargin = dp(ctx, 2);
            transcriptBox.addView(transcriptTv, ttLp);
            LayoutParams tbLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            tbLp.setMargins(dp(ctx, 10), 0, dp(ctx, 10), dp(ctx, 4));
            addView(transcriptBox, tbLp);

            altsWrap = new LinearLayout(ctx);
            altsWrap.setOrientation(HORIZONTAL);
            altsWrap.setGravity(Gravity.CENTER_VERTICAL);
            altsWrap.setPadding(dp(ctx, 10), 0, dp(ctx, 10), dp(ctx, 4));
            altsLabel = new TextView(ctx);
            altsLabel.setText("Or:"); altsLabel.setTextSize(10f); altsLabel.setTypeface(Typeface.DEFAULT_BOLD);
            altsLabel.setPadding(0, 0, dp(ctx, 5), 0);
            altsScroll = new HorizontalScrollView(ctx);
            altsScroll.setHorizontalScrollBarEnabled(false);
            altsRow = new LinearLayout(ctx);
            altsRow.setOrientation(HORIZONTAL);
            altsScroll.addView(altsRow);
            altsWrap.addView(altsLabel);
            altsWrap.addView(altsScroll, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
            altsWrap.setVisibility(GONE);
            addView(altsWrap);

            LinearLayout btnRow = new LinearLayout(ctx);
            btnRow.setOrientation(HORIZONTAL);
            btnRow.setGravity(Gravity.CENTER);
            btnRow.setPadding(dp(ctx, 10), dp(ctx, 1), dp(ctx, 10), dp(ctx, 3));

            actionBtn = new TextView(ctx);
            actionBtn.setTextSize(12.5f); actionBtn.setTypeface(Typeface.DEFAULT_BOLD);
            actionBtn.setGravity(Gravity.CENTER); actionBtn.setTextColor(Color.WHITE);
            actionBtn.setPadding(dp(ctx, 14), dp(ctx, 9), dp(ctx, 14), dp(ctx, 9));
            actionBtn.setOnClickListener(v -> { if (onToggleListen != null) onToggleListen.run(); });

            aiBtn = new TextView(ctx);
            aiBtn.setText("✨ AI"); aiBtn.setTextSize(11.5f); aiBtn.setTypeface(Typeface.DEFAULT_BOLD);
            aiBtn.setGravity(Gravity.CENTER);
            aiBtn.setPadding(dp(ctx, 10), dp(ctx, 9), dp(ctx, 10), dp(ctx, 9));
            aiBtn.setOnClickListener(v -> { if (onAiPolish != null) onAiPolish.run(); });
            aiBtn.setVisibility(GONE);

            undoBtn = new TextView(ctx);
            undoBtn.setText("↶ Undo"); undoBtn.setTextSize(11.5f); undoBtn.setTypeface(Typeface.DEFAULT_BOLD);
            undoBtn.setGravity(Gravity.CENTER);
            undoBtn.setPadding(dp(ctx, 11), dp(ctx, 9), dp(ctx, 11), dp(ctx, 9));
            undoBtn.setOnClickListener(v -> { if (onUndoLast != null) onUndoLast.run(); });

            permBtn = new TextView(ctx);
            permBtn.setText("Grant Mic"); permBtn.setTextSize(11.5f); permBtn.setTypeface(Typeface.DEFAULT_BOLD);
            permBtn.setGravity(Gravity.CENTER);
            permBtn.setPadding(dp(ctx, 10), dp(ctx, 9), dp(ctx, 10), dp(ctx, 9));
            permBtn.setOnClickListener(v -> { if (onRequestPermission != null) onRequestPermission.run(); });

            btnRow.addView(actionBtn, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
            LayoutParams aLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            aLp.setMarginStart(dp(ctx, 6));
            btnRow.addView(aiBtn, aLp);
            LayoutParams uLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            uLp.setMarginStart(dp(ctx, 6));
            btnRow.addView(undoBtn, uLp);
            LayoutParams pLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            pLp.setMarginStart(dp(ctx, 6));
            btnRow.addView(permBtn, pLp);
            addView(btnRow);

            hintTv = new TextView(ctx);
            hintTv.setText("DSP Noise Cancel + Flow grammar & punctuation. Toggle AI Fix for local LLM proofreading.");
            hintTv.setTextSize(9f); hintTv.setGravity(Gravity.CENTER);
            hintTv.setPadding(dp(ctx, 12), dp(ctx, 0), dp(ctx, 12), dp(ctx, 3));
            addView(hintTv);

            refresh();
        }

        private void repolishDisplayed() {
            if (!lastRawTranscript.isEmpty()) {
                String p = HinglishFlowEngine.process(
                    lastRawTranscript, prefs.getVoiceLangMode(), prefs.getVoiceStyle(),
                    prefs.isVoiceCleanFillers(), prefs.isVoiceAutoPunct());
                if (!p.isEmpty()) transcriptText = p;
            }
        }

        private TextView makeMiniPill(Context ctx, Runnable onTap) {
            TextView p = new TextView(ctx);
            p.setTextSize(9f); p.setTypeface(Typeface.DEFAULT_BOLD);
            p.setGravity(Gravity.CENTER); p.setSingleLine(true);
            p.setPadding(dp(ctx, 2), dp(ctx, 3.5f), dp(ctx, 2), dp(ctx, 3.5f));
            p.setOnClickListener(v -> onTap.run());
            return p;
        }

        public void setPermissionGranted(boolean granted) {
            this.hasPermission = granted;
            refresh();
        }

        public void setNcBadge(String badge) {
            this.ncBadge = badge == null ? "" : badge;
        }

        public void setVoiceState(boolean isListening, String status) {
            this.listening = isListening;
            this.statusText = status;
            refresh();
        }

        public void setRms(float normalized) {
            meter.setLevel(normalized, listening);
        }

        public void setPartial(String partial) {
            this.transcriptText = partial == null ? "" : partial;
            transcriptTv.setEllipsize(TextUtils.TruncateAt.START);
            transcriptTv.setText(transcriptText.isEmpty() ? "Listening softly…" : transcriptText);
        }

        public void setFinalResult(String best, List<String> alts) {
            this.lastRawTranscript = best == null ? "" : best;
            this.transcriptText = best == null ? "" : best;
            this.alternatives = alts == null ? Collections.emptyList() : new ArrayList<>(alts);
            refresh();
        }

        public void setFinalResult(String raw, String polished, List<String> alts) {
            this.lastRawTranscript = raw == null ? "" : raw;
            this.transcriptText = (polished == null || polished.isEmpty()) ? lastRawTranscript : polished;
            this.alternatives = alts == null ? Collections.emptyList() : new ArrayList<>(alts);
            refresh();
        }

        public void refresh() {
            syncDrawerHeight(this, prefs);
            Context ctx = getContext();
            TypewriterTheme t = prefs.getTheme();
            boolean land = isLand(ctx);
            setBackgroundColor(t.drawerBg);
            backBtn.setTextColor(t.text);
            backBtn.setBackground(roundBg(t.drawerCard, t.drawerBorder, dp(ctx, 1), dpf(ctx, 8)));
            titleTv.setTextColor(t.text);

            String mode = prefs.getVoiceLangMode();
            String locLbl = "auto".equals(mode) ? VoiceEngine.localeFor(prefs.getActiveLang())
                : ("hi".equals(mode) ? "hi-IN" : "en-IN");
            String ncTag = ncBadge.isEmpty() ? "" : (" · " + ncBadge);
            localeTv.setText(VoiceEngine.modeLabel(mode) + " · " + locLbl + ncTag);
            localeTv.setTextColor(t.accentInk);
            localeTv.setBackground(roundBg(t.accentSoft, 0, 0, dpf(ctx, 10)));

            for (int i = 0; i < 4; i++) {
                boolean sel = MODE_IDS[i].equals(mode);
                modePills[i].setTextColor(sel ? Color.WHITE : t.muted);
                modePills[i].setBackground(roundBg(sel ? t.accent : t.drawerCard, sel ? t.accent : t.drawerBorder, dp(ctx, 1), dpf(ctx, 10)));
            }
            String st = prefs.getVoiceStyle();
            styleRow.setVisibility(land ? GONE : VISIBLE);
            for (int i = 0; i < 4; i++) {
                boolean sel = STYLE_IDS[i].equals(st);
                stylePills[i].setTextColor(sel ? t.accentInk : t.muted);
                stylePills[i].setBackground(roundBg(sel ? t.accentSoft : t.drawerCard, sel ? t.accent : t.drawerBorder, dp(ctx, 1), dpf(ctx, 9)));
            }

            boolean hasModel = LocalAiEngine.getInstance(ctx).hasImportedModel();
            styleMiniPill(ctx, ncPill, t, "DSP NC", prefs.isVoiceDspNc());
            styleMiniPill(ctx, whisperPill, t, "Hush", prefs.isWhisperMode());
            styleMiniPill(ctx, contPill, t, "Cont", prefs.isContinuousVoice());
            styleMiniPill(ctx, fillersPill, t, "Clean", prefs.isVoiceCleanFillers());
            styleMiniPill(ctx, punctPill, t, "Gram", prefs.isVoiceAutoPunct());
            aiFixPill.setVisibility(hasModel ? VISIBLE : GONE);
            styleMiniPill(ctx, aiFixPill, t, "AI Fix", prefs.isVoiceAiPolish());

            android.view.ViewGroup.LayoutParams mLp = meter.getLayoutParams();
            if (mLp != null) {
                int targetMh = dp(ctx, land ? 14 : 22);
                if (mLp.height != targetMh) { mLp.height = targetMh; meter.setLayoutParams(mLp); }
            }
            meter.setColors(t.drawerBorder, listening ? t.accent : t.muted, Color.parseColor("#EF4444"));
            transcriptBox.setPadding(dp(ctx, 10), dp(ctx, land ? 3 : 6), dp(ctx, 10), dp(ctx, land ? 3 : 6));
            transcriptBox.setBackground(roundBg(t.drawerCard, listening ? t.accent : t.drawerBorder, dp(ctx, listening ? 1.5f : 1f), dpf(ctx, 10)));
            statusTv.setText(statusText);
            statusTv.setTextColor(listening ? t.accentInk : t.muted);
            transcriptTv.setMaxLines(land ? 1 : 3);
            transcriptTv.setEllipsize(listening ? TextUtils.TruncateAt.START : TextUtils.TruncateAt.END);
            transcriptTv.setText(transcriptText.isEmpty() ? (listening ? "Speak Hinglish, Hindi or English…" : "Speak or whisper — Flow polishes grammar live") : transcriptText);
            transcriptTv.setTextColor(transcriptText.isEmpty() ? t.muted : t.text);

            altsLabel.setTextColor(t.muted);
            altsRow.removeAllViews();
            if (alternatives.isEmpty()) {
                altsWrap.setVisibility(GONE);
            } else {
                altsWrap.setVisibility(VISIBLE);
                for (String alt : alternatives) {
                    TextView chip = new TextView(ctx);
                    chip.setText(alt); chip.setTextSize(10.5f); chip.setTextColor(t.accentInk);
                    chip.setBackground(roundBg(t.accentSoft, t.accent, dp(ctx, 1), dpf(ctx, 10)));
                    chip.setPadding(dp(ctx, 8), dp(ctx, 3.5f), dp(ctx, 8), dp(ctx, 3.5f));
                    chip.setOnClickListener(v -> { if (onPickAlternative != null) onPickAlternative.accept(alt); });
                    LayoutParams lp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
                    lp.setMarginEnd(dp(ctx, 5));
                    altsRow.addView(chip, lp);
                }
            }

            actionBtn.setPadding(dp(ctx, 14), dp(ctx, land ? 5 : 9), dp(ctx, 14), dp(ctx, land ? 5 : 9));
            actionBtn.setText(listening ? "⏹ Stop" : "🎤 Speak / Whisper");
            actionBtn.setBackground(roundBg(listening ? Color.parseColor("#DC2626") : t.accent, 0, 0, dpf(ctx, 12)));
            boolean showAi = !listening && !transcriptText.trim().isEmpty() && hasModel;
            aiBtn.setVisibility(showAi ? VISIBLE : GONE);
            aiBtn.setPadding(dp(ctx, 10), dp(ctx, land ? 5 : 9), dp(ctx, 10), dp(ctx, land ? 5 : 9));
            aiBtn.setTextColor(t.accentInk);
            aiBtn.setBackground(roundBg(t.accentSoft, t.accent, dp(ctx, 1), dpf(ctx, 12)));
            undoBtn.setPadding(dp(ctx, 11), dp(ctx, land ? 5 : 9), dp(ctx, 11), dp(ctx, land ? 5 : 9));
            undoBtn.setTextColor(t.text);
            undoBtn.setBackground(roundBg(t.drawerCard, t.drawerBorder, dp(ctx, 1), dpf(ctx, 12)));
            permBtn.setVisibility(hasPermission ? GONE : VISIBLE);
            permBtn.setTextColor(t.accentInk);
            permBtn.setBackground(roundBg(t.accentSoft, t.accent, dp(ctx, 1), dpf(ctx, 12)));
            hintTv.setVisibility(land ? GONE : VISIBLE);
            hintTv.setTextColor(t.muted);
        }

        private void styleMiniPill(Context ctx, TextView tv, TypewriterTheme t, String label, boolean on) {
            tv.setText(label + (on ? " ✓" : ""));
            tv.setTextColor(on ? t.accentInk : t.muted);
            tv.setBackground(roundBg(on ? t.accentSoft : t.drawerCard, on ? t.accent : t.drawerBorder, dp(ctx, 1), dpf(ctx, 9)));
        }
    }
}
