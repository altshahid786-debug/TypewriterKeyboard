package com.typewriter.keyboard;

import android.content.Context;
import android.graphics.*;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import java.util.*;

public class TypewriterKeyView extends View {
    public enum KeyboardLayer { ABC, NUM, SYM }
    public enum ShiftState { OFF, ONCE, LOCK }

    public interface Listener {
        void onKeyChar(String ch);
        void onBackspace();
        void onSpace();
        void onEnter();
        void onShiftTap();
        void onEmojiTap();
        void onLayerToggle();
        void onSymToggle();
        void onLanguageCycle(int delta);
        void onLanguagePickerTap();
        void onKeyFeedback(String kind);
    }

    private static class KeySpec {
        final String id, label;
        final RectF rect;
        final boolean isRound, isBackspace, isShift, isSpace, isEnter, isEmoji, isLayer, isSymToggle;

        KeySpec(String id, String label, RectF rect, boolean isRound,
                boolean isBackspace, boolean isShift, boolean isSpace, boolean isEnter,
                boolean isEmoji, boolean isLayer, boolean isSymToggle) {
            this.id = id; this.label = label; this.rect = rect; this.isRound = isRound;
            this.isBackspace = isBackspace; this.isShift = isShift; this.isSpace = isSpace;
            this.isEnter = isEnter; this.isEmoji = isEmoji; this.isLayer = isLayer; this.isSymToggle = isSymToggle;
        }
    }

    private static final Map<String, String[]> NUM_LP_MAP = new HashMap<>();
    static {
        NUM_LP_MAP.put("0", new String[]{"°", "∅"});
        NUM_LP_MAP.put("-", new String[]{"_", "—", "–"});
        NUM_LP_MAP.put("₹", new String[]{"$", "€", "£", "¥"});
        NUM_LP_MAP.put("?", new String[]{"¿"});
        NUM_LP_MAP.put("!", new String[]{"¡"});
        NUM_LP_MAP.put("\"", new String[]{"“", "”", "«", "»"});
        NUM_LP_MAP.put("'", new String[]{"‘", "’", "`"});
        NUM_LP_MAP.put(".", new String[]{",", "?", "!", "@", "/", "-", "'", ":"});
    }

    private static final String[] R1_NUM = {"1","2","3","4","5","6","7","8","9","0"};
    private static final String[] R2_NUM = {"-","/",":",";","(",")","₹","&","@","\""};
    private static final String[] R3_NUM = {".",",","?","!","'","#","%"};

    private static final String[] R1_SYM = {"[","]","{","}","#","%","^","*","+","="};
    private static final String[] R2_SYM = {"_","\\","|","~","<",">","€","£","¥","•"};
    private static final String[] R3_SYM = {".",",","?","!","'","°","`"};

    private final Prefs prefs;
    private final float density;
    public Listener listener;
    public KeyboardLayer layer = KeyboardLayer.ABC;
    public ShiftState shiftState = ShiftState.ONCE;
    public String enterLabel = null;

    private KeyboardLayouts.Layout activeLayout;
    private final List<KeySpec> keys = new ArrayList<>();
    private final Map<Integer, KeySpec> activePointers = new HashMap<>();
    private final Set<String> pressedIds = new HashSet<>();
    private boolean spacePressed = false;

    // Spacebar swipe-to-switch-language tracking
    private int spacePointerId = -1;
    private float spaceDownX = 0f;
    private boolean spaceSwiped = false;
    private boolean spaceLpFired = false;

    // Long-press popup strip state
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean bsRepeating = false;
    private KeySpec lpPendingKey = null;
    private int lpPendingPid = -1;
    private KeySpec lpActiveKey = null;
    private String[] lpOptions = null;
    private int lpSelectedIdx = 0;
    private final RectF lpStripRect = new RectF();
    private float lpCellW = 0f;

    private final Runnable bsRunnable = new Runnable() {
        @Override public void run() {
            if (bsRepeating) {
                if (listener != null) listener.onBackspace();
                handler.postDelayed(this, 65L);
            }
        }
    };

    private final Runnable spaceLongPressRunnable = () -> {
        if (spacePointerId != -1 && !spaceSwiped) {
            spaceLpFired = true;
            spacePressed = false;
            pressedIds.remove("__space__");
            if (listener != null) {
                listener.onKeyFeedback("lp");
                listener.onLanguagePickerTap();
            }
            invalidate();
        }
    };

