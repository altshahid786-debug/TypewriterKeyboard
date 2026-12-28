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
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Modular Pro Tools drawers introduced in v2.0.0:
 *  - ToolsHubDrawerView    : 12-tile control center (3-col portrait / 4-col landscape)
 *  - TextEditDrawerView    : Mechanical D-Pad + Select/Home/End/Cut/Copy/Paste/Undo/Redo/DelWord
 *  - CalculatorDrawerView  : Live expression evaluator powered by CalcEngine
 *  - NumPadDrawerView      : Ergonomic mechanical numeric/PIN/phone keypad
 *  - SnippetsDrawerView    : Quick-reply macros & reusable text templates
 *  - SymbolsDrawerView     : 7-category curated Unicode symbol palette
 *  - FontStylesDrawerView  : Live 8-style Unicode font transformer selector
 */
public class KeyboardToolsDrawers {

    public interface EditActionListener {
        void onAction(String action, boolean selectMode);
    }

    public interface StringCallback {
        void accept(String s);
    }

    private static int dp(Context c, float v) {
        return (int) (v * c.getResources().getDisplayMetrics().density);
    }

    private static float dpf(Context c, float v) {
        return v * c.getResources().getDisplayMetrics().density;
    }

    private static boolean isLand(Context c) {
        return c.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
    }

    private static int drawerH(Context c, Prefs prefs) {
        return TypewriterKeyView.recommendedHeightPx(c, prefs, false);
    }

