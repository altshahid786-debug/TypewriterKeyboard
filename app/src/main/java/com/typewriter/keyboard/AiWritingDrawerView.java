package com.typewriter.keyboard;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/**
 * On-device LiteRT-LM AI Writing Assistant drawer opened from Tools Hub -> AI Write.
 * Works fully offline with any user-imported `.litertlm` model (Gemma 4 E2B, Gemma 3 270M, Qwen3 0.6B).
 */
public class AiWritingDrawerView extends LinearLayout {

    public interface Host {
        boolean isPasswordField();
        boolean hasSelection();
        String captureSourceText(int maxChars);
        boolean replaceSourceText(String originalText, boolean wasSelection, String replacement);
        void insertText(String text);
        void copyText(String text);
        void openAiSetup();
        void closeDrawer();
        void feedback(String kind);
        void onAiStateChanged();
    }

    private static final String[][] ACTIONS = {
        {"fix", "Fix"},
        {"rewrite", "Rewrite"},
        {"professional", "Pro"},
        {"friendly", "Friendly"},
        {"reply", "Reply"},
        {"expand", "Expand"},
        {"translate", "Translate"},
        {"simplify", "Simplify"},
        {"complete", "Complete"},
        {"bullets", "Bullets"},
        {"hinglish", "Hinglish"},
        {"summarize", "Summary"}
    };

    private static final String[] PROFILE_IDS = {"standard", "concise", "detailed", "polite", "direct"};
    private static final String[] PROFILE_LABELS = {"Std", "Short", "Full", "Polite", "Direct"};

    private final Prefs prefs;
    private final LocalAiEngine engine;
    private final Host host;

    private final TextView backBtn, titleTv, profileBtn, statusTv, unloadBtn;
    private final LinearLayout noticeWrap, mainWrap, actionRow, footerRow;
    private final TextView noticeTitle, noticeBody, noticeBtn;
    private final TextView srcTv, refreshSrcBtn;
    private final ScrollView outputScroll;
    private final TextView outputTv;
    private final TextView stopBtn, retryBtn, chainBtn, replaceBtn, insertBtn, copyBtn;

    private String selectedAction = "fix";
    private String capturedText = "";
    private boolean capturedWasSelection = false;
    private boolean chainedInput = false;
    private String latestOutput = "";
    private boolean hasError = false;
    private boolean isRunning = false;