    private final Runnable longPressRunnable = () -> {
        if (lpPendingKey != null) {
            String[] opts = getLongPressOptions(lpPendingKey.id);
            if (opts != null && opts.length > 0) {
                lpActiveKey = lpPendingKey;
                lpOptions = opts;
                lpSelectedIdx = 0;
                computeLongPressStrip(lpActiveKey, opts);
                if (listener != null) listener.onKeyFeedback("lp");
                invalidate();
            }
        }
    };

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hintPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint spaceLabelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint popupPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Typeface serifFace = Typeface.create(Typeface.SERIF, Typeface.NORMAL);
    private final Typeface scriptFace = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL);
    private final Path coilPath = new Path();
    private final Path iconPath = new Path();

    private int lastW = 0, lastH = 0;

    public TypewriterKeyView(Context context, Prefs prefs) {
        super(context);
        this.prefs = prefs;
        this.density = context.getResources().getDisplayMetrics().density;
        this.activeLayout = KeyboardLayouts.byCode(prefs.getActiveLang());
        strokePaint.setStyle(Paint.Style.STROKE);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(serifFace);
        hintPaint.setTextAlign(Paint.Align.CENTER);
        hintPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        spaceLabelPaint.setTextAlign(Paint.Align.CENTER);
        spaceLabelPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL));
        setClickable(true);
        setFocusable(true);
        setHapticFeedbackEnabled(true);
        setLayerType(LAYER_TYPE_SOFTWARE, null);
    }

    private float dp(float v) { return v * density; }

    public KeyboardLayouts.Layout getActiveLayout() { return activeLayout; }

    public void reloadLanguage() {
        KeyboardLayouts.Layout next = KeyboardLayouts.byCode(prefs.getActiveLang());
        activeLayout = next;
        layer = KeyboardLayer.ABC;
        shiftState = next.isCased ? ShiftState.ONCE : ShiftState.OFF;
        clearLongPress();
        rebuildKeys();
        invalidate();
    }

    public void setLayer(KeyboardLayer l) { this.layer = l; clearLongPress(); rebuildKeys(); invalidate(); }
    public void setShiftState(ShiftState s) {
        this.shiftState = s;
        if (!activeLayout.isCased && layer == KeyboardLayer.ABC) rebuildKeys();
        invalidate();
    }
    public void setEnterLabel(String lbl) { this.enterLabel = lbl; invalidate(); }
    public void refreshTheme() {
        KeyboardLayouts.Layout next = KeyboardLayouts.byCode(prefs.getActiveLang());
        if (!next.code.equals(activeLayout.code)) {
            activeLayout = next;
            rebuildKeys();
        }
        invalidate();
    }

    private String[] getLongPressOptions(String keyId) {
        if (layer == KeyboardLayer.ABC) {
            return activeLayout.longPress.get(keyId);
        }
        return NUM_LP_MAP.get(keyId);
    }

    private void clearLongPress() {
        handler.removeCallbacks(longPressRunnable);
        lpPendingKey = null;
        lpPendingPid = -1;
        lpActiveKey = null;
        lpOptions = null;
        lpSelectedIdx = 0;
    }

    private void clearSpaceTracking() {
        handler.removeCallbacks(spaceLongPressRunnable);
        spacePointerId = -1;
        spaceSwiped = false;
        spaceLpFired = false;
    }

    @Override protected void onMeasure(int wSpec, int hSpec) {
        int w = MeasureSpec.getSize(wSpec);
        setMeasuredDimension(w, resolveSize((int) dp(256f), hSpec));
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        lastW = w; lastH = h;
        rebuildKeys();
    }

    private void rebuildKeys() {
        keys.clear();
        float w = lastW, h = lastH;
        if (w < 40f || h < 40f) return;

        float sidePad = dp(8f);
        float topComb = dp(28f);
        float bottomHome = dp(28f);
        float usableW = w - sidePad * 2f;
        float usableH = h - topComb - bottomHome;
        float rowGap = dp(9f);
        float rowH = (usableH - rowGap * 3f) / 4f;

        boolean page2 = !activeLayout.isCased && shiftState != ShiftState.OFF;
        String[] r1 = layer == KeyboardLayer.ABC ? (page2 ? activeLayout.p2r1 : activeLayout.p1r1)
            : (layer == KeyboardLayer.NUM ? R1_NUM : R1_SYM);
        String[] r2 = layer == KeyboardLayer.ABC ? (page2 ? activeLayout.p2r2 : activeLayout.p1r2)
            : (layer == KeyboardLayer.NUM ? R2_NUM : R2_SYM);
        String[] r3 = layer == KeyboardLayer.ABC ? (page2 ? activeLayout.p2r3 : activeLayout.p1r3)
            : (layer == KeyboardLayer.NUM ? R3_NUM : R3_SYM);

        float r1Gap = r1.length >= 11 ? dp(2.8f) : dp(4.5f);
        float r2Gap = r2.length >= 11 ? dp(2.8f) : dp(4.5f);
        float r3Gap = r3.length >= 9  ? dp(2.8f) : dp(4.2f);
        float r4Gap = dp(4.5f);

        // Row 1
        float r1Size = Math.min(rowH, (usableW - r1Gap * (r1.length - 1)) / r1.length);
        float r1Total = r1Size * r1.length + r1Gap * (r1.length - 1);
        float x = (w - r1Total) / 2f;
        float y1 = topComb + (rowH - r1Size) / 2f;
        for (String ch : r1) {
            keys.add(new KeySpec(ch, ch, new RectF(x, y1, x + r1Size, y1 + r1Size), true, false, false, false, false, false, false, false));
            x += r1Size + r1Gap;
        }

        // Row 2
        float r2Size = Math.min(rowH, (usableW - r2Gap * (r2.length - 1)) / r2.length);
        float r2Total = r2Size * r2.length + r2Gap * (r2.length - 1);
        x = (w - r2Total) / 2f;
        float y2 = topComb + (rowH + rowGap) + (rowH - r2Size) / 2f;
        for (String ch : r2) {
            keys.add(new KeySpec(ch, ch, new RectF(x, y2, x + r2Size, y2 + r2Size), true, false, false, false, false, false, false, false));
            x += r2Size + r2Gap;
        }

        // Row 3: Shift/Page2 + keys + Red Backspace
        float r3Size = Math.min(rowH, Math.min(r1Size + dp(1.5f), (usableW - dp(92f) - r3Gap * (r3.length + 1)) / r3.length));
        float r3Mid = r3Size * r3.length + r3Gap * (r3.length - 1);
        float sideAvail = usableW - r3Mid - r3Gap * 2f;
        float shiftW = Math.max(dp(42f), sideAvail * 0.48f);
        float bsW = Math.max(dp(44f), sideAvail * 0.52f);
        x = (w - (shiftW + r3Gap + r3Mid + r3Gap + bsW)) / 2f;
        float y3 = topComb + (rowH + rowGap) * 2f + (rowH - r3Size) / 2f;

        String leftLbl = layer == KeyboardLayer.ABC ? (activeLayout.isCased ? "⇧" : activeLayout.page2Label)
            : (layer == KeyboardLayer.NUM ? "#+=" : "123");
        keys.add(new KeySpec(
            layer == KeyboardLayer.ABC ? "__shift__" : "__sym__", leftLbl,
            new RectF(x, y3, x + shiftW, y3 + r3Size),
            false, false, layer == KeyboardLayer.ABC, false, false, false, false, layer != KeyboardLayer.ABC
        ));
        x += shiftW + r3Gap;
        for (String ch : r3) {
            keys.add(new KeySpec(ch, ch, new RectF(x, y3, x + r3Size, y3 + r3Size), true, false, false, false, false, false, false, false));
            x += r3Size + r3Gap;
        }
        keys.add(new KeySpec("__bs__", "⌫", new RectF(x, y3, x + bsW, y3 + r3Size), false, true, false, false, false, false, false, false));

        // Row 4: [123/ABC] [Emoji] [Spacebar with Language] [Period] [Return]
        float pillH4 = Math.min(rowH, dp(41f));
        float y4 = topComb + (rowH + rowGap) * 3f + (rowH - pillH4) / 2f;
        float numW = Math.max(dp(48f), usableW * 0.145f);
        float enterW = Math.max(dp(64f), usableW * 0.205f);
        float dotSize = pillH4;
        float emojiSize = pillH4;
        float spaceW = usableW - numW - emojiSize - dotSize - enterW - r4Gap * 4f;
        x = sidePad;

        keys.add(new KeySpec("__layer__", layer == KeyboardLayer.ABC ? "123" : activeLayout.shortCode,
            new RectF(x, y4, x + numW, y4 + pillH4), false, false, false, false, false, false, true, false));
        x += numW + r4Gap;
        keys.add(new KeySpec("__emoji__", "☺",
            new RectF(x, y4, x + emojiSize, y4 + pillH4), true, false, false, false, false, true, false, false));
        x += emojiSize + r4Gap;
        keys.add(new KeySpec("__space__", "",
            new RectF(x, y4, x + spaceW, y4 + pillH4), false, false, false, true, false, false, false, false));
        x += spaceW + r4Gap;
        String dot = layer == KeyboardLayer.ABC ? activeLayout.periodChar : ".";
        keys.add(new KeySpec(dot, dot,
            new RectF(x, y4, x + dotSize, y4 + pillH4), true, false, false, false, false, false, false, false));
        x += dotSize + r4Gap;
        keys.add(new KeySpec("__enter__", "↵",
            new RectF(x, y4, x + enterW, y4 + pillH4), false, false, false, false, true, false, false, false));
    }

    private void computeLongPressStrip(KeySpec key, String[] opts) {
        lpCellW = dp(36f);
        float stripH = dp(44f);
        float pad = dp(5f);
        float stripW = opts.length * lpCellW + pad * 2f;
        float maxW = getWidth() - dp(12f);
        if (stripW > maxW) {
            lpCellW = (maxW - pad * 2f) / opts.length;
            stripW = maxW;
        }
        float left = key.rect.centerX() - stripW / 2f;
        left = Math.max(dp(6f), Math.min(getWidth() - stripW - dp(6f), left));
        float bot = key.rect.top - dp(6f);
        float top = Math.max(dp(2f), bot - stripH);
        lpStripRect.set(left, top, left + stripW, top + stripH);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        TypewriterTheme t = prefs.getTheme();
        TypewriterTheme.BackspaceAccent bs = prefs.getBsAccent();
        float w = getWidth(), h = getHeight();

        // 1. Deck background
        paint.setShader(new LinearGradient(0f, 0f, 0f, h, t.deckTop, t.deckBottom, Shader.TileMode.CLAMP));
        paint.setStyle(Paint.Style.FILL);
        canvas.drawRect(0f, 0f, w, h, paint);
        paint.setShader(null);

        // 2. Mechanical comb slots, brushed steel lever rods & coiled spacebar springs
        if (prefs.isLeversEnabled() && !keys.isEmpty()) {
            drawMechanicalUndercarriage(canvas, t, w, h);
        }

        // 3. Keycaps
        String feel = prefs.getKeyFeel();
        float drop = "soft".equals(feel) ? dp(1.8f) : ("heavy".equals(feel) ? dp(3.6f) : dp(2.6f));
        for (KeySpec k : keys) {
            drawKeycap(canvas, k, t, bs, pressedIds.contains(k.id), drop);
        }

        // 4. iOS Home Indicator pill
        float bw = dp(126f), bh = dp(4.5f);
        paint.setColor(t.homeBar);
        canvas.drawRoundRect((w - bw) / 2f, h - dp(10f), (w + bw) / 2f, h - dp(10f) + bh, bh / 2f, bh / 2f, paint);

        // 5. Long-Press Symbol/Number Strip or single popup
        if (lpActiveKey != null && lpOptions != null) {
            drawLongPressStrip(canvas, t);
        } else if (prefs.isPopupEnabled()) {
            for (KeySpec k : keys) {
                if (pressedIds.contains(k.id) && k.label.length() >= 1 && k.label.length() <= 2 && k.isRound && !k.isEmoji) {
                    drawPopup(canvas, k, t);
                }
            }
        }
    }

    private void drawMechanicalUndercarriage(Canvas canvas, TypewriterTheme t, float w, float h) {
        if (keys.size() < 10) return;
        float r1Top = Float.MAX_VALUE;
        for (int i = 0; i < Math.min(10, keys.size()); i++) r1Top = Math.min(r1Top, keys.get(i).rect.top);
        float minX = keys.get(0).rect.centerX() + keys.get(0).rect.width() * 0.28f;
        float maxX = keys.get(Math.min(9, keys.size() - 1)).rect.centerX() - keys.get(0).rect.width() * 0.28f;
        int slots = 19;

        float sw = dp(3.2f), sh = dp(13.5f);
        for (int i = 0; i < slots; i++) {
            float u = (float) i / (slots - 1);
            float sx = minX + (maxX - minX) * u;
            float norm = (u - 0.5f) * 2f;
            float sy = Math.max(dp(5f), r1Top - dp(21f) + norm * norm * dp(7.5f));
            paint.setColor(t.slotEdge);
            paint.setAlpha(165);
            canvas.drawRoundRect(sx - sw * 0.85f, sy - dp(1f), sx + sw * 0.85f, sy + sh + dp(1f), dp(2.2f), dp(2.2f), paint);
            paint.setAlpha(255);
            paint.setColor(t.slotBg);
            canvas.drawRoundRect(sx - sw / 2f, sy, sx + sw / 2f, sy + sh, dp(1.5f), dp(1.5f), paint);
        }

        KeySpec spaceKey = null;
        List<KeySpec> printKeys = new ArrayList<>();
        for (KeySpec k : keys) {
            if (k.isSpace) spaceKey = k;
            if (k.isRound && !k.isEmoji && !activeLayout.periodChar.equals(k.id) && !".".equals(k.id)) printKeys.add(k);
        }
        Collections.sort(printKeys, (a, b) -> Float.compare(a.rect.centerX(), b.rect.centerX()));
        float spaceBot = spaceKey != null ? spaceKey.rect.bottom : h - dp(28f);
        float centerX = w / 2f;
        float rodThick = dp(3.0f);

        for (int i = 0; i < printKeys.size(); i++) {
            KeySpec k = printKeys.get(i);
            float u = printKeys.size() > 1 ? (float) i / (printKeys.size() - 1) : 0.5f;
            int si = Math.min(slots - 1, (int) (u * (slots - 1)));
            float su = (float) si / (slots - 1);
            float sx = minX + (maxX - minX) * su;
            float norm = (su - 0.5f) * 2f;
            float sy = Math.max(dp(8f), r1Top - dp(15f) + norm * norm * dp(7.5f));
            boolean struck = pressedIds.contains(k.id);
            float dy = struck ? dp(2.5f) : 0f;
            float bx = k.rect.centerX() + (centerX - k.rect.centerX()) * 0.08f;
            float by = Math.min(h - dp(28f), Math.max(k.rect.centerY() + dp(18f), spaceBot - dp(14f))) + dy;

            strokePaint.setStrokeCap(Paint.Cap.ROUND);
            strokePaint.setShader(null);
            strokePaint.setColor(t.leverShadow);
            strokePaint.setStrokeWidth(rodThick + dp(1.5f));
            canvas.drawLine(sx + dp(2f), sy + dp(2f), bx + dp(2.5f), by + dp(2f), strokePaint);

            strokePaint.setShader(new LinearGradient(
                sx - rodThick, 0f, sx + rodThick, 0f,
                new int[]{t.leverDark, t.leverLight, t.leverMid, t.leverDark},
                new float[]{0f, 0.35f, 0.65f, 1f}, Shader.TileMode.CLAMP));
            strokePaint.setStrokeWidth(struck ? rodThick + dp(0.6f) : rodThick);
            canvas.drawLine(sx, sy + dy * 0.5f, bx, by, strokePaint);
            strokePaint.setShader(null);

            paint.setColor(t.leverLight);
            canvas.drawCircle(bx, by - dp(2f), dp(1.9f), paint);
            strokePaint.setColor(t.leverDark);
            strokePaint.setStrokeWidth(dp(0.7f));
            canvas.drawCircle(bx, by - dp(2f), dp(1.9f), strokePaint);
        }

        if (spaceKey != null) {
            float lx = spaceKey.rect.left + spaceKey.rect.width() * 0.22f;
            float rx = spaceKey.rect.left + spaceKey.rect.width() * 0.78f;
            float sy0 = spaceKey.rect.bottom - dp(4f);
            float spH = spacePressed ? dp(13.5f) : dp(18.5f);
            drawSpring(canvas, lx, sy0, spH, dp(6.8f), t);
            drawSpring(canvas, rx, sy0, spH, dp(6.8f), t);

            paint.setShader(new LinearGradient(lx + dp(14f), 0f, lx + dp(18f), 0f, t.leverDark, t.leverLight, Shader.TileMode.MIRROR));
            canvas.drawRoundRect(lx + dp(14f), sy0 - dp(2f), lx + dp(17.8f), sy0 + spH + dp(1f), dp(1.5f), dp(1.5f), paint);
            canvas.drawRoundRect(rx - dp(17.8f), sy0 - dp(2f), rx - dp(14f), sy0 + spH + dp(1f), dp(1.5f), dp(1.5f), paint);
            paint.setShader(null);
        }
    }

    private void drawSpring(Canvas canvas, float cx, float y0, float totalH, float hw, TypewriterTheme t) {
        coilPath.reset();
        coilPath.moveTo(cx, y0);
        int turns = 5;
        float step = totalH / (turns * 2f);
        for (int i = 0; i < turns; i++) {
            coilPath.lineTo(cx + hw, y0 + step * (i * 2 + 1));
            coilPath.lineTo(cx - hw, y0 + step * (i * 2 + 2));
        }
        coilPath.lineTo(cx, y0 + totalH);

        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        strokePaint.setStrokeJoin(Paint.Join.ROUND);

        canvas.save();
        canvas.translate(dp(1.8f), dp(1.5f));
        strokePaint.setShader(null);
        strokePaint.setColor(t.leverShadow);
        strokePaint.setStrokeWidth(dp(3.0f));
        canvas.drawPath(coilPath, strokePaint);
        canvas.restore();

        strokePaint.setShader(new LinearGradient(cx - hw, y0, cx + hw, y0,
            new int[]{t.springDark, t.springLight, t.springDark},
            new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        strokePaint.setStrokeWidth(dp(2.4f));
        canvas.drawPath(coilPath, strokePaint);
        strokePaint.setShader(null);

        paint.setColor(t.leverDark);
        canvas.drawRoundRect(cx - dp(5f), y0 + totalH - dp(1.5f), cx + dp(5f), y0 + totalH + dp(2f), dp(1.2f), dp(1.2f), paint);
    }

    private void drawKeycap(Canvas canvas, KeySpec k, TypewriterTheme t, TypewriterTheme.BackspaceAccent bs, boolean pressed, float drop) {
        RectF r = new RectF(k.rect);
        if (pressed) {
            r.inset(dp(1.1f), dp(1.1f));
            r.offset(0f, drop);
        }
        float rad = r.height() / 2f;

        shadowPaint.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom,
            new int[]{t.rimLight, t.rimMid, t.rimLight, t.rimDark, t.rimMid},
            new float[]{0f, 0.28f, 0.52f, 0.80f, 1f}, Shader.TileMode.CLAMP));
        shadowPaint.setShadowLayer(pressed ? dp(1.5f) : dp(4.5f), 0f, pressed ? dp(1f) : dp(2.8f),
            t.isDark ? 0xAA000000 : 0x4D18202C);
        canvas.drawRoundRect(r, rad, rad, shadowPaint);
        shadowPaint.clearShadowLayer();
        shadowPaint.setShader(null);

        float rim = dp(2.6f);
        RectF in = new RectF(r.left + rim, r.top + rim, r.right - rim, r.bottom - rim);
        float inRad = in.height() / 2f;

        boolean customBs = !"classic".equals(prefs.getBsAccentId()) || "ivory".equals(t.id);
        if (k.isBackspace) {
            int top = customBs ? bs.top : t.bsTop;
            int mid = customBs ? bs.mid : t.bsMid;
            int bot = customBs ? bs.bottom : t.bsBottom;
            paint.setShader(new RadialGradient(in.centerX() - in.width() * 0.14f, in.centerY() - in.height() * 0.18f,
                Math.max(in.width(), in.height()) * 0.8f, new int[]{top, mid, bot}, new float[]{0f, 0.58f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(in, inRad, inRad, paint);
            paint.setShader(null);
            strokePaint.setColor(0x77400A05);
            strokePaint.setStrokeWidth(dp(1f));
            canvas.drawRoundRect(in, inRad, inRad, strokePaint);
        } else if (k.isShift && shiftState == ShiftState.LOCK && activeLayout.isCased) {
            paint.setColor(t.accent);
            canvas.drawRoundRect(in, inRad, inRad, paint);
            strokePaint.setColor(t.accent);
            strokePaint.setStrokeWidth(dp(1f));
            canvas.drawRoundRect(in, inRad, inRad, strokePaint);
        } else {
            paint.setShader(new RadialGradient(in.centerX() - in.width() * 0.10f, in.centerY() - in.height() * 0.18f,
                Math.max(in.width(), in.height()) * 0.78f, t.capCenter, t.capEdge, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(in, inRad, inRad, paint);
            paint.setShader(null);
            if (k.isShift && shiftState != ShiftState.OFF) {
                paint.setColor(t.accentSoft);
                canvas.drawRoundRect(in, inRad, inRad, paint);
                strokePaint.setColor(t.accent);
                strokePaint.setStrokeWidth(dp(1.2f));
                canvas.drawRoundRect(in, inRad, inRad, strokePaint);
            } else {
                strokePaint.setColor(t.capBorder);
                strokePaint.setStrokeWidth(dp(1f));
                canvas.drawRoundRect(in, inRad, inRad, strokePaint);
            }
        }

        float cx = in.centerX(), cy = in.centerY();
        if (k.isBackspace) {
            drawBackspaceIcon(canvas, cx, cy, dp(10.5f), customBs ? bs.ink : t.bsInk);
        } else if (k.isShift && activeLayout.isCased) {
            int ink = shiftState == ShiftState.LOCK ? Color.WHITE : (shiftState == ShiftState.ONCE ? t.accentInk : t.keyInk);
            drawShiftIcon(canvas, cx, cy, dp(8.5f), ink, shiftState != ShiftState.OFF, shiftState == ShiftState.LOCK);
        } else if (k.isShift) {
            // Non-cased script page 2 toggle pill (e.g., अ/आ)
            textPaint.setTypeface(scriptFace);
            textPaint.setColor(shiftState != ShiftState.OFF ? t.accentInk : t.keyInk);
            textPaint.setTextSize(dp(10.5f));
            Paint.FontMetrics fm = textPaint.getFontMetrics();
            canvas.drawText(activeLayout.page2Label, cx, cy - (fm.ascent + fm.descent) / 2f, textPaint);
        } else if (k.isEmoji) {
            drawSmileyIcon(canvas, cx, cy, dp(9.2f), t.keyInk);
        } else if (k.isEnter) {
            if (enterLabel != null && !enterLabel.isEmpty()) {
                textPaint.setTypeface(serifFace);
                textPaint.setColor(t.keyInk);
                textPaint.setTextSize(dp(12.5f));
                Paint.FontMetrics fm = textPaint.getFontMetrics();
                canvas.drawText(enterLabel, cx, cy - (fm.ascent + fm.descent) / 2f, textPaint);
            } else {
                drawReturnIcon(canvas, cx, cy, dp(9.5f), t.keyInk);
            }
        } else if (k.isSpace) {
            // Subtle language badge centered on Spacebar (swipe left/right to switch, hold for picker!)
            boolean multi = prefs.getEnabledLangs().size() > 1;
            String label = multi ? ("‹  " + activeLayout.nativeName + "  ›") : activeLayout.nativeName;
            spaceLabelPaint.setColor(t.muted);
            spaceLabelPaint.setAlpha(t.isDark ? 195 : 165);
            spaceLabelPaint.setTextSize(dp(10.5f));
            Paint.FontMetrics fm = spaceLabelPaint.getFontMetrics();
            canvas.drawText(label, cx, cy - (fm.ascent + fm.descent) / 2f, spaceLabelPaint);
            spaceLabelPaint.setAlpha(255);
        } else {
            String[] lpArr = (layer == KeyboardLayer.ABC && k.isRound) ? activeLayout.longPress.get(k.id) : null;
            boolean hasHint = prefs.isKeyHintsEnabled() && lpArr != null && lpArr.length > 0 && !activeLayout.periodChar.equals(k.id);
            float legendOffY = hasHint ? dp(2.0f) : 0f;
            if (hasHint) {
                hintPaint.setColor(t.muted);
                hintPaint.setAlpha(t.isDark ? 185 : 165);
                hintPaint.setTextSize(dp(7.2f));
                canvas.drawText(lpArr[0], cx + in.width() * 0.14f, in.top + dp(8.5f), hintPaint);
                hintPaint.setAlpha(255);
            }

            boolean doUpper = layer == KeyboardLayer.ABC && activeLayout.isCased && k.isRound && !".".equals(k.id)
                && (prefs.isAlwaysUppercase() || shiftState != ShiftState.OFF);
            String txt = doUpper ? k.label.toUpperCase(new Locale(activeLayout.code)) : k.label;
            // Prefix dotted circle for combining matras/harakat so users see them clearly!
            if (txt.length() == 1 && Character.getType(txt.charAt(0)) == Character.NON_SPACING_MARK) {
                txt = "◌" + txt;
            }
            textPaint.setTypeface(activeLayout.useSerif || k.isLayer || k.isSymToggle ? serifFace : scriptFace);
            textPaint.setColor(t.keyInk);
            float baseSz = (k.isLayer || k.isSymToggle) ? dp(12f)
                : (activeLayout.periodChar.equals(k.id) || ".".equals(k.id) ? dp(19f)
                : (in.width() < dp(27f) ? dp(14f) : dp(16.2f)));
            textPaint.setTextSize(baseSz);
            Paint.FontMetrics fm = textPaint.getFontMetrics();
            canvas.drawText(txt, cx, cy + legendOffY - (fm.ascent + fm.descent) / 2f, textPaint);
        }
    }

    private void drawPopup(Canvas canvas, KeySpec k, TypewriterTheme t) {
        float pw = dp(42f), ph = dp(48f);
        float cx = Math.max(pw / 2f + dp(4f), Math.min(getWidth() - pw / 2f - dp(4f), k.rect.centerX()));
        float bot = k.rect.top - dp(5f);
        float top = Math.max(dp(2f), bot - ph);
        RectF r = new RectF(cx - pw / 2f, top, cx + pw / 2f, top + ph);

        popupPaint.setColor(t.popupBg);
        popupPaint.setShadowLayer(dp(6f), 0f, dp(3f), 0x44000000);
        canvas.drawRoundRect(r, dp(12f), dp(12f), popupPaint);
        popupPaint.clearShadowLayer();
        strokePaint.setColor(t.drawerBorder);
        strokePaint.setStrokeWidth(dp(1f));
        canvas.drawRoundRect(r, dp(12f), dp(12f), strokePaint);

        boolean doUpper = layer == KeyboardLayer.ABC && activeLayout.isCased && (prefs.isAlwaysUppercase() || shiftState != ShiftState.OFF);
        String txt = doUpper ? k.label.toUpperCase(new Locale(activeLayout.code)) : k.label;
        textPaint.setTypeface(activeLayout.useSerif ? serifFace : scriptFace);
        textPaint.setColor(t.text);
        textPaint.setTextSize(dp(23f));
        Paint.FontMetrics fm = textPaint.getFontMetrics();
        canvas.drawText(txt, r.centerX(), r.centerY() - (fm.ascent + fm.descent) / 2f, textPaint);
    }

    private void drawLongPressStrip(Canvas canvas, TypewriterTheme t) {
        float pad = dp(5f);
        popupPaint.setColor(t.popupBg);
        popupPaint.setShadowLayer(dp(8f), 0f, dp(4f), 0x55000000);
        canvas.drawRoundRect(lpStripRect, dp(13f), dp(13f), popupPaint);
        popupPaint.clearShadowLayer();
        strokePaint.setColor(t.accent);
        strokePaint.setStrokeWidth(dp(1.3f));
        canvas.drawRoundRect(lpStripRect, dp(13f), dp(13f), strokePaint);

        textPaint.setTypeface(activeLayout.useSerif ? serifFace : scriptFace);
        for (int i = 0; i < lpOptions.length; i++) {
            float cellLeft = lpStripRect.left + pad + i * lpCellW;
            RectF cell = new RectF(cellLeft, lpStripRect.top + pad, cellLeft + lpCellW, lpStripRect.bottom - pad);
            boolean sel = (i == lpSelectedIdx);
            if (sel) {
                paint.setColor(t.accent);
                canvas.drawRoundRect(cell, dp(9f), dp(9f), paint);
            }
            textPaint.setColor(sel ? Color.WHITE : t.text);
            textPaint.setTextSize(dp(17.5f));
            Paint.FontMetrics fm = textPaint.getFontMetrics();
            canvas.drawText(lpOptions[i], cell.centerX(), cell.centerY() - (fm.ascent + fm.descent) / 2f, textPaint);
        }
    }

    private void drawBackspaceIcon(Canvas canvas, float cx, float cy, float s, int color) {
        iconPath.reset();
        iconPath.moveTo(cx + s, cy - s * 0.62f);
        iconPath.lineTo(cx - s * 0.35f, cy - s * 0.62f);
        iconPath.lineTo(cx - s, cy);
        iconPath.lineTo(cx - s * 0.35f, cy + s * 0.62f);
        iconPath.lineTo(cx + s, cy + s * 0.62f);
        iconPath.close();
        strokePaint.setColor(color);
        strokePaint.setStrokeWidth(dp(1.8f));
        strokePaint.setStrokeJoin(Paint.Join.ROUND);
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        canvas.drawPath(iconPath, strokePaint);
        float xs = s * 0.28f, xcx = cx + s * 0.24f;
        canvas.drawLine(xcx - xs, cy - xs, xcx + xs, cy + xs, strokePaint);
        canvas.drawLine(xcx + xs, cy - xs, xcx - xs, cy + xs, strokePaint);
    }

    private void drawShiftIcon(Canvas canvas, float cx, float cy, float s, int color, boolean filled, boolean lockBar) {
        float oy = lockBar ? -dp(1.5f) : 0f;
        iconPath.reset();
        iconPath.moveTo(cx, cy - s + oy);
        iconPath.lineTo(cx + s, cy + oy);
        iconPath.lineTo(cx + s * 0.45f, cy + oy);
        iconPath.lineTo(cx + s * 0.45f, cy + s * 0.72f + oy);
        iconPath.lineTo(cx - s * 0.45f, cy + s * 0.72f + oy);
        iconPath.lineTo(cx - s * 0.45f, cy + oy);
        iconPath.lineTo(cx - s, cy + oy);
        iconPath.close();
        if (filled) {
            paint.setColor(color);
            canvas.drawPath(iconPath, paint);
        } else {
            strokePaint.setColor(color);
            strokePaint.setStrokeWidth(dp(1.8f));
            strokePaint.setStrokeJoin(Paint.Join.ROUND);
            canvas.drawPath(iconPath, strokePaint);
        }
        if (lockBar) {
            paint.setColor(color);
            canvas.drawRoundRect(cx - s * 0.48f, cy + s * 0.88f, cx + s * 0.48f, cy + s * 1.12f, dp(1f), dp(1f), paint);
        }
    }

    private void drawSmileyIcon(Canvas canvas, float cx, float cy, float r, int color) {
        strokePaint.setColor(color);
        strokePaint.setStrokeWidth(dp(1.6f));
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        canvas.drawCircle(cx, cy, r, strokePaint);
        paint.setColor(color);
        canvas.drawCircle(cx - r * 0.34f, cy - r * 0.2f, dp(1.15f), paint);
        canvas.drawCircle(cx + r * 0.34f, cy - r * 0.2f, dp(1.15f), paint);
        canvas.drawArc(new RectF(cx - r * 0.5f, cy - r * 0.3f, cx + r * 0.5f, cy + r * 0.54f), 20f, 140f, false, strokePaint);
    }

    private void drawReturnIcon(Canvas canvas, float cx, float cy, float s, int color) {
        strokePaint.setColor(color);
        strokePaint.setStrokeWidth(dp(1.9f));
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        strokePaint.setStrokeJoin(Paint.Join.ROUND);
        iconPath.reset();
        iconPath.moveTo(cx + s * 0.85f, cy - s * 0.55f);
        iconPath.lineTo(cx + s * 0.85f, cy + s * 0.25f);
        iconPath.lineTo(cx - s * 0.78f, cy + s * 0.25f);
        canvas.drawPath(iconPath, strokePaint);
        canvas.drawLine(cx - s * 0.78f, cy + s * 0.25f, cx - s * 0.32f, cy - s * 0.22f, strokePaint);
        canvas.drawLine(cx - s * 0.78f, cy + s * 0.25f, cx - s * 0.32f, cy + s * 0.72f, strokePaint);
    }

    private KeySpec findKeyAt(float x, float y) {
        for (KeySpec k : keys) if (k.rect.contains(x, y)) return k;
        KeySpec best = null;
        float bestD = dp(24f);
        for (KeySpec k : keys) {
            float dx = x < k.rect.left ? k.rect.left - x : (x > k.rect.right ? x - k.rect.right : 0f);
            float dy = y < k.rect.top ? k.rect.top - y : (y > k.rect.bottom ? y - k.rect.bottom : 0f);
            float d = (float) Math.hypot(dx, dy);
            if (d < bestD) { bestD = d; best = k; }
        }
        return best;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        int idx = e.getActionIndex();
        int pid = e.getPointerId(idx);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN: {
                KeySpec k = findKeyAt(e.getX(idx), e.getY(idx));
                if (k != null) {
                    activePointers.put(pid, k);
                    pressedIds.add(k.id);
                    if (k.isSpace) {
                        spacePressed = true;
                        spacePointerId = pid;
                        spaceDownX = e.getX(idx);
                        spaceSwiped = false;
                        spaceLpFired = false;
                        handler.removeCallbacks(spaceLongPressRunnable);
                        handler.postDelayed(spaceLongPressRunnable, 340L);
                    }
                    if (k.isBackspace) {
                        if (listener != null) listener.onBackspace();
                        bsRepeating = true;
                        handler.removeCallbacks(bsRunnable);
                        handler.postDelayed(bsRunnable, 380L);
                    } else {
                        if (listener != null) {
                            listener.onKeyFeedback(k.isSpace ? "space" : (k.isEnter ? "enter" : "key"));
                        }
                        if (k.isRound && !k.isEmoji && getLongPressOptions(k.id) != null) {
                            clearLongPress();
                            lpPendingKey = k;
                            lpPendingPid = pid;
                            handler.postDelayed(longPressRunnable, 300L);
                        }
                    }
                    invalidate();
                }
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                // Spacebar horizontal swipe cycles between enabled languages!
                if (spacePointerId != -1 && !spaceLpFired) {
                    int sIdx = e.findPointerIndex(spacePointerId);
                    if (sIdx != -1) {
                        float dx = e.getX(sIdx) - spaceDownX;
                        if (Math.abs(dx) > dp(34f)) {
                            handler.removeCallbacks(spaceLongPressRunnable);
                            spaceSwiped = true;
                            spaceDownX = e.getX(sIdx);
                            if (prefs.getEnabledLangs().size() > 1 && listener != null) {
                                listener.onKeyFeedback("lp");
                                listener.onLanguageCycle(dx > 0 ? 1 : -1);
                            }
                            return true;
                        }
                    }
                }
                if (lpActiveKey != null && lpOptions != null && lpPendingPid != -1) {
                    int pIdx = e.findPointerIndex(lpPendingPid);
                    if (pIdx != -1) {
                        float mx = e.getX(pIdx);
                        float pad = dp(5f);
                        int sel = (int) Math.floor((mx - (lpStripRect.left + pad)) / lpCellW);
                        sel = Math.max(0, Math.min(lpOptions.length - 1, sel));
                        if (sel != lpSelectedIdx) {
                            lpSelectedIdx = sel;
                            if (listener != null) listener.onKeyFeedback("tick");
                            invalidate();
                        }
                    }
                    return true;
                }
                boolean changed = false;
                for (int i = 0; i < e.getPointerCount(); i++) {
                    int p = e.getPointerId(i);
                    if (p == spacePointerId) continue;
                    KeySpec prev = activePointers.get(p);
                    if (prev == null || prev.isBackspace) continue;
                    KeySpec now = findKeyAt(e.getX(i), e.getY(i));
                    if (now != null && !now.id.equals(prev.id)) {
                        pressedIds.remove(prev.id);
                        activePointers.put(p, now);
                        pressedIds.add(now.id);
                        if (listener != null) listener.onKeyFeedback("tick");
                        if (p == lpPendingPid) {
                            clearLongPress();
                            if (now.isRound && !now.isEmoji && getLongPressOptions(now.id) != null) {
                                lpPendingKey = now;
                                lpPendingPid = p;
                                handler.postDelayed(longPressRunnable, 300L);
                            }
                        }
                        changed = true;
                    }
                }
                if (changed) invalidate();
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP: {
                KeySpec k = activePointers.remove(pid);
                if (k != null) {
                    pressedIds.remove(k.id);
                    if (pid == spacePointerId) {
                        boolean consumed = spaceSwiped || spaceLpFired;
                        spacePressed = false;
                        clearSpaceTracking();
                        if (!consumed && listener != null) listener.onSpace();
                        invalidate();
                        return true;
                    }
                    if (pid == lpPendingPid && lpActiveKey != null && lpOptions != null) {
                        String chosen = lpOptions[lpSelectedIdx];
                        clearLongPress();
                        if (listener != null) listener.onKeyChar(chosen);
                        invalidate();
                        return true;
                    }
                    if (pid == lpPendingPid) clearLongPress();
                    if (k.isBackspace) {
                        bsRepeating = false;
                        handler.removeCallbacks(bsRunnable);
                    } else if (listener != null) {
                        if (k.isShift) listener.onShiftTap();
                        else if (k.isSymToggle) listener.onSymToggle();
                        else if (k.isLayer) listener.onLayerToggle();
                        else if (k.isEmoji) listener.onEmojiTap();
                        else if (k.isEnter) listener.onEnter();
                        else {
                            boolean doUpper = layer == KeyboardLayer.ABC && activeLayout.isCased
                                && !activeLayout.periodChar.equals(k.id) && !".".equals(k.id)
                                && shiftState != ShiftState.OFF;
                            String out = doUpper ? k.label.toUpperCase(new Locale(activeLayout.code)) : k.label;
                            listener.onKeyChar(out);
                        }
                    }
                    invalidate();
                }
                return true;
            }
            case MotionEvent.ACTION_CANCEL:
                activePointers.clear();
                pressedIds.clear();
                spacePressed = false;
                bsRepeating = false;
                clearSpaceTracking();
                clearLongPress();
                handler.removeCallbacks(bsRunnable);
                invalidate();
                return true;
        }
        return super.onTouchEvent(e);
    }

    @Override protected void onDetachedFromWindow() {
        bsRepeating = false;
        clearSpaceTracking();
        clearLongPress();
        handler.removeCallbacks(bsRunnable);
        super.onDetachedFromWindow();
    }
}