    private static void syncHeight(View v, Prefs prefs) {
        int target = drawerH(v.getContext(), prefs);
        android.view.ViewGroup.LayoutParams lp = v.getLayoutParams();
        if (lp == null) {
            v.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, target));
        } else if (lp.height != target) {
            lp.height = target;
            v.setLayoutParams(lp);
        }
    }

    private static TextView makeHeaderBtn(Context ctx, String label, Runnable onClick) {
        TextView b = new TextView(ctx);
        b.setText(label);
        b.setTextSize(12f);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setGravity(Gravity.CENTER);
        b.setSingleLine(true);
        b.setPadding(dp(ctx, 10), dp(ctx, 4), dp(ctx, 10), dp(ctx, 4));
        b.setOnClickListener(v -> onClick.run());
        return b;
    }

    private static void styleHeaderBtn(Context ctx, TextView b, TypewriterTheme t, boolean accent) {
        if (accent) {
            b.setTextColor(t.accentInk);
            b.setBackground(KeyboardDrawers.roundBg(t.accentSoft, t.accent, dp(ctx, 1), dpf(ctx, 8)));
        } else {
            b.setTextColor(t.text);
            b.setBackground(KeyboardDrawers.roundBg(t.drawerCard, t.drawerBorder, dp(ctx, 1), dpf(ctx, 8)));
        }
    }

    private static void addHeaderBar(LinearLayout parent, Context ctx, TextView back, TextView title, View right) {
        boolean land = isLand(ctx);
        LinearLayout header = new LinearLayout(ctx);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(ctx, 10), dp(ctx, land ? 4 : 7), dp(ctx, 10), dp(ctx, land ? 3 : 6));
        header.addView(back);
        header.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        if (right != null) header.addView(right);
        parent.addView(header);
    }

    // -------------------------------------------------------------
    // 1. Tools Hub Control Center
    // -------------------------------------------------------------
    public static class ToolsHubDrawerView extends LinearLayout {
        private final Prefs prefs;
        private final StringCallback onTool;
        private final TextView backBtn, titleTv, badgeTv;
        private final LinearLayout gridWrap;

        public ToolsHubDrawerView(Context ctx, Prefs prefs, StringCallback onTool, Runnable onClose) {
            super(ctx);
            this.prefs = prefs;
            this.onTool = onTool;
            setOrientation(VERTICAL);
            setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, drawerH(ctx, prefs)));

            backBtn = makeHeaderBtn(ctx, "← Keys", onClose);
            titleTv = new TextView(ctx);
            titleTv.setText("Tools & Power-Ups");
            titleTv.setTextSize(13f);
            titleTv.setTypeface(Typeface.DEFAULT_BOLD);
            titleTv.setPadding(dp(ctx, 10), 0, 0, 0);

            badgeTv = new TextView(ctx);
            badgeTv.setTextSize(10.5f);
            badgeTv.setTypeface(Typeface.DEFAULT_BOLD);
            badgeTv.setPadding(dp(ctx, 8), dp(ctx, 3), dp(ctx, 8), dp(ctx, 3));

            addHeaderBar(this, ctx, backBtn, titleTv, badgeTv);

            ScrollView scroll = new ScrollView(ctx);
            gridWrap = new LinearLayout(ctx);
            gridWrap.setOrientation(VERTICAL);
            scroll.addView(gridWrap);
            addView(scroll, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
            refresh();
        }

        public void refresh() {
            syncHeight(this, prefs);
            Context ctx = getContext();
            boolean land = isLand(ctx);
            TypewriterTheme t = prefs.getTheme();
            setBackgroundColor(t.drawerBg);
            styleHeaderBtn(ctx, backBtn, t, false);
            titleTv.setTextColor(t.text);

            String oh = prefs.getOneHandedMode();
            boolean inc = prefs.isIncognitoMode();
            boolean split = prefs.isSplitLandscape();
            boolean numRow = prefs.isNumberRowEnabled();
            String font = prefs.getFancyFont();

            if (inc) {
                badgeTv.setText("🕵 Incognito ON");
                badgeTv.setTextColor(Color.WHITE);
                badgeTv.setBackground(KeyboardDrawers.roundBg(Color.parseColor("#4F46E5"), 0, 0, dpf(ctx, 10)));
            } else {
                badgeTv.setText("v2.8.1");
                badgeTv.setTextColor(t.accentInk);
                badgeTv.setBackground(KeyboardDrawers.roundBg(t.accentSoft, t.accent, dp(ctx, 1), dpf(ctx, 10)));
            }

            gridWrap.setPadding(dp(ctx, 8), dp(ctx, land ? 2 : 4), dp(ctx, 8), dp(ctx, land ? 4 : 8));
            gridWrap.removeAllViews();

            LocalAiEngine ai = LocalAiEngine.getInstance(ctx);
            boolean aiReady = ai.isReady();
            String aiSub = aiReady ? ("Ready · " + ai.getActiveBackendLabel()) : (ai.hasImportedModel() ? "Local LLM" : "Import Model");
            String[][] tiles = {
                {"ai", "✨", "AI Write", aiSub, String.valueOf(aiReady)},
                {"textedit", "✛", "Cursor Pad", "D-Pad & Edit", "false"},
                {"calc", "∑=", "Calculator", "Live Math", "false"},
                {"numpad", "123", "NumPad", "PIN & Numbers", "false"},
                {"snippets", "⚡", "Snippets", "Quick Macros", "false"},
                {"symbols", "Ω₹", "Symbols", "Math & Currency", "false"},
                {"fonts", "𝐀𝒶", "Font Styles", FancyTextEngine.styleLabel(font), String.valueOf(!"normal".equals(font))},
                {"ghost", "👻", "Kaomoji", "Stamps & Bell", "false"},
                {"languages", "🌐", "Languages", KeyboardLayouts.byCode(prefs.getActiveLang()).shortCode + " · 18 total", "false"},
                {"onehanded", "🤏", "One-Handed", "off".equals(oh) ? "Off" : ("left".equals(oh) ? "Left Side" : "Right Side"), String.valueOf(!"off".equals(oh))},
                {"split", "⇿", "Split Deck", split ? "ON (Landscape)" : "Off", String.valueOf(split)},
                {"numrow", "1-0", "Number Row", numRow ? "Shown" : "Hidden", String.valueOf(numRow)},
                {"incognito", "🕵", "Incognito", inc ? "Private ON" : "Off", String.valueOf(inc)},
                {"themes", "🎨", "Settings", TypewriterTheme.ALL.size() + " Themes & FX", "false"}
            };

            int cols = land ? 4 : 3;
            int padV = dp(ctx, land ? 6 : 10);
            for (int i = 0; i < tiles.length; i += cols) {
                LinearLayout row = new LinearLayout(ctx);
                row.setOrientation(HORIZONTAL);
                for (int c = 0; c < cols; c++) {
                    int idx = i + c;
                    LayoutParams lp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
                    if (c < cols - 1) lp.setMarginEnd(dp(ctx, 5));
                    if (idx >= tiles.length) {
                        row.addView(new View(ctx), lp);
                        continue;
                    }
                    final String id = tiles[idx][0];
                    String icon = tiles[idx][1];
                    String label = tiles[idx][2];
                    String sub = tiles[idx][3];
                    boolean active = "true".equals(tiles[idx][4]);

                    LinearLayout card = new LinearLayout(ctx);
                    card.setOrientation(VERTICAL);
                    card.setGravity(Gravity.CENTER);
                    int fill = active ? ("incognito".equals(id) ? 0x264F46E5 : t.accentSoft) : t.drawerCard;
                    int stroke = active ? ("incognito".equals(id) ? Color.parseColor("#6366F1") : t.accent) : t.drawerBorder;
                    card.setBackground(KeyboardDrawers.roundBg(fill, stroke, dp(ctx, active ? 1.5f : 1f), dpf(ctx, 11)));
                    card.setPadding(dp(ctx, 4), padV, dp(ctx, 4), padV);
                    card.setOnClickListener(v -> onTool.accept(id));

                    TextView ic = new TextView(ctx);
                    ic.setText(icon);
                    ic.setTextSize(land ? 15f : 17f);
                    ic.setTypeface(Typeface.DEFAULT_BOLD);
                    ic.setGravity(Gravity.CENTER);
                    ic.setTextColor(active ? ("incognito".equals(id) ? Color.parseColor("#6366F1") : t.accentInk) : t.text);

                    TextView nm = new TextView(ctx);
                    nm.setText(label);
                    nm.setTextSize(land ? 10.5f : 11f);
                    nm.setTypeface(Typeface.DEFAULT_BOLD);
                    nm.setSingleLine(true);
                    nm.setEllipsize(TextUtils.TruncateAt.END);
                    nm.setTextColor(active ? ("incognito".equals(id) ? Color.parseColor("#6366F1") : t.accentInk) : t.text);

                    TextView sb = new TextView(ctx);
                    sb.setText(sub);
                    sb.setTextSize(9f);
                    sb.setSingleLine(true);
                    sb.setEllipsize(TextUtils.TruncateAt.END);
                    sb.setTextColor(t.muted);

                    card.addView(ic);
                    card.addView(nm);
                    card.addView(sb);
                    row.addView(card, lp);
                }
                LayoutParams rLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                rLp.bottomMargin = dp(ctx, land ? 4 : 6);
                gridWrap.addView(row, rLp);
            }
        }
    }

    // -------------------------------------------------------------
    // 2. Cursor & Text Edit D-Pad Drawer
    // -------------------------------------------------------------
    public static class TextEditDrawerView extends LinearLayout {
        private final Prefs prefs;
        private final EditActionListener onAction;
        private final TextView backBtn, titleTv, selectBtn;
        private final LinearLayout body;
        private boolean selectMode = false;

        public TextEditDrawerView(Context ctx, Prefs prefs, EditActionListener onAction, Runnable onClose) {
            super(ctx);
            this.prefs = prefs;
            this.onAction = onAction;
            setOrientation(VERTICAL);
            setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, drawerH(ctx, prefs)));

            backBtn = makeHeaderBtn(ctx, "← Keys", onClose);
            titleTv = new TextView(ctx);
            titleTv.setText("Cursor & Edit");
            titleTv.setTextSize(13f);
            titleTv.setTypeface(Typeface.DEFAULT_BOLD);
            titleTv.setPadding(dp(ctx, 10), 0, 0, 0);

            selectBtn = makeHeaderBtn(ctx, "Select: OFF", () -> {
                selectMode = !selectMode;
                refresh();
            });
            addHeaderBar(this, ctx, backBtn, titleTv, selectBtn);

            body = new LinearLayout(ctx);
            body.setOrientation(HORIZONTAL);
            addView(body, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
            refresh();
        }

        public boolean isSelectMode() { return selectMode; }

        public void refresh() {
            syncHeight(this, prefs);
            Context ctx = getContext();
            boolean land = isLand(ctx);
            TypewriterTheme t = prefs.getTheme();
            setBackgroundColor(t.drawerBg);
            styleHeaderBtn(ctx, backBtn, t, false);
            titleTv.setTextColor(t.text);
            selectBtn.setText("Select: " + (selectMode ? "ON" : "OFF"));
            styleHeaderBtn(ctx, selectBtn, t, selectMode);

            body.removeAllViews();
            body.setOrientation(VERTICAL);
            body.setPadding(dp(ctx, 8), dp(ctx, land ? 2 : 5), dp(ctx, 8), dp(ctx, land ? 5 : 8));

            // Top: Interactive Touch Trackpad Surface (slide left/right/up/down to glide the cursor!)
            TextView pad = new TextView(ctx);
            pad.setText("◁   Slide here to move cursor   ▷");
            pad.setTextSize(land ? 10f : 11f);
            pad.setTypeface(Typeface.DEFAULT_BOLD);
            pad.setGravity(Gravity.CENTER);
            pad.setTextColor(t.accentInk);
            pad.setBackground(KeyboardDrawers.roundBg(t.accentSoft, t.accent, dp(ctx, 1.2f), dpf(ctx, 11)));
            final float stepX = dpf(ctx, 10f), stepY = dpf(ctx, 22f);
            final float[] lastXY = new float[2];
            pad.setOnTouchListener((v, ev) -> {
                switch (ev.getActionMasked()) {
                    case android.view.MotionEvent.ACTION_DOWN:
                        lastXY[0] = ev.getX();
                        lastXY[1] = ev.getY();
                        v.getParent().requestDisallowInterceptTouchEvent(true);
                        pad.setText("●  Tracking cursor…  ●");
                        return true;
                    case android.view.MotionEvent.ACTION_MOVE: {
                        float dx = ev.getX() - lastXY[0];
                        float dy = ev.getY() - lastXY[1];
                        if (Math.abs(dx) >= stepX) {
                            int steps = (int) (dx / stepX);
                            lastXY[0] += steps * stepX;
                            String act = steps > 0 ? "right" : "left";
                            int cnt = Math.min(6, Math.abs(steps));
                            for (int i = 0; i < cnt; i++) onAction.onAction(act, selectMode);
                        }
                        if (Math.abs(dy) >= stepY) {
                            int steps = (int) (dy / stepY);
                            lastXY[1] += steps * stepY;
                            onAction.onAction(steps > 0 ? "down" : "up", selectMode);
                        }
                        return true;
                    }
                    case android.view.MotionEvent.ACTION_UP:
                    case android.view.MotionEvent.ACTION_CANCEL:
                        pad.setText("◁   Slide here to move cursor   ▷");
                        return true;
                }
                return false;
            });
            LayoutParams trackLp = new LayoutParams(LayoutParams.MATCH_PARENT, dp(ctx, land ? 30 : 38));
            trackLp.bottomMargin = dp(ctx, land ? 4 : 6);
            body.addView(pad, trackLp);

            LinearLayout cols = new LinearLayout(ctx);
            cols.setOrientation(HORIZONTAL);

            // Left: Mechanical 3x3 D-Pad
            LinearLayout dpad = new LinearLayout(ctx);
            dpad.setOrientation(VERTICAL);
            String[][] padGrid = {
                {"home", "⇤", "up", "↑", "end", "⇥"},
                {"left", "←", "selall", "ALL", "right", "→"},
                {"undo", "↶", "down", "↓", "redo", "↷"}
            };
            for (int r = 0; r < 3; r++) {
                LinearLayout row = new LinearLayout(ctx);
                row.setOrientation(HORIZONTAL);
                for (int c = 0; c < 3; c++) {
                    String act = padGrid[r][c * 2];
                    String lbl = padGrid[r][c * 2 + 1];
                    boolean isArrow = "up".equals(act) || "down".equals(act) || "left".equals(act) || "right".equals(act);
                    TextView k = padKey(ctx, t, lbl, isArrow, isArrow ? 17f : 12f, () -> onAction.onAction(act, selectMode));
                    LayoutParams kp = new LayoutParams(0, LayoutParams.MATCH_PARENT, 1f);
                    if (c < 2) kp.setMarginEnd(dp(ctx, 5));
                    row.addView(k, kp);
                }
                LayoutParams rp = new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f);
                if (r < 2) rp.bottomMargin = dp(ctx, 5);
                dpad.addView(row, rp);
            }

            // Right: Clipboard & Delete Actions
            LinearLayout rightCol = new LinearLayout(ctx);
            rightCol.setOrientation(VERTICAL);
            String[][] acts = {
                {"cut", "✂ Cut", "copy", "Copy"},
                {"paste", "Paste", "delword", "⌫ Word"},
                {"bs", "⌫ Char", "enter", "↵ Enter"}
            };
            for (int r = 0; r < 3; r++) {
                LinearLayout row = new LinearLayout(ctx);
                row.setOrientation(HORIZONTAL);
                for (int c = 0; c < 2; c++) {
                    String act = acts[r][c * 2];
                    String lbl = acts[r][c * 2 + 1];
                    boolean accent = "paste".equals(act) || "delword".equals(act);
                    TextView k = padKey(ctx, t, lbl, accent, land ? 11f : 11.5f, () -> onAction.onAction(act, selectMode));
                    LayoutParams kp = new LayoutParams(0, LayoutParams.MATCH_PARENT, 1f);
                    if (c == 0) kp.setMarginEnd(dp(ctx, 5));
                    row.addView(k, kp);
                }
                LayoutParams rp = new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f);
                if (r < 2) rp.bottomMargin = dp(ctx, 5);
                rightCol.addView(row, rp);
            }

            LayoutParams lp1 = new LayoutParams(0, LayoutParams.MATCH_PARENT, 1.15f);
            lp1.setMarginEnd(dp(ctx, 8));
            cols.addView(dpad, lp1);
            cols.addView(rightCol, new LayoutParams(0, LayoutParams.MATCH_PARENT, 1f));
            body.addView(cols, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
        }

        private TextView padKey(Context ctx, TypewriterTheme t, String label, boolean accent, float sizeSp, Runnable click) {
            TextView tv = new TextView(ctx);
            tv.setText(label);
            tv.setTextSize(sizeSp);
            tv.setTypeface(Typeface.DEFAULT_BOLD);
            tv.setGravity(Gravity.CENTER);
            tv.setSingleLine(true);
            tv.setTextColor(accent ? t.accentInk : t.text);
            tv.setBackground(KeyboardDrawers.roundBg(accent ? t.accentSoft : t.drawerCard, accent ? t.accent : t.drawerBorder, dp(ctx, 1), dpf(ctx, 10)));
            tv.setOnClickListener(v -> click.run());
            return tv;
        }
    }

    // -------------------------------------------------------------
    // 3. Inline Mechanical Calculator Drawer
    // -------------------------------------------------------------
    public static class CalculatorDrawerView extends LinearLayout {
        private final Prefs prefs;
        private final StringCallback onInsert;
        private final TextView backBtn, titleTv, exprTv, resTv;
        private final LinearLayout displayBox, grid;
        private String expr = "";
        private String liveAns = "";

        public CalculatorDrawerView(Context ctx, Prefs prefs, StringCallback onInsert, Runnable onClose) {
            super(ctx);
            this.prefs = prefs;
            this.onInsert = onInsert;
            setOrientation(VERTICAL);
            setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, drawerH(ctx, prefs)));

            backBtn = makeHeaderBtn(ctx, "← Keys", onClose);
            titleTv = new TextView(ctx);
            titleTv.setText("Calculator");
            titleTv.setTextSize(13f);
            titleTv.setTypeface(Typeface.DEFAULT_BOLD);
            titleTv.setPadding(dp(ctx, 10), 0, 0, 0);

            TextView clrBtn = makeHeaderBtn(ctx, "Clear", () -> {
                expr = "";
                updateDisplay();
            });
            addHeaderBar(this, ctx, backBtn, titleTv, clrBtn);
            clrBtn.setTag("hdr_clr");

            displayBox = new LinearLayout(ctx);
            displayBox.setOrientation(HORIZONTAL);
            displayBox.setGravity(Gravity.CENTER_VERTICAL);
            exprTv = new TextView(ctx);
            exprTv.setTextSize(14f);
            exprTv.setSingleLine(true);
            exprTv.setEllipsize(TextUtils.TruncateAt.START);
            exprTv.setTypeface(Typeface.MONOSPACE);
            resTv = new TextView(ctx);
            resTv.setTextSize(15f);
            resTv.setTypeface(Typeface.DEFAULT_BOLD);
            resTv.setSingleLine(true);
            resTv.setPadding(dp(ctx, 8), 0, 0, 0);
            displayBox.addView(exprTv, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
            displayBox.addView(resTv);

            LayoutParams dLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            dLp.setMargins(dp(ctx, 8), 0, dp(ctx, 8), dp(ctx, 4));
            addView(displayBox, dLp);

            grid = new LinearLayout(ctx);
            grid.setOrientation(VERTICAL);
            addView(grid, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
            refresh();
        }

        private void updateDisplay() {
            TypewriterTheme t = prefs.getTheme();
            liveAns = CalcEngine.evaluate(expr);
            exprTv.setText(expr.isEmpty() ? "Type math expression…" : expr);
            exprTv.setTextColor(expr.isEmpty() ? t.muted : t.text);
            resTv.setText(liveAns.isEmpty() ? "" : "= " + liveAns);
            resTv.setTextColor(t.accentInk);
        }

        public void refresh() {
            syncHeight(this, prefs);
            Context ctx = getContext();
            boolean land = isLand(ctx);
            TypewriterTheme t = prefs.getTheme();
            setBackgroundColor(t.drawerBg);
            styleHeaderBtn(ctx, backBtn, t, false);
            titleTv.setTextColor(t.text);
            View clr = findViewWithTag("hdr_clr");
            if (clr instanceof TextView) styleHeaderBtn(ctx, (TextView) clr, t, false);

            displayBox.setBackground(KeyboardDrawers.roundBg(t.drawerCard, t.drawerBorder, dp(ctx, 1), dpf(ctx, 9)));
            displayBox.setPadding(dp(ctx, 10), dp(ctx, land ? 4 : 7), dp(ctx, 10), dp(ctx, land ? 4 : 7));
            updateDisplay();

            grid.setPadding(dp(ctx, 8), 0, dp(ctx, 8), dp(ctx, land ? 4 : 8));
            grid.removeAllViews();

            // Compact Scientific row: √, π, sin, cos, tan, log, ln
            String[] sciKeys = {"√", "π", "sin(", "cos(", "tan(", "log(", "ln("};
            LinearLayout sciRow = new LinearLayout(ctx);
            sciRow.setOrientation(HORIZONTAL);
            for (int c = 0; c < sciKeys.length; c++) {
                final String sk = sciKeys[c];
                TextView btn = new TextView(ctx);
                btn.setText(sk.endsWith("(") ? sk.substring(0, sk.length() - 1) : sk);
                btn.setTextSize(land ? 10.5f : 11.5f);
                btn.setTypeface(Typeface.DEFAULT_BOLD);
                btn.setGravity(Gravity.CENTER);
                btn.setTextColor(t.accentInk);
                btn.setBackground(KeyboardDrawers.roundBg(t.accentSoft, t.drawerBorder, dp(ctx, 1), dpf(ctx, 7)));
                btn.setOnClickListener(v -> {
                    expr += sk;
                    updateDisplay();
                });
                LayoutParams lp = new LayoutParams(0, LayoutParams.MATCH_PARENT, 1f);
                if (c < sciKeys.length - 1) lp.setMarginEnd(dp(ctx, 3));
                sciRow.addView(btn, lp);
            }
            LayoutParams srp = new LayoutParams(LayoutParams.MATCH_PARENT, 0, 0.78f);
            srp.bottomMargin = dp(ctx, 4);
            grid.addView(sciRow, srp);

            String[][] rows = {
                {"7", "8", "9", "÷", "⌫"},
                {"4", "5", "6", "×", "^"},
                {"1", "2", "3", "−", "("},
                {"0", ".", "%", "+", ")"}
            };
            for (int r = 0; r < rows.length; r++) {
                LinearLayout row = new LinearLayout(ctx);
                row.setOrientation(HORIZONTAL);
                for (int c = 0; c < rows[r].length; c++) {
                    final String k = rows[r][c];
                    boolean isOp = c >= 3;
                    TextView btn = new TextView(ctx);
                    btn.setText(k);
                    btn.setTextSize(land ? 13.5f : 15f);
                    btn.setTypeface(Typeface.DEFAULT_BOLD);
                    btn.setGravity(Gravity.CENTER);
                    btn.setTextColor(isOp ? t.accentInk : t.text);
                    btn.setBackground(KeyboardDrawers.roundBg(isOp ? t.accentSoft : t.drawerCard, isOp ? t.accent : t.drawerBorder, dp(ctx, 1), dpf(ctx, 8)));
                    btn.setOnClickListener(v -> {
                        if ("⌫".equals(k)) {
                            if (!expr.isEmpty()) expr = expr.substring(0, expr.length() - 1);
                        } else {
                            expr += k;
                        }
                        updateDisplay();
                    });
                    LayoutParams lp = new LayoutParams(0, LayoutParams.MATCH_PARENT, 1f);
                    if (c < rows[r].length - 1) lp.setMarginEnd(dp(ctx, 4));
                    row.addView(btn, lp);
                }
                LayoutParams rp = new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f);
                rp.bottomMargin = dp(ctx, 4);
                grid.addView(row, rp);
            }

            // Action row: Insert Answer / Insert Full Equation
            LinearLayout actRow = new LinearLayout(ctx);
            actRow.setOrientation(HORIZONTAL);
            TextView insEq = new TextView(ctx);
            insEq.setText("Insert Expr = Ans");
            insEq.setTextSize(land ? 11f : 12f);
            insEq.setTypeface(Typeface.DEFAULT_BOLD);
            insEq.setGravity(Gravity.CENTER);
            insEq.setTextColor(t.text);
            insEq.setBackground(KeyboardDrawers.roundBg(t.drawerCard, t.drawerBorder, dp(ctx, 1), dpf(ctx, 9)));
            insEq.setOnClickListener(v -> {
                if (!liveAns.isEmpty()) onInsert.accept(expr + " = " + liveAns);
                else if (!expr.isEmpty()) onInsert.accept(expr);
            });

            TextView insAns = new TextView(ctx);
            insAns.setText("Insert Answer =");
            insAns.setTextSize(land ? 11f : 12f);
            insAns.setTypeface(Typeface.DEFAULT_BOLD);
            insAns.setGravity(Gravity.CENTER);
            insAns.setTextColor(Color.WHITE);
            insAns.setBackground(KeyboardDrawers.roundBg(t.accent, 0, 0, dpf(ctx, 9)));
            insAns.setOnClickListener(v -> {
                if (!liveAns.isEmpty()) onInsert.accept(liveAns);
                else if (!expr.isEmpty()) onInsert.accept(expr);
            });

            LayoutParams l1 = new LayoutParams(0, LayoutParams.MATCH_PARENT, 1f);
            l1.setMarginEnd(dp(ctx, 5));
            actRow.addView(insEq, l1);
            actRow.addView(insAns, new LayoutParams(0, LayoutParams.MATCH_PARENT, 1.1f));
            grid.addView(actRow, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 0.9f));
        }
    }

    // -------------------------------------------------------------
    // 4. Dedicated Mechanical NumPad Drawer (auto-opened for PIN/Phone/Number!)
    // -------------------------------------------------------------
    public static class NumPadDrawerView extends LinearLayout {
        private final Prefs prefs;
        private final StringCallback onChar;
        private final Runnable onBackspace, onSpace, onEnter;
        private final TextView backBtn, titleTv, hintTv;
        private final LinearLayout grid;

        public NumPadDrawerView(Context ctx, Prefs prefs, StringCallback onChar,
                                Runnable onBackspace, Runnable onSpace, Runnable onEnter, Runnable onClose) {
            super(ctx);
            this.prefs = prefs;
            this.onChar = onChar;
            this.onBackspace = onBackspace;
            this.onSpace = onSpace;
            this.onEnter = onEnter;
            setOrientation(VERTICAL);
            setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, drawerH(ctx, prefs)));

            backBtn = makeHeaderBtn(ctx, "ABC", onClose);
            titleTv = new TextView(ctx);
            titleTv.setText("NumPad");
            titleTv.setTextSize(13f);
            titleTv.setTypeface(Typeface.DEFAULT_BOLD);
            titleTv.setPadding(dp(ctx, 10), 0, 0, 0);

            hintTv = new TextView(ctx);
            hintTv.setText("Phone · PIN · Math");
            hintTv.setTextSize(10.5f);

            addHeaderBar(this, ctx, backBtn, titleTv, hintTv);

            grid = new LinearLayout(ctx);
            grid.setOrientation(VERTICAL);
            addView(grid, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
            refresh();
        }

        public void refresh() {
            syncHeight(this, prefs);
            Context ctx = getContext();
            boolean land = isLand(ctx);
            TypewriterTheme t = prefs.getTheme();
            setBackgroundColor(t.drawerBg);
            styleHeaderBtn(ctx, backBtn, t, false);
            titleTv.setTextColor(t.text);
            hintTv.setTextColor(t.muted);

            grid.setPadding(dp(ctx, 8), dp(ctx, 1), dp(ctx, 8), dp(ctx, land ? 4 : 8));
            grid.removeAllViews();

            String[][] rows = {
                {"+", "1", "2", "3", "⌫"},
                {"-", "4", "5", "6", "Space"},
                {"*", "7", "8", "9", ","},
                {"#", "(", "0", ".", "↵"}
            };
            TypewriterTheme.BackspaceAccent bs = prefs.getBsAccent();
            boolean customBs = !"classic".equals(prefs.getBsAccentId()) || "ivory".equals(t.id);

            for (int r = 0; r < rows.length; r++) {
                LinearLayout row = new LinearLayout(ctx);
                row.setOrientation(HORIZONTAL);
                for (int c = 0; c < rows[r].length; c++) {
                    final String k = rows[r][c];
                    boolean isDigit = k.length() == 1 && k.charAt(0) >= '0' && k.charAt(0) <= '9';
                    boolean isBs = "⌫".equals(k);
                    boolean isEnter = "↵".equals(k);
                    boolean isAux = !isDigit && !isBs && !isEnter;

                    TextView btn = new TextView(ctx);
                    btn.setText("Space".equals(k) ? "␣" : k);
                    btn.setTextSize(isDigit ? (land ? 16f : 20f) : (land ? 13.5f : 15f));
                    btn.setTypeface(Typeface.create(isDigit ? Typeface.SERIF : Typeface.DEFAULT, Typeface.BOLD));
                    btn.setGravity(Gravity.CENTER);

                    if (isBs) {
                        btn.setTextColor(customBs ? bs.ink : t.bsInk);
                        btn.setBackground(KeyboardDrawers.roundBg(customBs ? bs.mid : t.bsMid, 0, 0, dpf(ctx, 10)));
                    } else if (isEnter) {
                        btn.setTextColor(Color.WHITE);
                        btn.setBackground(KeyboardDrawers.roundBg(t.accent, 0, 0, dpf(ctx, 10)));
                    } else if (isAux) {
                        btn.setTextColor(t.accentInk);
                        btn.setBackground(KeyboardDrawers.roundBg(t.accentSoft, t.accent, dp(ctx, 1), dpf(ctx, 10)));
                    } else {
                        btn.setTextColor(t.keyInk);
                        btn.setBackground(KeyboardDrawers.roundBg(t.capCenter, t.rimMid, dp(ctx, 1.5f), dpf(ctx, 12)));
                    }

                    btn.setOnClickListener(v -> {
                        if (isBs) onBackspace.run();
                        else if ("Space".equals(k)) onSpace.run();
                        else if (isEnter) onEnter.run();
                        else onChar.accept(k);
                    });

                    LayoutParams lp = new LayoutParams(0, LayoutParams.MATCH_PARENT, isDigit ? 1.25f : 1f);
                    if (c < rows[r].length - 1) lp.setMarginEnd(dp(ctx, 5));
                    row.addView(btn, lp);
                }
                LayoutParams rp = new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f);
                if (r < rows.length - 1) rp.bottomMargin = dp(ctx, 5);
                grid.addView(row, rp);
            }
        }
    }

    // -------------------------------------------------------------
    // 5. Snippets & Quick Replies Drawer
    // -------------------------------------------------------------
    public static class SnippetsDrawerView extends LinearLayout {
        private final Prefs prefs;
        private final StringCallback onInsert;
        private final Runnable onSaveCurrent;
        private final TextView backBtn, titleTv, addBtn;
        private final LinearLayout listWrap;

        public SnippetsDrawerView(Context ctx, Prefs prefs, StringCallback onInsert, Runnable onSaveCurrent, Runnable onClose) {
            super(ctx);
            this.prefs = prefs;
            this.onInsert = onInsert;
            this.onSaveCurrent = onSaveCurrent;
            setOrientation(VERTICAL);
            setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, drawerH(ctx, prefs)));

            backBtn = makeHeaderBtn(ctx, "← Keys", onClose);
            titleTv = new TextView(ctx);
            titleTv.setText("Quick Snippets");
            titleTv.setTextSize(13f);
            titleTv.setTypeface(Typeface.DEFAULT_BOLD);
            titleTv.setPadding(dp(ctx, 10), 0, 0, 0);

            addBtn = makeHeaderBtn(ctx, "+ Save Text", () -> {
                onSaveCurrent.run();
                refresh();
            });
            addHeaderBar(this, ctx, backBtn, titleTv, addBtn);

            ScrollView scroll = new ScrollView(ctx);
            listWrap = new LinearLayout(ctx);
            listWrap.setOrientation(VERTICAL);
            scroll.addView(listWrap);
            addView(scroll, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
            refresh();
        }

        public void refresh() {
            syncHeight(this, prefs);
            Context ctx = getContext();
            boolean land = isLand(ctx);
            TypewriterTheme t = prefs.getTheme();
            setBackgroundColor(t.drawerBg);
            styleHeaderBtn(ctx, backBtn, t, false);
            titleTv.setTextColor(t.text);
            styleHeaderBtn(ctx, addBtn, t, true);

            listWrap.setPadding(dp(ctx, 10), dp(ctx, land ? 2 : 5), dp(ctx, 10), dp(ctx, land ? 5 : 10));
            listWrap.removeAllViews();

            // 1-tap Date & Time quick-insert strip (Roadmap §9.2)
            LinearLayout dtRow = new LinearLayout(ctx);
            dtRow.setOrientation(HORIZONTAL);
            String[] dtLabels = {"📅 Date", "🕒 Time", "🗓 Now", "ISO"};
            String[] dtTokens = {"{date}", "{time}", "{datetime}", "{iso}"};
            for (int d = 0; d < dtLabels.length; d++) {
                final String tok = dtTokens[d];
                TextView chip = new TextView(ctx);
                chip.setText(dtLabels[d]);
                chip.setTextSize(land ? 10.5f : 11f);
                chip.setTypeface(Typeface.DEFAULT_BOLD);
                chip.setGravity(Gravity.CENTER);
                chip.setSingleLine(true);
                chip.setTextColor(t.accentInk);
                chip.setBackground(KeyboardDrawers.roundBg(t.accentSoft, t.accent, dp(ctx, 1), dpf(ctx, 9)));
                chip.setPadding(dp(ctx, 4), dp(ctx, land ? 5 : 7), dp(ctx, 4), dp(ctx, land ? 5 : 7));
                chip.setOnClickListener(v -> onInsert.accept(Prefs.resolveExpansionVars(tok)));
                LayoutParams dlp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
                if (d < dtLabels.length - 1) dlp.setMarginEnd(dp(ctx, 5));
                dtRow.addView(chip, dlp);
            }
            LayoutParams dtrp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            dtrp.bottomMargin = dp(ctx, 7);
            listWrap.addView(dtRow, dtrp);

            List<String> list = prefs.getSnippets();
            if (list.isEmpty()) {
                TextView empty = new TextView(ctx);
                empty.setText("Type or select a message, then tap + Save Text to store reusable replies.");
                empty.setTextSize(12f);
                empty.setGravity(Gravity.CENTER);
                empty.setTextColor(t.muted);
                empty.setPadding(dp(ctx, 16), dp(ctx, 28), dp(ctx, 16), dp(ctx, 28));
                listWrap.addView(empty);
                return;
            }
            for (int i = 0; i < list.size(); i++) {
                final String sn = list.get(i);
                LinearLayout row = new LinearLayout(ctx);
                row.setOrientation(HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setBackground(KeyboardDrawers.roundBg(t.drawerCard, t.drawerBorder, dp(ctx, 1), dpf(ctx, 10)));
                row.setPadding(dp(ctx, 10), dp(ctx, land ? 6 : 9), dp(ctx, 6), dp(ctx, land ? 6 : 9));

                TextView txt = new TextView(ctx);
                txt.setText(sn);
                txt.setTextSize(12f);
                txt.setMaxLines(2);
                txt.setEllipsize(TextUtils.TruncateAt.END);
                txt.setTextColor(t.text);
                txt.setOnClickListener(v -> onInsert.accept(sn));

                TextView del = new TextView(ctx);
                del.setText("✕");
                del.setTextSize(12.5f);
                del.setTextColor(t.muted);
                del.setPadding(dp(ctx, 8), dp(ctx, 4), dp(ctx, 8), dp(ctx, 4));
                del.setOnClickListener(v -> {
                    List<String> copy = new ArrayList<>(prefs.getSnippets());
                    copy.remove(sn);
                    prefs.saveSnippets(copy);
                    refresh();
                });

                row.addView(txt, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
                row.addView(del);
                LayoutParams rp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                rp.bottomMargin = dp(ctx, 5);
                listWrap.addView(row, rp);
            }
        }
    }

    // -------------------------------------------------------------
    // 6. Extended Unicode Symbols Palette
    // -------------------------------------------------------------
    public static class SymbolsDrawerView extends LinearLayout {
        private static final Map<String, String[]> CATS = new LinkedHashMap<>();
        static {
            CATS.put("Math", new String[]{"±", "≠", "≤", "≥", "≈", "≡", "×", "÷", "√", "∛", "π", "∞", "∑", "∏", "∆", "∂", "∫", "°", "‰", "%", "∠", "⊥", "∈", "∉"});
            CATS.put("Currency", new String[]{"₹", "$", "€", "£", "¥", "₿", "¢", "₩", "₽", "₺", "₫", "₱", "฿", "₪", "₴", "₦", "₡", "₲"});
            CATS.put("Arrows", new String[]{"→", "←", "↑", "↓", "↔", "↕", "⇄", "⇅", "↗", "↘", "↙", "↖", "⇒", "⇐", "⇔", "↵", "↺", "↻", "➔", "➜"});
            CATS.put("Shapes", new String[]{"★", "☆", "•", "◦", "✦", "✧", "▸", "▾", "▪", "▫", "◆", "◇", "●", "○", "✓", "✔", "✕", "✖", "♠", "♥", "♦", "♣", "♪", "♫"});
            CATS.put("Fractions", new String[]{"½", "⅓", "⅔", "¼", "¾", "⅕", "⅖", "⅗", "⅘", "⅙", "⅚", "⅛", "⅜", "⅝", "⅞"});
            CATS.put("Quotes", new String[]{"—", "–", "…", "«", "»", "“", "”", "‘", "’", "„", "‚", "‹", "›", "¡", "¿", "§", "¶", "†", "‡", "№"});
            CATS.put("Super/Sub", new String[]{"⁰", "¹", "²", "³", "⁴", "⁵", "⁶", "⁷", "⁸", "⁹", "⁺", "⁻", "₀", "₁", "₂", "₃", "₄", "₅", "₆", "₇", "₈", "₉", "™", "®", "©"});
        }

        private final Prefs prefs;
        private final StringCallback onInsert;
        private final TextView backBtn, titleTv;
        private final LinearLayout tabRow, gridWrap;
        private String activeCat = "Math";

        public SymbolsDrawerView(Context ctx, Prefs prefs, StringCallback onInsert, Runnable onClose) {
            super(ctx);
            this.prefs = prefs;
            this.onInsert = onInsert;
            setOrientation(VERTICAL);
            setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, drawerH(ctx, prefs)));

            backBtn = makeHeaderBtn(ctx, "← Keys", onClose);
            titleTv = new TextView(ctx);
            titleTv.setText("Unicode Symbols");
            titleTv.setTextSize(13f);
            titleTv.setTypeface(Typeface.DEFAULT_BOLD);
            titleTv.setPadding(dp(ctx, 10), 0, 0, 0);
            addHeaderBar(this, ctx, backBtn, titleTv, null);

            HorizontalScrollView hs = new HorizontalScrollView(ctx);
            hs.setHorizontalScrollBarEnabled(false);
            tabRow = new LinearLayout(ctx);
            tabRow.setOrientation(HORIZONTAL);
            tabRow.setPadding(dp(ctx, 8), 0, dp(ctx, 8), dp(ctx, 4));
            hs.addView(tabRow);
            addView(hs, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

            ScrollView scroll = new ScrollView(ctx);
            gridWrap = new LinearLayout(ctx);
            gridWrap.setOrientation(VERTICAL);
            scroll.addView(gridWrap);
            addView(scroll, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
            refresh();
        }

        public void refresh() {
            syncHeight(this, prefs);
            Context ctx = getContext();
            boolean land = isLand(ctx);
            TypewriterTheme t = prefs.getTheme();
            setBackgroundColor(t.drawerBg);
            styleHeaderBtn(ctx, backBtn, t, false);
            titleTv.setTextColor(t.text);

            tabRow.removeAllViews();
            for (String cat : CATS.keySet()) {
                boolean sel = cat.equals(activeCat);
                TextView pill = new TextView(ctx);
                pill.setText(cat);
                pill.setTextSize(11f);
                if (sel) pill.setTypeface(Typeface.DEFAULT_BOLD);
                pill.setTextColor(sel ? Color.WHITE : t.text);
                pill.setBackground(KeyboardDrawers.roundBg(sel ? t.accent : t.drawerCard, sel ? t.accent : t.drawerBorder, dp(ctx, 1), dpf(ctx, 11)));
                pill.setPadding(dp(ctx, 9), dp(ctx, 3), dp(ctx, 9), dp(ctx, 3));
                pill.setOnClickListener(v -> { activeCat = cat; refresh(); });
                LayoutParams lp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
                lp.setMarginEnd(dp(ctx, 5));
                tabRow.addView(pill, lp);
            }

            gridWrap.setPadding(dp(ctx, 8), dp(ctx, 2), dp(ctx, 8), dp(ctx, land ? 4 : 8));
            gridWrap.removeAllViews();
            String[] items = CATS.get(activeCat);
            if (items == null) return;
            int cols = land ? 8 : 6;
            int rowH = dp(ctx, land ? 32 : 38);
            for (int i = 0; i < items.length; i += cols) {
                LinearLayout row = new LinearLayout(ctx);
                row.setOrientation(HORIZONTAL);
                for (int c = 0; c < cols; c++) {
                    int idx = i + c;
                    LayoutParams lp = new LayoutParams(0, rowH, 1f);
                    if (c < cols - 1) lp.setMarginEnd(dp(ctx, 4));
                    if (idx >= items.length) {
                        row.addView(new View(ctx), lp);
                        continue;
                    }
                    final String sym = items[idx];
                    TextView cell = new TextView(ctx);
                    cell.setText(sym);
                    cell.setTextSize(land ? 16f : 18f);
                    cell.setGravity(Gravity.CENTER);
                    cell.setTextColor(t.text);
                    cell.setBackground(KeyboardDrawers.roundBg(t.drawerCard, t.drawerBorder, dp(ctx, 1), dpf(ctx, 9)));
                    cell.setOnClickListener(v -> onInsert.accept(sym));
                    row.addView(cell, lp);
                }
                LayoutParams rp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                rp.bottomMargin = dp(ctx, 4);
                gridWrap.addView(row, rp);
            }
        }
    }

    // -------------------------------------------------------------
    // 7. Fancy Unicode Fonts Drawer
    // -------------------------------------------------------------
    public static class FontStylesDrawerView extends LinearLayout {
        private final Prefs prefs;
        private final Runnable onChanged;
        private final TextView backBtn, titleTv, activeBadge;
        private final LinearLayout gridWrap;

        public FontStylesDrawerView(Context ctx, Prefs prefs, Runnable onChanged, Runnable onClose) {
            super(ctx);
            this.prefs = prefs;
            this.onChanged = onChanged;
            setOrientation(VERTICAL);
            setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, drawerH(ctx, prefs)));

            backBtn = makeHeaderBtn(ctx, "← Keys", onClose);
            titleTv = new TextView(ctx);
            titleTv.setText("Font Styles");
            titleTv.setTextSize(13f);
            titleTv.setTypeface(Typeface.DEFAULT_BOLD);
            titleTv.setPadding(dp(ctx, 10), 0, 0, 0);

            activeBadge = makeHeaderBtn(ctx, "Normal", () -> {
                prefs.setFancyFont("normal");
                onChanged.run();
                refresh();
            });
            addHeaderBar(this, ctx, backBtn, titleTv, activeBadge);

            ScrollView scroll = new ScrollView(ctx);
            gridWrap = new LinearLayout(ctx);
            gridWrap.setOrientation(VERTICAL);
            scroll.addView(gridWrap);
            addView(scroll, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
            refresh();
        }

        public void refresh() {
            syncHeight(this, prefs);
            Context ctx = getContext();
            boolean land = isLand(ctx);
            TypewriterTheme t = prefs.getTheme();
            setBackgroundColor(t.drawerBg);
            styleHeaderBtn(ctx, backBtn, t, false);
            titleTv.setTextColor(t.text);

            String cur = prefs.getFancyFont();
            activeBadge.setText(!"normal".equals(cur) ? "Reset Normal" : "Standard");
            styleHeaderBtn(ctx, activeBadge, t, !"normal".equals(cur));

            gridWrap.setPadding(dp(ctx, 10), dp(ctx, land ? 2 : 6), dp(ctx, 10), dp(ctx, land ? 5 : 10));
            gridWrap.removeAllViews();

            int cols = land ? 4 : 2;
            for (int i = 0; i < FancyTextEngine.STYLE_IDS.length; i += cols) {
                LinearLayout row = new LinearLayout(ctx);
                row.setOrientation(HORIZONTAL);
                for (int c = 0; c < cols; c++) {
                    int idx = i + c;
                    LayoutParams lp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
                    if (c < cols - 1) lp.setMarginEnd(dp(ctx, 6));
                    if (idx >= FancyTextEngine.STYLE_IDS.length) {
                        row.addView(new View(ctx), lp);
                        continue;
                    }
                    final String id = FancyTextEngine.STYLE_IDS[idx];
                    boolean sel = id.equals(cur);

                    LinearLayout card = new LinearLayout(ctx);
                    card.setOrientation(VERTICAL);
                    card.setGravity(Gravity.CENTER);
                    card.setBackground(KeyboardDrawers.roundBg(sel ? t.accentSoft : t.drawerCard, sel ? t.accent : t.drawerBorder, dp(ctx, sel ? 1.5f : 1f), dpf(ctx, 11)));
                    card.setPadding(dp(ctx, 8), dp(ctx, land ? 7 : 10), dp(ctx, 8), dp(ctx, land ? 7 : 10));
                    card.setOnClickListener(v -> {
                        prefs.setFancyFont(id);
                        onChanged.run();
                        refresh();
                    });

                    TextView sample = new TextView(ctx);
                    sample.setText(FancyTextEngine.transform("Typewriter", id));
                    sample.setTextSize(land ? 12.5f : 14f);
                    sample.setSingleLine(true);
                    sample.setTextColor(sel ? t.accentInk : t.text);

                    TextView lbl = new TextView(ctx);
                    lbl.setText(FancyTextEngine.STYLE_NAMES[idx] + (sel ? " · Active" : ""));
                    lbl.setTextSize(10f);
                    lbl.setTextColor(sel ? t.accentInk : t.muted);

                    card.addView(sample);
                    card.addView(lbl);
                    row.addView(card, lp);
                }
                LayoutParams rp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                rp.bottomMargin = dp(ctx, 6);
                gridWrap.addView(row, rp);
            }
        }
    }
}