    public AiWritingDrawerView(Context ctx, Prefs prefs, Host host) {
        super(ctx);
        this.prefs = prefs;
        this.engine = LocalAiEngine.getInstance(ctx);
        this.host = host;

        setOrientation(VERTICAL);
        setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, drawerH(ctx, prefs)));

        // Header bar
        LinearLayout header = new LinearLayout(ctx);
        header.setOrientation(HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        boolean land = isLand(ctx);
        header.setPadding(dp(ctx, 10), dp(ctx, land ? 4 : 7), dp(ctx, 10), dp(ctx, land ? 3 : 6));

        backBtn = makeBtn(ctx, "← Keys", () -> {
            host.feedback("key");
            host.closeDrawer();
        });
        titleTv = new TextView(ctx);
        titleTv.setText("✨ AI");
        titleTv.setTextSize(13f);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleTv.setPadding(dp(ctx, 8), 0, dp(ctx, 4), 0);

        profileBtn = makeBtn(ctx, "Std", this::cycleProfile);
        profileBtn.setTextSize(10f);
        profileBtn.setPadding(dp(ctx, 7), dp(ctx, 3), dp(ctx, 7), dp(ctx, 3));
        LayoutParams pLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        pLp.setMarginEnd(dp(ctx, 4));

        statusTv = new TextView(ctx);
        statusTv.setTextSize(10f);
        statusTv.setTypeface(Typeface.DEFAULT_BOLD);
        statusTv.setPadding(dp(ctx, 7), dp(ctx, 3), dp(ctx, 7), dp(ctx, 3));
        statusTv.setSingleLine(true);

        unloadBtn = makeBtn(ctx, "Unload", () -> {
            host.feedback("key");
            engine.unload();
            isRunning = false;
            updateStatusBadge();
            updateButtons();
            Toast.makeText(getContext(), "Unloaded model from RAM", Toast.LENGTH_SHORT).show();
        });
        unloadBtn.setTextSize(10f);
        unloadBtn.setPadding(dp(ctx, 7), dp(ctx, 3), dp(ctx, 7), dp(ctx, 3));
        LayoutParams uLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        uLp.setMarginStart(dp(ctx, 4));

        header.addView(backBtn);
        header.addView(titleTv, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        header.addView(profileBtn, pLp);
        header.addView(statusTv);
        header.addView(unloadBtn, uLp);
        addView(header);

        // Notice state (password field / missing model)
        noticeWrap = new LinearLayout(ctx);
        noticeWrap.setOrientation(VERTICAL);
        noticeWrap.setGravity(Gravity.CENTER);
        noticeWrap.setPadding(dp(ctx, 18), dp(ctx, 10), dp(ctx, 18), dp(ctx, 14));

        noticeTitle = new TextView(ctx);
        noticeTitle.setTextSize(14f);
        noticeTitle.setTypeface(Typeface.DEFAULT_BOLD);
        noticeTitle.setGravity(Gravity.CENTER);

        noticeBody = new TextView(ctx);
        noticeBody.setTextSize(11.5f);
        noticeBody.setGravity(Gravity.CENTER);
        noticeBody.setPadding(0, dp(ctx, 6), 0, dp(ctx, 12));

        noticeBtn = makeBtn(ctx, "Open App → AI Tab", () -> {
            host.feedback("key");
            host.openAiSetup();
        });
        noticeBtn.setPadding(dp(ctx, 16), dp(ctx, 9), dp(ctx, 16), dp(ctx, 9));

        noticeWrap.addView(noticeTitle);
        noticeWrap.addView(noticeBody);
        noticeWrap.addView(noticeBtn);
        addView(noticeWrap, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));

        // Main interactive state
        mainWrap = new LinearLayout(ctx);
        mainWrap.setOrientation(VERTICAL);
        mainWrap.setPadding(dp(ctx, 10), 0, dp(ctx, 10), dp(ctx, land ? 4 : 8));

        // Source text preview line
        LinearLayout srcRow = new LinearLayout(ctx);
        srcRow.setOrientation(HORIZONTAL);
        srcRow.setGravity(Gravity.CENTER_VERTICAL);
        srcRow.setPadding(dp(ctx, 2), 0, dp(ctx, 2), dp(ctx, land ? 3 : 5));

        srcTv = new TextView(ctx);
        srcTv.setTextSize(11f);
        srcTv.setSingleLine(true);
        srcTv.setEllipsize(TextUtils.TruncateAt.START);

        refreshSrcBtn = new TextView(ctx);
        refreshSrcBtn.setText("↻");
        refreshSrcBtn.setTextSize(13f);
        refreshSrcBtn.setTypeface(Typeface.DEFAULT_BOLD);
        refreshSrcBtn.setGravity(Gravity.CENTER);
        refreshSrcBtn.setPadding(dp(ctx, 8), dp(ctx, 2), dp(ctx, 8), dp(ctx, 2));
        refreshSrcBtn.setOnClickListener(v -> {
            host.feedback("key");
            chainedInput = false;
            captureCurrentText();
            renderSourcePreview();
        });

        srcRow.addView(srcTv, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        srcRow.addView(refreshSrcBtn);
        mainWrap.addView(srcRow);

        // Action chips row
        HorizontalScrollView actScroll = new HorizontalScrollView(ctx);
        actScroll.setHorizontalScrollBarEnabled(false);
        actionRow = new LinearLayout(ctx);
        actionRow.setOrientation(HORIZONTAL);
        actScroll.addView(actionRow);
        LayoutParams actLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        actLp.bottomMargin = dp(ctx, land ? 4 : 6);
        mainWrap.addView(actScroll, actLp);

        // Streaming output preview card
        outputScroll = new ScrollView(ctx);
        outputTv = new TextView(ctx);
        outputTv.setTextSize(12.5f);
        outputTv.setLineSpacing(dpf(ctx, 2f), 1f);
        outputTv.setPadding(dp(ctx, 10), dp(ctx, 8), dp(ctx, 10), dp(ctx, 8));
        outputScroll.addView(outputTv, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        LayoutParams outLp = new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f);
        outLp.bottomMargin = dp(ctx, land ? 4 : 6);
        mainWrap.addView(outputScroll, outLp);

        // Bottom controls
        footerRow = new LinearLayout(ctx);
        footerRow.setOrientation(HORIZONTAL);
        footerRow.setGravity(Gravity.CENTER_VERTICAL);

        stopBtn = makeBtn(ctx, "■ Stop", () -> {
            host.feedback("back");
            engine.cancel();
            isRunning = false;
            updateStatusBadge();
            updateButtons();
        });
        retryBtn = makeBtn(ctx, "↻", () -> {
            host.feedback("key");
            if (!isRunning) runAction(selectedAction, false);
        });
        chainBtn = makeBtn(ctx, "↪ Chain", () -> {
            host.feedback("key");
            if (!isRunning && !latestOutput.trim().isEmpty() && !hasError) {
                capturedText = latestOutput.trim();
                capturedWasSelection = false;
                chainedInput = true;
                renderSourcePreview();
                Toast.makeText(getContext(), "Loaded output — tap any action", Toast.LENGTH_SHORT).show();
            }
        });
        replaceBtn = makeBtn(ctx, "Replace", this::onReplaceClick);
        insertBtn = makeBtn(ctx, "Insert", this::onInsertClick);
        copyBtn = makeBtn(ctx, "Copy", this::onCopyClick);

        addFooterBtn(footerRow, stopBtn, true, ctx);
        addFooterBtn(footerRow, retryBtn, true, ctx);
        addFooterBtn(footerRow, chainBtn, true, ctx);
        addFooterBtn(footerRow, replaceBtn, true, ctx);
        addFooterBtn(footerRow, insertBtn, true, ctx);
        addFooterBtn(footerRow, copyBtn, false, ctx);
        mainWrap.addView(footerRow);

        addView(mainWrap, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
        refresh();
    }

    private void cycleProfile() {
        host.feedback("key");
        String cur = prefs.getAiProfile();
        int idx = 0;
        for (int i = 0; i < PROFILE_IDS.length; i++) {
            if (PROFILE_IDS[i].equalsIgnoreCase(cur)) { idx = i; break; }
        }
        int next = (idx + 1) % PROFILE_IDS.length;
        prefs.setAiProfile(PROFILE_IDS[next]);
        updateProfileBadge();
        Toast.makeText(getContext(), "AI Style: " + PROFILE_LABELS[next], Toast.LENGTH_SHORT).show();
    }

    private void updateProfileBadge() {
        Context ctx = getContext();
        TypewriterTheme t = prefs.getTheme();
        String cur = prefs.getAiProfile();
        String lbl = "Std";
        for (int i = 0; i < PROFILE_IDS.length; i++) {
            if (PROFILE_IDS[i].equalsIgnoreCase(cur)) { lbl = PROFILE_LABELS[i]; break; }
        }
        profileBtn.setText(lbl);
        boolean active = !"standard".equalsIgnoreCase(cur);
        styleBtn(ctx, profileBtn, t, active, true);
    }

    private void addFooterBtn(LinearLayout row, TextView b, boolean gapAfter, Context ctx) {
        b.setPadding(dp(ctx, 4), dp(ctx, 7), dp(ctx, 4), dp(ctx, 7));
        b.setTextSize(10.5f);
        LayoutParams lp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        if (gapAfter) lp.setMarginEnd(dp(ctx, 4));
        row.addView(b, lp);
    }

    public void refresh() {
        Context ctx = getContext();
        int target = drawerH(ctx, prefs);
        android.view.ViewGroup.LayoutParams lp = getLayoutParams();
        if (lp != null && lp.height != target) {
            lp.height = target;
            setLayoutParams(lp);
        }

        TypewriterTheme t = prefs.getTheme();
        setBackgroundColor(t.drawerBg);
        styleBtn(ctx, backBtn, t, false, true);
        styleBtn(ctx, unloadBtn, t, false, true);
        updateProfileBadge();
        titleTv.setTextColor(t.text);

        if (host.isPasswordField()) {
            noticeWrap.setVisibility(VISIBLE);
            mainWrap.setVisibility(GONE);
            noticeTitle.setText("Paused in Password Field");
            noticeTitle.setTextColor(t.text);
            noticeBody.setText("For your privacy, Local AI Writing Assistant never reads or modifies text inside password inputs.");
            noticeBody.setTextColor(t.muted);
            noticeBtn.setVisibility(GONE);
            updateStatusBadge();
            return;
        }

        if (!engine.hasImportedModel()) {
            noticeWrap.setVisibility(VISIBLE);
            mainWrap.setVisibility(GONE);
            noticeTitle.setText("Import a Local .litertlm Model");
            noticeTitle.setTextColor(t.text);
            noticeBody.setText("Bring your own Gemma 4 E2B, Gemma 3 270M, or Qwen3 0.6B .litertlm file. Runs 100% offline on your phone — nothing is uploaded.");
            noticeBody.setTextColor(t.muted);
            noticeBtn.setVisibility(VISIBLE);
            styleBtn(ctx, noticeBtn, t, true, true);
            updateStatusBadge();
            return;
        }

        noticeWrap.setVisibility(GONE);
        mainWrap.setVisibility(VISIBLE);

        if (!isRunning && !chainedInput) {
            captureCurrentText();
        }
        renderSourcePreview();
        srcTv.setTextColor(t.muted);
        refreshSrcBtn.setTextColor(t.accentInk);
        refreshSrcBtn.setBackground(KeyboardDrawers.roundBg(t.accentSoft, t.accent, dp(ctx, 1), dpf(ctx, 7)));

        outputScroll.setBackground(KeyboardDrawers.roundBg(t.drawerCard, t.drawerBorder, dp(ctx, 1), dpf(ctx, 10)));
        renderActionChips();
        renderOutputText();
        updateStatusBadge();
        updateButtons();
    }

    private void captureCurrentText() {
        capturedWasSelection = host.hasSelection();
        String s = host.captureSourceText(1500);
        capturedText = s == null ? "" : s;
    }

    private void renderSourcePreview() {
        if (capturedText.trim().isEmpty()) {
            srcTv.setText("No text detected yet — type in the box then tap ↻");
        } else {
            String oneLine = capturedText.replace('\n', ' ').trim();
            String prefix = chainedInput ? "Chained: " : (capturedWasSelection ? "Selected: " : "Context: ");
            srcTv.setText(prefix + "\"" + oneLine + "\"");
        }
    }

    private void renderActionChips() {
        Context ctx = getContext();
        TypewriterTheme t = prefs.getTheme();
        actionRow.removeAllViews();
        for (int i = 0; i < ACTIONS.length; i++) {
            final String id = ACTIONS[i][0];
            final String label = ACTIONS[i][1];
            boolean act = id.equals(selectedAction);
            TextView chip = new TextView(ctx);
            chip.setText(label);
            chip.setTextSize(11.5f);
            chip.setTypeface(Typeface.DEFAULT_BOLD);
            chip.setSingleLine(true);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(ctx, 11), dp(ctx, 6), dp(ctx, 11), dp(ctx, 6));
            chip.setTextColor(act ? t.accentInk : t.text);
            chip.setBackground(KeyboardDrawers.roundBg(
                act ? t.accentSoft : t.drawerCard,
                act ? t.accent : t.drawerBorder,
                dp(ctx, act ? 1.4f : 1f),
                dpf(ctx, 10)));
            chip.setOnClickListener(v -> {
                host.feedback("key");
                selectedAction = id;
                renderActionChips();
                boolean shouldRecapture = !chainedInput;
                chainedInput = false;
                runAction(id, shouldRecapture);
            });
            LayoutParams lp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            if (i < ACTIONS.length - 1) lp.setMarginEnd(dp(ctx, 6));
            actionRow.addView(chip, lp);
        }
    }

    public void triggerAction(String actionId) {
        if (actionId == null || actionId.isEmpty()) return;
        selectedAction = actionId;
        chainedInput = false;
        capturedText = "";
        refresh();
        if (!host.isPasswordField() && engine.hasImportedModel()) {
            runAction(actionId, true);
        }
    }

    private void runAction(String actionId, boolean recapture) {
        if (recapture || capturedText.trim().isEmpty()) {
            captureCurrentText();
        }
        renderSourcePreview();
        if (capturedText.trim().isEmpty()) {
            hasError = true;
            latestOutput = "";
            outputTv.setText("Type or select some text first, then tap an action chip.");
            outputTv.setTextColor(prefs.getTheme().muted);
            updateButtons();
            return;
        }
        hasError = false;
        isRunning = true;
        latestOutput = "";
        outputTv.setText("Preparing " + engine.getImportedModelDisplayName() + "…");
        outputTv.setTextColor(prefs.getTheme().muted);
        updateStatusBadge();
        updateButtons();

        engine.generate(actionId, capturedText, new LocalAiEngine.GenerateCallback() {
            @Override public void onStatus(String status) {
                outputTv.setText(status);
                outputTv.setTextColor(prefs.getTheme().muted);
                updateStatusBadge();
            }

            @Override public void onPartial(String fullText) {
                if (fullText == null || fullText.isEmpty()) return;
                latestOutput = fullText;
                hasError = false;
                outputTv.setText(fullText);
                outputTv.setTextColor(prefs.getTheme().text);
                outputScroll.post(() -> outputScroll.fullScroll(View.FOCUS_DOWN));
                updateStatusBadge();
            }

            @Override public void onComplete(String fullText) {
                isRunning = false;
                hasError = false;
                latestOutput = fullText;
                outputTv.setText(fullText);
                outputTv.setTextColor(prefs.getTheme().text);
                updateStatusBadge();
                updateButtons();
            }

            @Override public void onError(String message) {
                isRunning = false;
                hasError = true;
                outputTv.setText(message);
                outputTv.setTextColor(Color.parseColor("#DC2626"));
                updateStatusBadge();
                updateButtons();
            }

            @Override public void onCancelled() {
                isRunning = false;
                updateStatusBadge();
                updateButtons();
            }
        });
    }

    private void renderOutputText() {
        TypewriterTheme t = prefs.getTheme();
        if (!latestOutput.isEmpty() && !hasError) {
            outputTv.setText(latestOutput);
            outputTv.setTextColor(t.text);
        } else if (!hasError) {
            outputTv.setText("Tap Fix, Rewrite, Pro, Reply, Expand, Translate, Hinglish, or Summary — 100% private & offline.");
            outputTv.setTextColor(t.muted);
        }
    }

    private void updateStatusBadge() {
        Context ctx = getContext();
        TypewriterTheme t = prefs.getTheme();
        String s = engine.getStatusSummary();
        statusTv.setText(s);
        boolean ready = engine.isReady();
        statusTv.setTextColor(ready ? t.accentInk : t.muted);
        statusTv.setBackground(KeyboardDrawers.roundBg(
            ready ? t.accentSoft : t.drawerCard,
            ready ? t.accent : t.drawerBorder,
            dp(ctx, 1), dpf(ctx, 10)));
        unloadBtn.setVisibility((ready || engine.isLoading()) ? VISIBLE : GONE);
        host.onAiStateChanged();
    }

    private void updateButtons() {
        Context ctx = getContext();
        TypewriterTheme t = prefs.getTheme();
        boolean hasOut = !latestOutput.trim().isEmpty() && !hasError;
        boolean hasSrc = !capturedText.trim().isEmpty();
        stopBtn.setVisibility(isRunning ? VISIBLE : GONE);
        retryBtn.setVisibility(isRunning ? GONE : VISIBLE);
        chainBtn.setVisibility(isRunning ? GONE : VISIBLE);
        replaceBtn.setVisibility(isRunning ? GONE : VISIBLE);
        insertBtn.setVisibility(isRunning ? GONE : VISIBLE);
        copyBtn.setVisibility(isRunning ? GONE : VISIBLE);
        styleBtn(ctx, stopBtn, t, true, true);
        styleBtn(ctx, retryBtn, t, false, hasSrc);
        styleBtn(ctx, chainBtn, t, false, hasOut);
        styleBtn(ctx, replaceBtn, t, true, hasOut);
        styleBtn(ctx, insertBtn, t, false, hasOut);
        styleBtn(ctx, copyBtn, t, false, hasOut);
    }

    private void onReplaceClick() {
        if (isRunning || latestOutput.trim().isEmpty() || hasError) return;
        host.feedback("key");
        boolean ok = host.replaceSourceText(capturedText, capturedWasSelection, latestOutput);
        if (ok) {
            Toast.makeText(getContext(), "Replaced", Toast.LENGTH_SHORT).show();
            host.closeDrawer();
        } else {
            Toast.makeText(getContext(), "Text changed — use Insert or Copy", Toast.LENGTH_SHORT).show();
        }
    }

    private void onInsertClick() {
        if (isRunning || latestOutput.trim().isEmpty() || hasError) return;
        host.feedback("key");
        host.insertText(latestOutput);
        host.closeDrawer();
    }

    private void onCopyClick() {
        if (isRunning || latestOutput.trim().isEmpty() || hasError) return;
        host.feedback("key");
        host.copyText(latestOutput);
        Toast.makeText(getContext(), "Copied AI result", Toast.LENGTH_SHORT).show();
    }

    private TextView makeBtn(Context ctx, String label, Runnable onClick) {
        TextView b = new TextView(ctx);
        b.setText(label);
        b.setTextSize(11.5f);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setGravity(Gravity.CENTER);
        b.setSingleLine(true);
        b.setPadding(dp(ctx, 10), dp(ctx, 4.5f), dp(ctx, 10), dp(ctx, 4.5f));
        b.setOnClickListener(v -> onClick.run());
        return b;
    }

    private void styleBtn(Context ctx, TextView b, TypewriterTheme t, boolean accent, boolean enabled) {
        b.setEnabled(enabled);
        b.setAlpha(enabled ? 1f : 0.45f);
        if (accent) {
            b.setTextColor(t.accentInk);
            b.setBackground(KeyboardDrawers.roundBg(t.accentSoft, t.accent, dp(ctx, 1), dpf(ctx, 9)));
        } else {
            b.setTextColor(t.text);
            b.setBackground(KeyboardDrawers.roundBg(t.drawerCard, t.drawerBorder, dp(ctx, 1), dpf(ctx, 9)));
        }
    }

    private static int dp(Context c, float v) { return (int) (v * c.getResources().getDisplayMetrics().density); }
    private static float dpf(Context c, float v) { return v * c.getResources().getDisplayMetrics().density; }
    private static boolean isLand(Context c) {
        return c.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
    }
    private static int drawerH(Context c, Prefs prefs) {
        return TypewriterKeyView.recommendedHeightPx(c, prefs, false);
    }
}
