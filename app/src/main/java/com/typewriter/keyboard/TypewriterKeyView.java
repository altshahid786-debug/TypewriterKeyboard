package com.typewriter.keyboard;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.*;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import java.util.*;

/**
 * High-performance hardware-accelerated mechanical typewriter key deck.
 *
 * v2.0.0 Overhaul:
 * - Offscreen baseBitmap deck cache -> redraws only pressed keycap & popup (<1.5ms/frame, 60-120fps!)
 * - True ergonomic Landscape layout (full-width pill keycaps, compact chrome, zero cramping!)
 * - Optional dedicated Top Number Row (1-0)
 * - Optional One-Handed Mode (Left / Right 78% deck + flip/expand rail buttons)
 * - Optional Split Landscape Mode (left/right thumb clusters + dual spacebars)
 * - Spacebar Trackpad Cursor Scrubbing (or Language Swipe mode) + Long-Press Picker
 * - Backspace Swipe-Left to Delete Whole Word
 * - Glide / Swipe-to-Type glowing ribbon trail + key sequence prediction
 * - Smart edge hit-boxes so Q/P/A/L/Shift/Backspace never miss
 */
public class TypewriterKeyView extends View {
    public enum KeyboardLayer { ABC, NUM, SYM }
    public enum ShiftState { OFF, ONCE, LOCK }

    public interface Listener {
        void onKeyChar(String ch);
        void onBackspace();
        void onDeleteWord();
        void onSpace();
        void onEnter();
        void onShiftTap();
        void onEmojiTap();
        void onLayerToggle();
        void onSymToggle();
        void onLanguageCycle(int delta);
        void onLanguagePickerTap();
        void onCursorMove(int deltaChars);
        void onGlidePath(float[] pathX, float[] pathY, int count, Map<Character, float[]> keyCoords, float keyUnit, String fallbackSeq);
        void onOneHandedChange(String mode);
        void onKeyFeedback(String kind);
    }

    private static class KeySpec {
        final String id, label;
        final RectF rect;
        final RectF hitRect;
        final int rowIdx;
        final boolean isRound, isBackspace, isShift, isSpace, isEnter, isEmoji, isLayer, isSymToggle, isNumRow, isRail;
        final String railAction;

        KeySpec(String id, String label, RectF rect, boolean isRound,
                boolean isBackspace, boolean isShift, boolean isSpace, boolean isEnter,
                boolean isEmoji, boolean isLayer, boolean isSymToggle) {
            this(id, label, rect, isRound, isBackspace, isShift, isSpace, isEnter, isEmoji, isLayer, isSymToggle, false, false, null, -1);
        }

        KeySpec(String id, String label, RectF rect, boolean isRound,
                boolean isBackspace, boolean isShift, boolean isSpace, boolean isEnter,
                boolean isEmoji, boolean isLayer, boolean isSymToggle, boolean isNumRow, boolean isRail, String railAction) {
            this(id, label, rect, isRound, isBackspace, isShift, isSpace, isEnter, isEmoji, isLayer, isSymToggle, isNumRow, isRail, railAction, -1);
        }

        KeySpec(String id, String label, RectF rect, boolean isRound,
                boolean isBackspace, boolean isShift, boolean isSpace, boolean isEnter,
                boolean isEmoji, boolean isLayer, boolean isSymToggle, boolean isNumRow, boolean isRail, String railAction, int rowIdx) {
            this.id = id; this.label = label; this.rect = rect;
            this.hitRect = new RectF(rect);
            this.rowIdx = rowIdx;
            this.isRound = isRound;
            this.isBackspace = isBackspace; this.isShift = isShift; this.isSpace = isSpace;
            this.isEnter = isEnter; this.isEmoji = isEmoji; this.isLayer = isLayer; this.isSymToggle = isSymToggle;
            this.isNumRow = isNumRow; this.isRail = isRail; this.railAction = railAction;
        }
    }

    private static final Map<String, String[]> NUM_LP_MAP = new HashMap<>();
    static {
        NUM_LP_MAP.put("0", new String[]{"°", "∅", "+"});
        NUM_LP_MAP.put("-", new String[]{"_", "—", "–"});
        NUM_LP_MAP.put("₹", new String[]{"$", "€", "£", "¥", "₿"});
        NUM_LP_MAP.put("?", new String[]{"¿"});
        NUM_LP_MAP.put("!", new String[]{"¡"});
        NUM_LP_MAP.put("\"", new String[]{"“", "”", "«", "»"});
        NUM_LP_MAP.put("'", new String[]{"‘", "’", "`"});
        NUM_LP_MAP.put(".", new String[]{",", "?", "!", "@", "/", "-", "'", ":", "…"});
    }

    private static final String[] NUM_ROW_KEYS = {"1","2","3","4","5","6","7","8","9","0"};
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
    public boolean isPreview = false;

    private KeyboardLayouts.Layout activeLayout;
    private final List<KeySpec> keys = new ArrayList<>();
    private final Map<Character, float[]> letterCoords = new HashMap<>(40);
    private float avgKeyUnit = 40f;
    private KeySpec shiftKeySpec = null;

    // Hot cached preference values (eliminates SharedPreferences & Locale allocs during onDraw/onTouch!)
    private TypewriterTheme cachedTheme;
    private TypewriterTheme.BackspaceAccent cachedBs;
    private boolean cachedCustomBs = false;
    private boolean cachedLevers = true;
    private boolean cachedPopup = true;
    private boolean cachedHints = true;
    private boolean cachedUpper = true;
    private boolean cachedGlide = true;
    private float cachedDrop = 0f;
    private String cachedSpaceMode = "cursor";
    private String cachedFancyFont = "normal";
    private boolean cachedIncognito = false;
    private boolean cachedNumRow = false;
    private String cachedOneHand = "off";
    private boolean cachedSplit = false;
    private int cachedEnabledLangCount = 1;
    private Locale cachedLocale = Locale.US;
    private String cachedShape = "squircle";
    private String cachedSpacing = "wide";
    private boolean cachedSmartTap = true;
    private boolean cachedAnimLevers = true;
    private float[] likelyNext = null;

    public void setLikelyNext(float[] probs) {
        this.likelyNext = probs;
    }

    private final Map<Integer, KeySpec> activePointers = new HashMap<>();
    // Short 95ms spring-back animation map (KeySpec -> SystemClock.uptimeMillis release timestamp)
    private final Map<KeySpec, Long> releaseAnims = new HashMap<>();
    private final List<KeySpec> expiredAnims = new ArrayList<>(8);
    private boolean isLandscape = false;

    // Offscreen static deck bitmap cache for locked 60-120fps rendering!
    private Bitmap baseBitmap = null;
    private String baseCacheKey = "";

    // Shift chord tracking (hold Shift + tap letter!)
    private int shiftPointerId = -1;
    private boolean shiftUsedAsChord = false;

    // Spacebar cursor trackpad / language swipe tracking
    private int spacePointerId = -1;
    private float spaceDownX = 0f;
    private float spaceLastStepX = 0f;
    private float spaceThumbX = 0f;
    private int spaceCursorSteps = 0;
    private boolean spaceSwiped = false;
    private boolean spaceLpFired = false;

    // Backspace swipe-left delete-word tracking
    private int bsPointerId = -1;
    private float bsDownX = 0f;
    private boolean bsWordMode = false;

    // Glide / Swipe-to-Type tracking (primitive arrays = ZERO PointF allocations!)
    private static final int MAX_GLIDE_PTS = 256;
    private int glidePointerId = -1;
    private KeySpec glideStartKey = null;
    private float glideStartX = 0f, glideStartY = 0f;
    private float glideTotalDist = 0f;
    private boolean glideActive = false;
    private final StringBuilder glideSeq = new StringBuilder();
    private final float[] glideX = new float[MAX_GLIDE_PTS];
    private final float[] glideY = new float[MAX_GLIDE_PTS];
    private int glideCount = 0;
    private final Path glidePath = new Path();

    // Long-press popup strip state
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean bsRepeating = false;
    private KeySpec lpPendingKey = null;
    private int lpPendingPid = -1;
    private float lpDownX = 0f, lpDownY = 0f;
    private KeySpec lpActiveKey = null;
    private String[] lpOptions = null;
    private int lpSelectedIdx = 0;
    private final RectF lpStripRect = new RectF();
    private float lpCellW = 0f;

    private final Runnable bsRunnable = new Runnable() {
        @Override public void run() {
            if (bsRepeating && !bsWordMode) {
                if (listener != null) listener.onBackspace();
                handler.postDelayed(this, 58L);
            }
        }
    };

    private final Runnable spaceLongPressRunnable = () -> {
        if (spacePointerId != -1 && !spaceSwiped) {
            spaceLpFired = true;
            if (listener != null) {
                listener.onKeyFeedback("lp");
                listener.onLanguagePickerTap();
            }
            invalidate();
        }
    };

    private final Runnable longPressRunnable = () -> {
        if (lpPendingKey != null && !glideActive) {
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
    private final Paint glidePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Typeface serifFace = Typeface.create(Typeface.SERIF, Typeface.NORMAL);
    private final Typeface scriptFace = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL);
    private final Path coilPath = new Path();
    private final Path iconPath = new Path();
    private final RectF tmpRect = new RectF();
    private final RectF tmpInner = new RectF();

    private int lastW = 0, lastH = 0;
    private float deckLeft = 0f, deckWidth = 0f;

    public TypewriterKeyView(Context context, Prefs prefs) {
        super(context);
        this.prefs = prefs;
        this.density = context.getResources().getDisplayMetrics().density;
        this.activeLayout = KeyboardLayouts.byCode(prefs.getActiveLang());
        this.isLandscape = context.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        refreshCachedPrefs();
        strokePaint.setStyle(Paint.Style.STROKE);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(serifFace);
        hintPaint.setTextAlign(Paint.Align.CENTER);
        hintPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        spaceLabelPaint.setTextAlign(Paint.Align.CENTER);
        spaceLabelPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL));
        glidePaint.setStyle(Paint.Style.STROKE);
        glidePaint.setStrokeCap(Paint.Cap.ROUND);
        glidePaint.setStrokeJoin(Paint.Join.ROUND);
        setClickable(true);
        setFocusable(true);
        setHapticFeedbackEnabled(true);
    }

    private void refreshCachedPrefs() {
        cachedTheme = prefs.getTheme();
        cachedBs = prefs.getBsAccent();
        String bsId = prefs.getBsAccentId();
        cachedCustomBs = !"classic".equals(bsId) || "ivory".equals(cachedTheme.id);
        cachedLevers = prefs.isLeversEnabled();
        cachedPopup = prefs.isPopupEnabled();
        cachedHints = prefs.isKeyHintsEnabled();
        cachedUpper = prefs.isAlwaysUppercase();
        cachedGlide = prefs.isGlideTypeEnabled();
        String feel = prefs.getKeyFeel();
        cachedDrop = "soft".equals(feel) ? dp(1.8f) : ("heavy".equals(feel) ? dp(3.4f) : dp(2.5f));
        cachedSpaceMode = prefs.getSpacebarMode();
        cachedFancyFont = prefs.getFancyFont();
        cachedIncognito = prefs.isIncognitoMode();
        cachedNumRow = !isPreview && prefs.isNumberRowEnabled();
        cachedOneHand = isPreview ? "off" : prefs.getOneHandedMode();
        cachedSplit = !isPreview && prefs.isSplitLandscape();
        cachedEnabledLangCount = prefs.getEnabledLangs().size();
        cachedLocale = "en".equals(activeLayout.code) ? Locale.US : new Locale(activeLayout.code);
        cachedShape = prefs.getKeyShape();
        cachedSpacing = prefs.getKeySpacing();
        cachedSmartTap = prefs.isSmartTapEnabled();
        cachedAnimLevers = prefs.isAnimatedLevers();
    }

    /** Computes ideal height in pixels for Portrait vs Landscape, Height preference, and Number Row. */
    public static int recommendedHeightPx(Context ctx, Prefs prefs, boolean isPreviewMode) {
        float d = ctx.getResources().getDisplayMetrics().density;
        int screenH = ctx.getResources().getDisplayMetrics().heightPixels;
        boolean land = !isPreviewMode && ctx.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        String hMode = prefs.getKbHeight();
        boolean numRow = !isPreviewMode && prefs.isNumberRowEnabled();

        float baseDp;
        if (land) {
            baseDp = "compact".equals(hMode) ? 148f : ("tall".equals(hMode) ? 192f : 170f);
            if (numRow) baseDp += 26f;
            int maxAllowed = Math.max((int) (136f * d), (int) (screenH * 0.58f - 40f * d));
            return Math.min((int) (baseDp * d), maxAllowed);
        } else {
            baseDp = "compact".equals(hMode) ? 236f : ("tall".equals(hMode) ? 306f : 272f);
            if (numRow) baseDp += 38f;
            return (int) (baseDp * d);
        }
    }

    private float dp(float v) { return v * density; }

    public KeyboardLayouts.Layout getActiveLayout() { return activeLayout; }

    public void reloadLanguage() {
        KeyboardLayouts.Layout next = KeyboardLayouts.byCode(prefs.getActiveLang());
        activeLayout = next;
        layer = KeyboardLayer.ABC;
        shiftState = next.isCased ? ShiftState.ONCE : ShiftState.OFF;
        likelyNext = null;
        releaseAnims.clear();
        refreshCachedPrefs();
        clearLongPress();
        clearGlide();
        invalidateCache();
        rebuildKeys();
        invalidate();
    }

    public void setLayer(KeyboardLayer l) {
        this.layer = l;
        releaseAnims.clear();
        clearLongPress();
        clearGlide();
        invalidateCache();
        rebuildKeys();
        invalidate();
    }

    public void setShiftState(ShiftState s) {
        if (this.shiftState == s) return;
        this.shiftState = s;
        if (!activeLayout.isCased && layer == KeyboardLayer.ABC) {
            rebuildKeys();
            invalidateCache();
        } else if (!(cachedUpper && activeLayout.isCased && layer == KeyboardLayer.ABC)) {
            // Only rebuild bitmap when keycap legends actually toggle lowercase <-> uppercase!
            invalidateCache();
        }
        invalidate();
    }

    public void setEnterLabel(String lbl) {
        if (Objects.equals(this.enterLabel, lbl)) return;
        this.enterLabel = lbl;
        invalidateCache();
        invalidate();
    }

    public void refreshTheme() {
        isLandscape = !isPreview && getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        KeyboardLayouts.Layout next = KeyboardLayouts.byCode(prefs.getActiveLang());
        activeLayout = next;
        refreshCachedPrefs();
        invalidateCache();
        rebuildKeys();
        requestLayout();
        invalidate();
    }

    public void invalidateCache() {
        baseCacheKey = "";
    }

    private String currentCacheKey(int w, int h, TypewriterTheme t) {
        boolean shiftInBase = !(cachedUpper && activeLayout.isCased && layer == KeyboardLayer.ABC);
        return w + "x" + h + "|" + t.id + "|" + cachedCustomBs + "|" + cachedBs.id + "|" + activeLayout.code
            + "|" + layer + "|" + (shiftInBase ? shiftState : "BASE") + "|" + enterLabel
            + "|" + cachedLevers + "|" + cachedAnimLevers + "|" + cachedHints + "|" + cachedUpper
            + "|" + cachedNumRow + "|" + cachedOneHand + "|" + cachedSplit
            + "|" + cachedSpaceMode + "|" + cachedIncognito + "|" + cachedEnabledLangCount
            + "|" + isLandscape + "|" + cachedFancyFont + "|" + cachedShape + "|" + cachedSpacing;
    }

    private String[] getLongPressOptions(String keyId) {
        if (layer == KeyboardLayer.ABC) return activeLayout.longPress.get(keyId);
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
        spaceCursorSteps = 0;
    }

    private void clearGlide() {
        glidePointerId = -1;
        glideStartKey = null;
        glideActive = false;
        glideTotalDist = 0f;
        glideSeq.setLength(0);
        glideCount = 0;
        glidePath.reset();
    }

    private boolean isKeyPressed(KeySpec k) {
        if (activePointers.isEmpty()) return false;
        return activePointers.containsValue(k);
    }

    @Override protected void onMeasure(int wSpec, int hSpec) {
        int w = MeasureSpec.getSize(wSpec);
        int targetH = recommendedHeightPx(getContext(), prefs, isPreview);
        setMeasuredDimension(w, resolveSize(targetH, hSpec));
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        isLandscape = !isPreview && getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        lastW = w; lastH = h;
        invalidateCache();
        rebuildKeys();
    }

    private void rebuildKeys() {
        keys.clear();
        float w = lastW, h = lastH;
        if (w < 40f || h < 40f) return;

        // One-handed mode (Portrait only)
        String oh = (!isPreview && !isLandscape) ? prefs.getOneHandedMode() : "off";
        boolean oneHand = "left".equals(oh) || "right".equals(oh);
        if (oneHand) {
            deckWidth = w * 0.80f;
            deckLeft = "left".equals(oh) ? 0f : (w - deckWidth);
            float railX = "left".equals(oh) ? deckWidth + dp(4f) : dp(4f);
            float railW = w * 0.20f - dp(8f);
            float btnH = dp(42f);
            float cy = h * 0.5f;
            keys.add(new KeySpec("__oh_expand__", "⤢", new RectF(railX, cy - btnH - dp(6f), railX + railW, cy - dp(6f)), false, false, false, false, false, false, false, false, false, true, "off"));
            keys.add(new KeySpec("__oh_flip__", "left".equals(oh) ? "→" : "←", new RectF(railX, cy + dp(6f), railX + railW, cy + btnH + dp(6f)), false, false, false, false, false, false, false, false, false, true, "left".equals(oh) ? "right" : "left"));
        } else {
            deckLeft = 0f;
            deckWidth = w;
        }

        boolean showNumRow = !isPreview && prefs.isNumberRowEnabled() && layer == KeyboardLayer.ABC;
        boolean doSplit = !isPreview && isLandscape && prefs.isSplitLandscape() && deckWidth >= dp(520f);
        boolean wide = "wide".equals(cachedSpacing);
        boolean squircle = "squircle".equals(cachedShape);

        float sidePad = isLandscape ? dp(wide ? 7f : 11f) : dp(wide ? 4.5f : 7.5f);
        float topComb = isLandscape ? dp(10f) : (showNumRow ? dp(15f) : dp(21f));
        float bottomHome = isLandscape ? dp(8f) : dp(20f);
        float usableW = deckWidth - sidePad * 2f;
        float usableH = h - topComb - bottomHome;
        int numRows = showNumRow ? 5 : 4;
        float rowGap = isLandscape ? dp(wide ? 4.0f : 5.0f) : (showNumRow ? dp(5.2f) : dp(wide ? 8.0f : 9.0f));
        float rowH = (usableH - rowGap * (numRows - 1)) / numRows;

        boolean page2 = !activeLayout.isCased && shiftState != ShiftState.OFF;
        String[] r1 = layer == KeyboardLayer.ABC ? (page2 ? activeLayout.p2r1 : activeLayout.p1r1)
            : (layer == KeyboardLayer.NUM ? R1_NUM : R1_SYM);
        String[] r2 = layer == KeyboardLayer.ABC ? (page2 ? activeLayout.p2r2 : activeLayout.p1r2)
            : (layer == KeyboardLayer.NUM ? R2_NUM : R2_SYM);
        String[] r3 = layer == KeyboardLayer.ABC ? (page2 ? activeLayout.p2r3 : activeLayout.p1r3)
            : (layer == KeyboardLayer.NUM ? R3_NUM : R3_SYM);

        float curY = topComb;
        float splitGap = doSplit ? deckWidth * 0.14f : 0f;
        int rIdx = 0;

        // Optional dedicated top Number Row (1-0)
        if (showNumRow) {
            float nrGap = isLandscape ? dp(4.0f) : dp(wide ? 3.4f : 4.0f);
            float nrH = Math.min(rowH, isLandscape ? dp(28f) : dp(35f));
            float nrY = curY + (rowH - nrH) / 2f;
            addRowKeys(NUM_ROW_KEYS, deckLeft, deckWidth, usableW, nrY, nrH, nrGap, doSplit, splitGap, true, rIdx++, squircle);
            curY += rowH + rowGap;
        }

        float baseGap = isLandscape ? dp(wide ? 4.4f : 5.2f) : dp(wide ? 3.8f : 4.8f);
        float denseGap = dp(wide ? 2.6f : 3.1f);
        float r1Gap = r1.length >= 11 ? denseGap : baseGap;
        float r2Gap = r2.length >= 11 ? denseGap : baseGap;
        float r3Gap = r3.length >= 9  ? denseGap : baseGap;
        float r4Gap = isLandscape ? dp(4.5f) : dp(wide ? 3.6f : 4.5f);

        // Row 1
        float r1CellW = (usableW - r1Gap * (r1.length - 1) - splitGap) / r1.length;
        float r1H = (isLandscape || squircle) ? rowH : Math.min(rowH, r1CellW);
        float y1 = curY + (rowH - r1H) / 2f;
        addRowKeys(r1, deckLeft, deckWidth, usableW, y1, r1H, r1Gap, doSplit, splitGap, false, rIdx++, squircle);
        curY += rowH + rowGap;

        // Row 2
        float r2CellW = (usableW - r2Gap * (r2.length - 1) - splitGap) / r2.length;
        float r2H = (isLandscape || squircle) ? rowH : Math.min(rowH, r2CellW);
        float y2 = curY + (rowH - r2H) / 2f;
        addRowKeys(r2, deckLeft, deckWidth, usableW, y2, r2H, r2Gap, doSplit, splitGap, false, rIdx++, squircle);
        curY += rowH + rowGap;

        // Row 3: Shift/Page2 + keys + Red Backspace
        int r3RowIdx = rIdx++;
        float sideMin = isLandscape ? dp(60f) : dp(42f);
        float bsMin = isLandscape ? dp(66f) : dp(44f);
        float availMid = usableW - sideMin - bsMin - r3Gap * 2f - splitGap;
        float r3KeyW;
        if (isLandscape) {
            r3KeyW = Math.min((availMid - r3Gap * (r3.length - 1)) / r3.length, rowH * 1.95f);
        } else if (squircle) {
            r3KeyW = Math.min(r1CellW + dp(1.2f), (usableW - dp(88f) - r3Gap * (r3.length + 1) - splitGap) / r3.length);
        } else {
            r3KeyW = Math.min(rowH, Math.min(r1H + dp(1.5f), (usableW - dp(92f) - r3Gap * (r3.length + 1)) / r3.length));
        }
        float r3H = (isLandscape || squircle) ? rowH : r3KeyW;
        float r3MidTotal = r3KeyW * r3.length + r3Gap * (r3.length - 1) + splitGap;
        float sideAvail = usableW - r3MidTotal - r3Gap * 2f;
        float shiftW = Math.max(sideMin, sideAvail * 0.48f);
        float bsW = Math.max(bsMin, sideAvail * 0.52f);
        float startX = deckLeft + (deckWidth - (shiftW + r3Gap + r3MidTotal + r3Gap + bsW)) / 2f;
        float y3 = curY + (rowH - r3H) / 2f;

        String leftLbl = layer == KeyboardLayer.ABC ? (activeLayout.isCased ? "⇧" : activeLayout.page2Label)
            : (layer == KeyboardLayer.NUM ? "#+=" : "123");
        keys.add(new KeySpec(
            layer == KeyboardLayer.ABC ? "__shift__" : "__sym__", leftLbl,
            new RectF(startX, y3, startX + shiftW, y3 + r3H),
            false, false, layer == KeyboardLayer.ABC, false, false, false, false, layer != KeyboardLayer.ABC,
            false, false, null, r3RowIdx
        ));
        float x = startX + shiftW + r3Gap;
        int splitIdx = (r3.length + 1) / 2;
        for (int i = 0; i < r3.length; i++) {
            if (doSplit && i == splitIdx) x += splitGap;
            String ch = r3[i];
            keys.add(new KeySpec(ch, ch, new RectF(x, y3, x + r3KeyW, y3 + r3H), true, false, false, false, false, false, false, false, false, false, null, r3RowIdx));
            x += r3KeyW + r3Gap;
        }
        keys.add(new KeySpec("__bs__", "⌫", new RectF(x, y3, x + bsW, y3 + r3H), false, true, false, false, false, false, false, false, false, false, null, r3RowIdx));
        curY += rowH + rowGap;

        // Row 4: [123/ABC] [Emoji] [Spacebar (or Split Spacebars)] [Period] [Return]
        int r4RowIdx = rIdx;
        float pillH4 = (isLandscape || squircle) ? Math.min(rowH, dp(45f)) : Math.min(rowH, dp(41f));
        float y4 = curY + (rowH - pillH4) / 2f;
        float numW = Math.max(dp(48f), usableW * (isLandscape ? 0.11f : 0.145f));
        float enterW = Math.max(dp(64f), usableW * (isLandscape ? 0.155f : 0.205f));
        float dotW = isLandscape ? Math.max(pillH4 * 1.15f, usableW * 0.075f) : Math.min(pillH4, dp(42f));
        float emojiW = isLandscape ? Math.max(pillH4 * 1.15f, usableW * 0.075f) : Math.min(pillH4, dp(42f));
        float spaceTotal = usableW - numW - emojiW - dotW - enterW - r4Gap * 4f - splitGap;
        x = deckLeft + sidePad;

        keys.add(new KeySpec("__layer__", layer == KeyboardLayer.ABC ? "123" : activeLayout.shortCode,
            new RectF(x, y4, x + numW, y4 + pillH4), false, false, false, false, false, false, true, false, false, false, null, r4RowIdx));
        x += numW + r4Gap;
        keys.add(new KeySpec("__emoji__", "☺",
            new RectF(x, y4, x + emojiW, y4 + pillH4), !isLandscape && !squircle, false, false, false, false, true, false, false, false, false, null, r4RowIdx));
        x += emojiW + r4Gap;
        if (doSplit) {
            float s1 = spaceTotal * 0.50f;
            float s2 = spaceTotal - s1;
            keys.add(new KeySpec("__space__", "", new RectF(x, y4, x + s1, y4 + pillH4), false, false, false, true, false, false, false, false, false, false, null, r4RowIdx));
            x += s1 + splitGap;
            keys.add(new KeySpec("__space2__", "", new RectF(x, y4, x + s2, y4 + pillH4), false, false, false, true, false, false, false, false, false, false, null, r4RowIdx));
            x += s2 + r4Gap;
        } else {
            keys.add(new KeySpec("__space__", "", new RectF(x, y4, x + spaceTotal, y4 + pillH4), false, false, false, true, false, false, false, false, false, false, null, r4RowIdx));
            x += spaceTotal + r4Gap;
        }
        String dot = layer == KeyboardLayer.ABC ? activeLayout.periodChar : ".";
        keys.add(new KeySpec(dot, dot,
            new RectF(x, y4, x + dotW, y4 + pillH4), !isLandscape && !squircle, false, false, false, false, false, false, false, false, false, null, r4RowIdx));
        x += dotW + r4Gap;
        keys.add(new KeySpec("__enter__", "↵",
            new RectF(x, y4, x + enterW, y4 + pillH4), false, false, false, false, true, false, false, false, false, false, null, r4RowIdx));

        // Compute contiguous non-overlapping Voronoi hitRect cells per row (zero dead gaps between keys!)
        computeContiguousHitRects(r3RowIdx, r4RowIdx, deckLeft, deckLeft + deckWidth, h);

        // Build live letter center coordinate map for SHARK2 geometric glide decoding!
        letterCoords.clear();
        shiftKeySpec = null;
        float sumW = 0f;
        int cntW = 0;
        for (KeySpec k : keys) {
            if (k.isShift) shiftKeySpec = k;
            if (layer == KeyboardLayer.ABC && k.isRound && !k.isEmoji && !k.isNumRow && !k.isRail
                && k.label.length() == 1 && !activeLayout.periodChar.equals(k.id) && !".".equals(k.id)) {
                char ch = k.label.toLowerCase(cachedLocale).charAt(0);
                letterCoords.put(ch, new float[]{k.rect.centerX(), k.rect.centerY()});
                sumW += k.rect.width();
                cntW++;
            }
        }
        avgKeyUnit = cntW > 0 ? (sumW / cntW) : dp(34f);
    }

    private void computeContiguousHitRects(int r3RowIdx, int r4RowIdx, float leftBound, float rightBound, float viewH) {
        List<List<KeySpec>> rows = new ArrayList<>();
        for (int i = 0; i <= r4RowIdx; i++) rows.add(new ArrayList<>());
        for (KeySpec k : keys) {
            if (k.isRail || k.rowIdx < 0 || k.rowIdx > r4RowIdx) continue;
            rows.get(k.rowIdx).add(k);
        }
        float[] rowTops = new float[r4RowIdx + 1];
        float[] rowBots = new float[r4RowIdx + 1];
        for (int r = 0; r <= r4RowIdx; r++) {
            List<KeySpec> rk = rows.get(r);
            if (rk.isEmpty()) continue;
            rk.sort(Comparator.comparingDouble(a -> a.rect.left));
            float mn = Float.MAX_VALUE, mx = -Float.MAX_VALUE;
            for (KeySpec k : rk) {
                mn = Math.min(mn, k.rect.top);
                mx = Math.max(mx, k.rect.bottom);
            }
            rowTops[r] = mn;
            rowBots[r] = mx;
        }
        for (int r = 0; r <= r4RowIdx; r++) {
            List<KeySpec> rk = rows.get(r);
            if (rk.isEmpty()) continue;
            float hitTop = (r == 0) ? Math.max(0f, rowTops[r] - dp(6f)) : (rowBots[r - 1] + rowTops[r]) * 0.5f;
            float hitBot = (r == r4RowIdx) ? viewH : (rowBots[r] + rowTops[r + 1]) * 0.5f;
            // Slightly protect Row 3 (b/n/m) from accidental Spacebar edge hits
            if (r == r3RowIdx && r4RowIdx > r3RowIdx) hitBot = Math.min(rowTops[r4RowIdx] - dp(1f), hitBot + dp(3f));
            if (r == r4RowIdx && r3RowIdx >= 0) hitTop = Math.max(hitTop + dp(3f), rowBots[r3RowIdx] + dp(1f));
            for (int i = 0; i < rk.size(); i++) {
                KeySpec k = rk.get(i);
                float hl = (i == 0) ? leftBound : (rk.get(i - 1).rect.right + k.rect.left) * 0.5f;
                float hr = (i == rk.size() - 1) ? rightBound : (k.rect.right + rk.get(i + 1).rect.left) * 0.5f;
                k.hitRect.set(hl, hitTop, hr, hitBot);
            }
        }
    }

    private void addRowKeys(String[] chars, float areaLeft, float areaW, float usableW, float y, float keyH, float gap, boolean doSplit, float splitGap, boolean isNumRow, int rowIdx, boolean squircle) {
        int n = chars.length;
        float availW = usableW - gap * (n - 1) - splitGap;
        float keyW = availW / n;
        if (!isLandscape && !squircle) {
            keyW = Math.min(keyH, keyW);
        } else if (isLandscape) {
            keyW = Math.min(keyW, keyH * 2.05f);
        }
        float totalW = keyW * n + gap * (n - 1) + splitGap;
        float x = areaLeft + (areaW - totalW) / 2f;
        int splitIdx = (n + 1) / 2;
        for (int i = 0; i < n; i++) {
            if (doSplit && i == splitIdx) x += splitGap;
            String ch = chars[i];
            keys.add(new KeySpec(ch, ch, new RectF(x, y, x + keyW, y + keyH), true, false, false, false, false, false, false, false, isNumRow, false, null, rowIdx));
            x += keyW + gap;
        }
    }

    private void computeLongPressStrip(KeySpec key, String[] opts) {
        lpCellW = dp(36f);
        float stripH = dp(isLandscape ? 38f : 44f);
        float pad = dp(5f);
        float stripW = opts.length * lpCellW + pad * 2f;
        float maxW = getWidth() - dp(12f);
        if (stripW > maxW) {
            lpCellW = (maxW - pad * 2f) / opts.length;
            stripW = maxW;
        }
        float left = key.rect.centerX() - stripW / 2f;
        left = Math.max(dp(6f), Math.min(getWidth() - stripW - dp(6f), left));
        float bot = key.rect.top - dp(5f);
        float top = Math.max(dp(2f), bot - stripH);
        lpStripRect.set(left, top, left + stripW, top + stripH);
    }

    private void ensureBaseBitmap(TypewriterTheme t, TypewriterTheme.BackspaceAccent bs, int w, int h) {
        String key = currentCacheKey(w, h, t);
        if (baseBitmap != null && !baseBitmap.isRecycled() && key.equals(baseCacheKey)
            && baseBitmap.getWidth() == w && baseBitmap.getHeight() == h) {
            return;
        }
        if (baseBitmap != null && (baseBitmap.getWidth() != w || baseBitmap.getHeight() != h || baseBitmap.isRecycled())) {
            if (!baseBitmap.isRecycled()) baseBitmap.recycle();
            baseBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        } else if (baseBitmap == null) {
            baseBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        }
        Canvas bc = new Canvas(baseBitmap);
        bc.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR);

        // 1. Deck background gradient
        paint.setShader(new LinearGradient(0f, 0f, 0f, h, t.deckTop, t.deckBottom, Shader.TileMode.CLAMP));
        paint.setStyle(Paint.Style.FILL);
        bc.drawRect(0f, 0f, w, h, paint);
        paint.setShader(null);

        // 2. Mechanical comb slots, steel levers & idle springs (cached ONCE!)
        if (cachedLevers && !keys.isEmpty()) {
            drawMechanicalUndercarriage(bc, t, w, h);
        }

        // 3. Unpressed keycaps (force Shift OFF in cached base when legends stay uppercase!)
        boolean shiftDynamic = cachedUpper && activeLayout.isCased && layer == KeyboardLayer.ABC;
        for (KeySpec k : keys) {
            drawKeycap(bc, k, t, bs, false, 0f, shiftDynamic && k.isShift);
        }

        // 4. Home indicator pill (subtle in landscape)
        if (!isLandscape) {
            float bw = dp(122f), bh = dp(4f);
            paint.setColor(t.homeBar);
            bc.drawRoundRect((w - bw) / 2f, h - dp(9f), (w + bw) / 2f, h - dp(9f) + bh, bh / 2f, bh / 2f, paint);
        }
        // Subtle incognito indicator dot if private mode is ON
        if (cachedIncognito) {
            paint.setColor(Color.parseColor("#6366F1"));
            bc.drawCircle(w - dp(10f), dp(8f), dp(3f), paint);
        }
        baseCacheKey = key;
    }

    private float keyOuterRadius(KeySpec k, float height) {
        boolean useSquircle = "squircle".equals(cachedShape);
        float maxRad = height / 2f;
        if (k.isRail) return dp(12f);
        if (k.isRound) return useSquircle ? Math.min(maxRad, dp(isLandscape ? 8f : 10f)) : (isLandscape ? dp(9.5f) : maxRad);
        return useSquircle ? Math.min(maxRad, dp(isLandscape ? 8.5f : 11f)) : maxRad;
    }

    private float animFactorFor(KeySpec k, long nowMs) {
        if (isKeyPressed(k)) return 1f;
        Long rel = releaseAnims.get(k);
        if (rel == null) return 0f;
        long dt = nowMs - rel;
        if (dt >= 95L) return 0f;
        float t = 1f - (dt / 95f);
        return t * t; // crisp damped spring-back curve
    }

    @Override protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        TypewriterTheme t = cachedTheme != null ? cachedTheme : prefs.getTheme();
        TypewriterTheme.BackspaceAccent bs = cachedBs != null ? cachedBs : prefs.getBsAccent();

        ensureBaseBitmap(t, bs, w, h);
        if (baseBitmap != null && !baseBitmap.isRecycled()) {
            canvas.drawBitmap(baseBitmap, 0f, 0f, null);
        }

        long nowMs = android.os.SystemClock.uptimeMillis();
        boolean needNextFrame = false;

        // Clean up finished release animations without allocating iterators
        if (!releaseAnims.isEmpty()) {
            expiredAnims.clear();
            for (Map.Entry<KeySpec, Long> e : releaseAnims.entrySet()) {
                if (nowMs - e.getValue() >= 95L) expiredAnims.add(e.getKey());
            }
            for (int i = 0; i < expiredAnims.size(); i++) releaseAnims.remove(expiredAnims.get(i));
            if (!releaseAnims.isEmpty()) needNextFrame = true;
        }

        // Dynamic animated typewriter mechanism: hammer flicks, stem drop & spring compression!
        if (cachedLevers && cachedAnimLevers && (!activePointers.isEmpty() || !releaseAnims.isEmpty())) {
            drawDynamicMechanism(canvas, t, w, h, nowMs);
        }

        // Dynamic Shift indicator overlay (zero full-deck rebuild on H -> e -> l -> l -> o!)
        if (cachedUpper && activeLayout.isCased && layer == KeyboardLayer.ABC
            && shiftKeySpec != null && shiftState != ShiftState.OFF && !isKeyPressed(shiftKeySpec)) {
            drawKeycap(canvas, shiftKeySpec, t, bs, true, 0f, false);
        }

        // Redraw active pressed keys + springing-back keys with exact matching outer radius (fixes squircle ghosting!)
        if (!activePointers.isEmpty()) {
            for (KeySpec k : activePointers.values()) {
                float drop = cachedDrop * (k.isSpace ? 0.9f : 1.0f);
                drawPressedKeyWithAnim(canvas, k, t, bs, drop, 1f);
            }
        }
        if (!releaseAnims.isEmpty()) {
            for (KeySpec k : releaseAnims.keySet()) {
                if (isKeyPressed(k)) continue;
                float af = animFactorFor(k, nowMs);
                if (af > 0.02f) {
                    drawPressedKeyWithAnim(canvas, k, t, bs, cachedDrop * af, af);
                }
            }
        }

        // Live Spacebar Trackpad Cursor Overlay (clearly shows cursor rail & moving thumb dot!)
        if (spaceSwiped && "cursor".equals(cachedSpaceMode) && spacePointerId != -1) {
            KeySpec spKey = findSpaceKey();
            if (spKey != null) drawSpaceTrackpadOverlay(canvas, spKey, t);
        }

        // Glide ribbon trail (zero PointF allocation!)
        if (glideActive && glideCount >= 2) {
            glidePath.reset();
            glidePath.moveTo(glideX[0], glideY[0]);
            for (int i = 1; i < glideCount; i++) {
                float px = glideX[i - 1], py = glideY[i - 1];
                float cx = glideX[i], cy = glideY[i];
                glidePath.quadTo(px, py, (px + cx) * 0.5f, (py + cy) * 0.5f);
            }
            glidePath.lineTo(glideX[glideCount - 1], glideY[glideCount - 1]);
            glidePaint.setColor(t.accent);
            glidePaint.setAlpha(95);
            glidePaint.setStrokeWidth(dp(8f));
            canvas.drawPath(glidePath, glidePaint);
            glidePaint.setAlpha(235);
            glidePaint.setStrokeWidth(dp(3.2f));
            canvas.drawPath(glidePath, glidePaint);
        }

        // Long-press symbol/number strip or single key pop-up bubble
        if (lpActiveKey != null && lpOptions != null) {
            drawLongPressStrip(canvas, t);
        } else if (!glideActive && !spaceSwiped && cachedPopup && !activePointers.isEmpty()) {
            for (KeySpec k : activePointers.values()) {
                if (k.label.length() >= 1 && k.label.length() <= 2 && k.isRound && !k.isEmoji && !k.isRail) {
                    drawPopup(canvas, k, t);
                }
            }
        }

        if (needNextFrame) {
            postInvalidateOnAnimation();
        }
    }

    private KeySpec findSpaceKey() {
        for (KeySpec k : keys) if (k.isSpace) return k;
        return null;
    }

    private void drawPressedKeyWithAnim(Canvas canvas, KeySpec k, TypewriterTheme t, TypewriterTheme.BackspaceAccent bs, float drop, float af) {
        tmpRect.set(k.rect);
        tmpRect.inset(-dp(0.6f), -dp(0.6f));
        float rad = keyOuterRadius(k, tmpRect.height());
        paint.setColor(t.deckBottom);
        paint.setAlpha(235);
        canvas.drawRoundRect(tmpRect, rad, rad, paint);
        paint.setAlpha(255);
        // If animated levers ON, show receding vertical mechanical stem slot right behind depressed keycap
        if (cachedLevers && cachedAnimLevers && !k.isRail && !k.isSpace) {
            float cx = k.rect.centerX();
            float sw = dp(2.4f);
            paint.setColor(t.leverDark);
            paint.setAlpha((int) (175 * af));
            canvas.drawRoundRect(cx - sw, k.rect.top - dp(1f), cx + sw, k.rect.top + drop + dp(4f), sw, sw, paint);
            paint.setAlpha(255);
        }
        drawKeycap(canvas, k, t, bs, af > 0.35f, drop, false);
    }

    private void drawSpaceTrackpadOverlay(Canvas canvas, KeySpec sp, TypewriterTheme t) {
        tmpRect.set(sp.rect);
        tmpRect.inset(dp(2f), dp(2f));
        float rad = keyOuterRadius(sp, tmpRect.height());
        paint.setColor(t.accentSoft);
        canvas.drawRoundRect(tmpRect, rad, rad, paint);
        strokePaint.setColor(t.accent);
        strokePaint.setStrokeWidth(dp(1.4f));
        canvas.drawRoundRect(tmpRect, rad, rad, strokePaint);

        float pad = dp(16f);
        float railL = tmpRect.left + pad;
        float railR = tmpRect.right - pad;
        float cy = tmpRect.centerY();
        strokePaint.setColor(t.accent);
        strokePaint.setAlpha(110);
        strokePaint.setStrokeWidth(dp(2.5f));
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        canvas.drawLine(railL, cy, railR, cy, strokePaint);
        strokePaint.setAlpha(255);

        float tx = Math.max(railL, Math.min(railR, spaceThumbX));
        paint.setColor(t.accent);
        canvas.drawCircle(tx, cy, dp(7.5f), paint);
        paint.setColor(Color.WHITE);
        canvas.drawCircle(tx, cy, dp(3.0f), paint);

        spaceLabelPaint.setColor(t.accentInk);
        spaceLabelPaint.setTextSize(dp(8.8f));
        String dirLbl = spaceCursorSteps == 0 ? "◀  CURSOR  ▶" : (spaceCursorSteps > 0 ? "CURSOR  +" + spaceCursorSteps + " ▶" : "◀ " + spaceCursorSteps + "  CURSOR");
        canvas.drawText(dirLbl, tmpRect.centerX(), tmpRect.top + dp(11f), spaceLabelPaint);
    }

    private void drawDynamicMechanism(Canvas canvas, TypewriterTheme t, float w, float h, long nowMs) {
        // Compute top row reference for comb hammer flicks
        float topRowY = Float.MAX_VALUE;
        KeySpec space1 = null, space2 = null;
        for (KeySpec k : keys) {
            if (k.isRail) continue;
            if (k.isSpace) { if (space1 == null) space1 = k; else space2 = k; }
            if (k.isRound && !k.isEmoji && !k.isNumRow) topRowY = Math.min(topRowY, k.rect.top);
        }
        if (topRowY == Float.MAX_VALUE) return;

        // 1. Typebar hammer flick in top comb slot directly above each pressed/springing key!
        if (!isLandscape) {
            float sh = dp(11f);
            float baseSy = Math.max(dp(4f), topRowY - dp(17f));
            for (KeySpec k : activePointers.values()) {
                if (k.isRail || k.isSpace) continue;
                drawHammerFlick(canvas, k.rect.centerX(), baseSy, sh, 1f, t);
            }
            for (KeySpec k : releaseAnims.keySet()) {
                if (k.isRail || k.isSpace || isKeyPressed(k)) continue;
                float af = animFactorFor(k, nowMs);
                if (af > 0.05f) drawHammerFlick(canvas, k.rect.centerX(), baseSy, sh, af, t);
            }
        }

        // 2. Dynamic Spacebar coiled spring compression + return linkage drop!
        if (space1 != null && !isLandscape) {
            float spAf = animFactorFor(space1, nowMs);
            if (space2 != null) spAf = Math.max(spAf, animFactorFor(space2, nowMs));
            if (spAf > 0.02f) {
                float lx = space1.rect.left + space1.rect.width() * 0.22f;
                float rx = (space2 != null ? space2.rect.right : space1.rect.right) - space1.rect.width() * 0.22f;
                float sy0 = space1.rect.bottom - dp(3f);
                float baseH = dp(16f);
                // Clear static springs under spacebar first
                paint.setColor(t.deckBottom);
                canvas.drawRect(lx - dp(10f), sy0 - dp(1f), lx + dp(10f), h - dp(10f), paint);
                canvas.drawRect(rx - dp(10f), sy0 - dp(1f), rx + dp(10f), h - dp(10f), paint);
                float pressDrop = cachedDrop * 1.4f * spAf;
                drawSpring(canvas, lx, sy0 + pressDrop, Math.max(dp(7f), baseH - pressDrop), dp(6.0f), t);
                drawSpring(canvas, rx, sy0 + pressDrop, Math.max(dp(7f), baseH - pressDrop), dp(6.0f), t);
            }
        }
    }

    private void drawHammerFlick(Canvas canvas, float cx, float baseSy, float sh, float af, TypewriterTheme t) {
        float lift = dp(4.5f) * af;
        float hw = dp(2.2f);
        paint.setColor(t.accent);
        paint.setAlpha((int) (200 * af));
        canvas.drawRoundRect(cx - hw, baseSy - lift, cx + hw, baseSy + sh - lift * 0.4f, dp(1.2f), dp(1.2f), paint);
        paint.setColor(t.leverLight);
        paint.setAlpha((int) (235 * af));
        canvas.drawRoundRect(cx - hw * 0.7f, baseSy - lift, cx + hw * 0.7f, baseSy + dp(3.5f) - lift, dp(1f), dp(1f), paint);
        paint.setAlpha(255);
    }

    private void drawMechanicalUndercarriage(Canvas canvas, TypewriterTheme t, float w, float h) {
        if (keys.size() < 10) return;
        float minKeyX = Float.MAX_VALUE, maxKeyX = 0f, topRowY = Float.MAX_VALUE;
        KeySpec space1 = null, space2 = null;
        int countTop = 0;
        for (KeySpec k : keys) {
            if (k.isRail) continue;
            if (k.isSpace) { if (space1 == null) space1 = k; else space2 = k; }
            if (k.isRound && !k.isEmoji && !k.isNumRow) {
                minKeyX = Math.min(minKeyX, k.rect.centerX());
                maxKeyX = Math.max(maxKeyX, k.rect.centerX());
                topRowY = Math.min(topRowY, k.rect.top);
                countTop++;
            }
        }
        if (countTop < 4 || minKeyX >= maxKeyX) return;

        // Clean, uncluttered comb slots along the top rail (13 evenly aligned slots in portrait)
        if (!isLandscape) {
            int slots = 13;
            float slMin = minKeyX + dp(4f), slMax = maxKeyX - dp(4f);
            float sw = dp(2.6f), sh = dp(10.5f);
            for (int i = 0; i < slots; i++) {
                float u = (float) i / (slots - 1);
                float sx = slMin + (slMax - slMin) * u;
                float norm = (u - 0.5f) * 2f;
                float sy = Math.max(dp(4f), topRowY - dp(16.5f) + norm * norm * dp(3.2f));
                paint.setColor(t.slotBg);
                paint.setAlpha(150);
                canvas.drawRoundRect(sx - sw / 2f, sy, sx + sw / 2f, sy + sh, dp(1.2f), dp(1.2f), paint);
            }
            paint.setAlpha(255);
        }

        // Refined aligned vertical stems under Row 1 columns only (eliminates messy crisscrossing rod clutter!)
        float spaceBot = space1 != null ? space1.rect.bottom : h - dp(20f);
        float rodThick = isLandscape ? dp(1.6f) : dp(2.0f);
        float rTopRef = Math.max(dp(6f), topRowY - dp(isLandscape ? 6f : 11f));
        float rBot = Math.min(h - dp(isLandscape ? 10f : 22f), spaceBot - dp(8f));
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        for (KeySpec k : keys) {
            if (k.isRail || k.isNumRow || k.rowIdx != (cachedNumRow ? 1 : 0)) continue;
            if (!k.isRound || k.isEmoji) continue;
            float cx = k.rect.centerX();
            strokePaint.setShader(null);
            strokePaint.setColor(t.leverDark);
            strokePaint.setAlpha(t.isDark ? 90 : 52);
            strokePaint.setStrokeWidth(rodThick);
            canvas.drawLine(cx, rTopRef, cx, rBot, strokePaint);
        }
        strokePaint.setAlpha(255);

        // Twin coiled Spacebar springs (visibly compress when Spacebar is tapped!)
        if (space1 != null && !isLandscape) {
            float lx = space1.rect.left + space1.rect.width() * 0.22f;
            float rx = (space2 != null ? space2.rect.right : space1.rect.right) - space1.rect.width() * 0.22f;
            float sy0 = space1.rect.bottom - dp(3f);
            float spH = dp(16f);
            drawSpring(canvas, lx, sy0, spH, dp(6.0f), t);
            drawSpring(canvas, rx, sy0, spH, dp(6.0f), t);
        }
    }

    private void drawSpring(Canvas canvas, float cx, float y0, float totalH, float hw, TypewriterTheme t) {
        coilPath.reset();
        coilPath.moveTo(cx, y0);
        int turns = 4;
        float step = totalH / (turns * 2f);
        for (int i = 0; i < turns; i++) {
            coilPath.lineTo(cx + hw, y0 + step * (i * 2 + 1));
            coilPath.lineTo(cx - hw, y0 + step * (i * 2 + 2));
        }
        coilPath.lineTo(cx, y0 + totalH);
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        strokePaint.setStrokeJoin(Paint.Join.ROUND);

        canvas.save();
        canvas.translate(dp(1.2f), dp(1.1f));
        strokePaint.setShader(null);
        strokePaint.setColor(t.leverShadow);
        strokePaint.setStrokeWidth(dp(2.4f));
        canvas.drawPath(coilPath, strokePaint);
        canvas.restore();

        strokePaint.setShader(new LinearGradient(cx - hw, y0, cx + hw, y0,
            new int[]{t.springDark, t.springLight, t.springDark},
            new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        strokePaint.setStrokeWidth(dp(1.9f));
        canvas.drawPath(coilPath, strokePaint);
        strokePaint.setShader(null);

        paint.setColor(t.leverDark);
        canvas.drawRoundRect(cx - dp(4.2f), y0 + totalH - dp(1.4f), cx + dp(4.2f), y0 + totalH + dp(1.4f), dp(1f), dp(1f), paint);
    }

    private void drawKeycap(Canvas canvas, KeySpec k, TypewriterTheme t, TypewriterTheme.BackspaceAccent bs, boolean pressed, float drop, boolean forceShiftOff) {
        tmpRect.set(k.rect);
        if (pressed && drop > 0f) {
            tmpRect.inset(dp(0.8f), dp(0.8f));
            tmpRect.offset(0f, drop);
        }
        float rad = keyOuterRadius(k, tmpRect.height());

        // Rail buttons (One-Handed mode)
        if (k.isRail) {
            paint.setColor(t.drawerCard);
            canvas.drawRoundRect(tmpRect, rad, rad, paint);
            strokePaint.setColor(t.drawerBorder);
            strokePaint.setStrokeWidth(dp(1f));
            canvas.drawRoundRect(tmpRect, rad, rad, strokePaint);
            textPaint.setTypeface(scriptFace);
            textPaint.setColor(t.accentInk);
            textPaint.setTextSize(dp(18f));
            Paint.FontMetrics fm = textPaint.getFontMetrics();
            canvas.drawText(k.label, tmpRect.centerX(), tmpRect.centerY() - (fm.ascent + fm.descent) / 2f, textPaint);
            return;
        }

        // Refined soft elevation shadow
        paint.setColor(t.isDark ? 0x55000000 : 0x2018202C);
        float shOff = (pressed && drop > 0f) ? dp(0.6f) : dp(1.7f);
        tmpInner.set(tmpRect.left, tmpRect.top + shOff, tmpRect.right, tmpRect.bottom + shOff);
        canvas.drawRoundRect(tmpInner, rad, rad, paint);

        // Sleek thin metallic chrome rim (cleaner & less cluttered than thick 2.2dp borders!)
        if (!pressed) {
            paint.setShader(new LinearGradient(tmpRect.left, tmpRect.top, tmpRect.right, tmpRect.bottom,
                new int[]{t.rimLight, t.rimMid, t.rimDark},
                new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(tmpRect, rad, rad, paint);
            paint.setShader(null);
        } else {
            paint.setColor(t.rimMid);
            canvas.drawRoundRect(tmpRect, rad, rad, paint);
        }

        float rim = isLandscape ? dp(1.2f) : dp(1.35f);
        tmpInner.set(tmpRect.left + rim, tmpRect.top + rim, tmpRect.right - rim, tmpRect.bottom - rim);
        float inRad = Math.max(dp(4f), rad - rim * 0.7f);

        ShiftState effShift = forceShiftOff ? ShiftState.OFF : shiftState;
        if (k.isBackspace) {
            int top = cachedCustomBs ? bs.top : t.bsTop;
            int mid = cachedCustomBs ? bs.mid : t.bsMid;
            int bot = cachedCustomBs ? bs.bottom : t.bsBottom;
            if (!pressed) {
                paint.setShader(new RadialGradient(tmpInner.centerX() - tmpInner.width() * 0.14f, tmpInner.centerY() - tmpInner.height() * 0.18f,
                    Math.max(tmpInner.width(), tmpInner.height()) * 0.8f, new int[]{top, mid, bot}, new float[]{0f, 0.58f, 1f}, Shader.TileMode.CLAMP));
                canvas.drawRoundRect(tmpInner, inRad, inRad, paint);
                paint.setShader(null);
            } else {
                paint.setColor(bot);
                canvas.drawRoundRect(tmpInner, inRad, inRad, paint);
            }
            strokePaint.setColor(0x55400A05);
            strokePaint.setStrokeWidth(dp(0.8f));
            canvas.drawRoundRect(tmpInner, inRad, inRad, strokePaint);
        } else if (k.isShift && effShift == ShiftState.LOCK && activeLayout.isCased) {
            paint.setColor(t.accent);
            canvas.drawRoundRect(tmpInner, inRad, inRad, paint);
            strokePaint.setColor(t.accent);
            strokePaint.setStrokeWidth(dp(0.9f));
            canvas.drawRoundRect(tmpInner, inRad, inRad, strokePaint);
        } else {
            if (!pressed) {
                paint.setShader(new RadialGradient(tmpInner.centerX() - tmpInner.width() * 0.08f, tmpInner.centerY() - tmpInner.height() * 0.16f,
                    Math.max(tmpInner.width(), tmpInner.height()) * 0.82f, t.capCenter, t.capEdge, Shader.TileMode.CLAMP));
                canvas.drawRoundRect(tmpInner, inRad, inRad, paint);
                paint.setShader(null);
            } else {
                paint.setColor(drop > 0f ? t.capEdge : t.capCenter);
                canvas.drawRoundRect(tmpInner, inRad, inRad, paint);
            }
            if (k.isShift && effShift != ShiftState.OFF) {
                paint.setColor(t.accentSoft);
                canvas.drawRoundRect(tmpInner, inRad, inRad, paint);
                strokePaint.setColor(t.accent);
                strokePaint.setStrokeWidth(dp(1.2f));
                canvas.drawRoundRect(tmpInner, inRad, inRad, strokePaint);
            } else {
                strokePaint.setColor(t.capBorder);
                strokePaint.setStrokeWidth(dp(0.7f));
                canvas.drawRoundRect(tmpInner, inRad, inRad, strokePaint);
            }
        }

        float cx = tmpInner.centerX(), cy = tmpInner.centerY();
        if (k.isBackspace) {
            drawBackspaceIcon(canvas, cx, cy, dp(isLandscape ? 8.8f : 10.2f), cachedCustomBs ? bs.ink : t.bsInk);
        } else if (k.isShift && activeLayout.isCased) {
            int ink = effShift == ShiftState.LOCK ? Color.WHITE : (effShift == ShiftState.ONCE ? t.accentInk : t.keyInk);
            drawShiftIcon(canvas, cx, cy, dp(isLandscape ? 7.2f : 8.5f), ink, effShift != ShiftState.OFF, effShift == ShiftState.LOCK);
        } else if (k.isShift) {
            textPaint.setTypeface(scriptFace);
            textPaint.setColor(effShift != ShiftState.OFF ? t.accentInk : t.keyInk);
            textPaint.setTextSize(dp(isLandscape ? 10f : 10.5f));
            Paint.FontMetrics fm = textPaint.getFontMetrics();
            canvas.drawText(activeLayout.page2Label, cx, cy - (fm.ascent + fm.descent) / 2f, textPaint);
        } else if (k.isEmoji) {
            drawSmileyIcon(canvas, cx, cy, dp(isLandscape ? 8f : 9.2f), t.keyInk);
        } else if (k.isEnter) {
            if (enterLabel != null && !enterLabel.isEmpty()) {
                textPaint.setTypeface(serifFace);
                textPaint.setColor(t.keyInk);
                textPaint.setTextSize(dp(isLandscape ? 11.5f : 12.5f));
                Paint.FontMetrics fm = textPaint.getFontMetrics();
                canvas.drawText(enterLabel, cx, cy - (fm.ascent + fm.descent) / 2f, textPaint);
            } else {
                drawReturnIcon(canvas, cx, cy, dp(isLandscape ? 8.2f : 9.5f), t.keyInk);
            }
        } else if (k.isSpace) {
            boolean isCursorMode = "cursor".equals(cachedSpaceMode);
            String hint = isCursorMode ? "◁  " + activeLayout.nativeName + "  ▷"
                : (cachedEnabledLangCount > 1 ? ("‹  " + activeLayout.nativeName + "  ›") : activeLayout.nativeName);
            if (cachedIncognito) hint = "🕶  " + activeLayout.nativeName;
            spaceLabelPaint.setColor(t.muted);
            spaceLabelPaint.setAlpha(t.isDark ? 175 : 145);
            spaceLabelPaint.setTextSize(dp(isLandscape ? 9.2f : 10f));
            Paint.FontMetrics fm = spaceLabelPaint.getFontMetrics();
            canvas.drawText(hint, cx, cy - (fm.ascent + fm.descent) / 2f, spaceLabelPaint);
            spaceLabelPaint.setAlpha(255);
        } else {
            String[] lpArr = (!k.isNumRow && layer == KeyboardLayer.ABC && k.isRound) ? activeLayout.longPress.get(k.id) : null;
            boolean hasHint = cachedHints && lpArr != null && lpArr.length > 0 && !activeLayout.periodChar.equals(k.id);
            float legendOffY = hasHint ? dp(isLandscape ? 1.2f : 1.8f) : 0f;
            if (hasHint) {
                hintPaint.setColor(t.muted);
                hintPaint.setAlpha(t.isDark ? 140 : 120);
                hintPaint.setTextSize(dp(isLandscape ? 6.2f : 6.6f));
                float hx = tmpInner.right - dp(isLandscape ? 6.5f : 5.5f);
                canvas.drawText(lpArr[0], hx, tmpInner.top + dp(isLandscape ? 6.8f : 7.8f), hintPaint);
                hintPaint.setAlpha(255);
            }

            boolean doUpper = !k.isNumRow && layer == KeyboardLayer.ABC && activeLayout.isCased && k.isRound && !".".equals(k.id)
                && (cachedUpper || shiftState != ShiftState.OFF);
            String txt = doUpper ? k.label.toUpperCase(cachedLocale) : k.label;
            if (!"normal".equals(cachedFancyFont) && layer == KeyboardLayer.ABC && activeLayout.isCased && k.isRound && !k.isNumRow) {
                txt = FancyTextEngine.transform(txt, cachedFancyFont);
            }
            if (txt.length() == 1 && Character.getType(txt.charAt(0)) == Character.NON_SPACING_MARK) {
                txt = "◌" + txt;
            }
            textPaint.setTypeface(activeLayout.useSerif || k.isLayer || k.isSymToggle || k.isNumRow ? serifFace : scriptFace);
            textPaint.setColor(t.keyInk);
            float baseSz = k.isNumRow ? dp(isLandscape ? 12.5f : 14.5f)
                : (k.isLayer || k.isSymToggle ? dp(isLandscape ? 11.5f : 12f)
                : (activeLayout.periodChar.equals(k.id) || ".".equals(k.id) ? dp(isLandscape ? 17f : 19f)
                : (isLandscape ? dp(14.5f) : (tmpInner.width() < dp(27f) ? dp(13.8f) : dp(16f)))));
            textPaint.setTextSize(baseSz);
            Paint.FontMetrics fm = textPaint.getFontMetrics();
            canvas.drawText(txt, cx, cy + legendOffY - (fm.ascent + fm.descent) / 2f, textPaint);
        }
    }

    private void drawPopup(Canvas canvas, KeySpec k, TypewriterTheme t) {
        float pw = dp(42f), ph = dp(isLandscape ? 38f : 48f);
        float cx = Math.max(pw / 2f + dp(4f), Math.min(getWidth() - pw / 2f - dp(4f), k.rect.centerX()));
        float bot = k.rect.top - dp(4f);
        float top = Math.max(dp(2f), bot - ph);
        tmpRect.set(cx - pw / 2f, top, cx + pw / 2f, top + ph);

        paint.setColor(0x36000000);
        tmpInner.set(tmpRect.left, tmpRect.top + dp(2.5f), tmpRect.right, tmpRect.bottom + dp(2.5f));
        canvas.drawRoundRect(tmpInner, dp(12f), dp(12f), paint);

        popupPaint.setColor(t.popupBg);
        canvas.drawRoundRect(tmpRect, dp(12f), dp(12f), popupPaint);
        strokePaint.setColor(t.accent);
        strokePaint.setStrokeWidth(dp(1.2f));
        canvas.drawRoundRect(tmpRect, dp(12f), dp(12f), strokePaint);

        boolean doUpper = !k.isNumRow && layer == KeyboardLayer.ABC && activeLayout.isCased && (cachedUpper || shiftState != ShiftState.OFF);
        String txt = doUpper ? k.label.toUpperCase(cachedLocale) : k.label;
        if (!"normal".equals(cachedFancyFont) && layer == KeyboardLayer.ABC && activeLayout.isCased && !k.isNumRow) {
            txt = FancyTextEngine.transform(txt, cachedFancyFont);
        }
        textPaint.setTypeface(activeLayout.useSerif || k.isNumRow ? serifFace : scriptFace);
        textPaint.setColor(t.text);
        textPaint.setTextSize(dp(isLandscape ? 19f : 23f));
        Paint.FontMetrics fm = textPaint.getFontMetrics();
        canvas.drawText(txt, tmpRect.centerX(), tmpRect.centerY() - (fm.ascent + fm.descent) / 2f, textPaint);
    }

    private void drawLongPressStrip(Canvas canvas, TypewriterTheme t) {
        float pad = dp(5f);
        paint.setColor(0x44000000);
        tmpInner.set(lpStripRect.left, lpStripRect.top + dp(3f), lpStripRect.right, lpStripRect.bottom + dp(3f));
        canvas.drawRoundRect(tmpInner, dp(13f), dp(13f), paint);

        popupPaint.setColor(t.popupBg);
        canvas.drawRoundRect(lpStripRect, dp(13f), dp(13f), popupPaint);
        strokePaint.setColor(t.accent);
        strokePaint.setStrokeWidth(dp(1.3f));
        canvas.drawRoundRect(lpStripRect, dp(13f), dp(13f), strokePaint);

        textPaint.setTypeface(activeLayout.useSerif ? serifFace : scriptFace);
        for (int i = 0; i < lpOptions.length; i++) {
            float cellLeft = lpStripRect.left + pad + i * lpCellW;
            tmpRect.set(cellLeft, lpStripRect.top + pad, cellLeft + lpCellW, lpStripRect.bottom - pad);
            boolean sel = (i == lpSelectedIdx);
            if (sel) {
                paint.setColor(t.accent);
                canvas.drawRoundRect(tmpRect, dp(9f), dp(9f), paint);
            }
            textPaint.setColor(sel ? Color.WHITE : t.text);
            textPaint.setTextSize(dp(isLandscape ? 15f : 17.5f));
            Paint.FontMetrics fm = textPaint.getFontMetrics();
            canvas.drawText(lpOptions[i], tmpRect.centerX(), tmpRect.centerY() - (fm.ascent + fm.descent) / 2f, textPaint);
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
        strokePaint.setStrokeWidth(dp(1.75f));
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
            strokePaint.setStrokeWidth(dp(1.75f));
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
        canvas.drawCircle(cx - r * 0.34f, cy - r * 0.2f, dp(1.1f), paint);
        canvas.drawCircle(cx + r * 0.34f, cy - r * 0.2f, dp(1.1f), paint);
        tmpRect.set(cx - r * 0.5f, cy - r * 0.3f, cx + r * 0.5f, cy + r * 0.54f);
        canvas.drawArc(tmpRect, 20f, 140f, false, strokePaint);
    }

    private void drawReturnIcon(Canvas canvas, float cx, float cy, float s, int color) {
        strokePaint.setColor(color);
        strokePaint.setStrokeWidth(dp(1.85f));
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
        KeySpec hit = null;
        for (KeySpec k : keys) {
            if (k.hitRect.contains(x, y)) { hit = k; break; }
        }
        // Conservative Smart Tap Correction: only rescue outer 13% seam taps when
        // the tapped letter is nearly impossible (<=0.12) and the neighbor is strong (>=0.55).
        if (hit != null && cachedSmartTap && layer == KeyboardLayer.ABC && activeLayout.isCased
                && likelyNext != null && hit.isRound && !hit.isNumRow && !hit.isRail && hit.label.length() == 1) {
            char hc = Character.toLowerCase(hit.label.charAt(0));
            if (hc >= 'a' && hc <= 'z') {
                float hw = hit.hitRect.width();
                float edgeBand = hw * 0.13f;
                float distL = x - hit.hitRect.left;
                float distR = hit.hitRect.right - x;
                int dir = 0;
                if (distL <= edgeBand && distL < distR) dir = -1;
                else if (distR <= edgeBand && distR < distL) dir = 1;
                if (dir != 0) {
                    KeySpec nb = null;
                    float bestGap = Float.MAX_VALUE;
                    for (KeySpec k : keys) {
                        if (k == hit || k.rowIdx != hit.rowIdx || !k.isRound || k.isNumRow || k.isRail || k.label.length() != 1) continue;
                        if (dir < 0 && k.rect.centerX() < hit.rect.centerX()) {
                            float g = hit.rect.centerX() - k.rect.centerX();
                            if (g < bestGap) { bestGap = g; nb = k; }
                        } else if (dir > 0 && k.rect.centerX() > hit.rect.centerX()) {
                            float g = k.rect.centerX() - hit.rect.centerX();
                            if (g < bestGap) { bestGap = g; nb = k; }
                        }
                    }
                    if (nb != null) {
                        char nc = Character.toLowerCase(nb.label.charAt(0));
                        if (nc >= 'a' && nc <= 'z') {
                            float curScore = likelyNext[hc - 'a'];
                            float nbScore = likelyNext[nc - 'a'];
                            if (nbScore >= 0.55f && curScore <= 0.12f) {
                                hit = nb;
                            }
                        }
                    }
                }
            }
        }
        if (hit != null) return hit;

        KeySpec best = null;
        float bestScore = Float.MAX_VALUE;
        float maxDx = dp(14f), maxDy = dp(12f);
        for (KeySpec k : keys) {
            if (k.isRail) continue; // never snap accidental deck taps onto One-Handed rail!
            float dx = x < k.rect.left ? k.rect.left - x : (x > k.rect.right ? x - k.rect.right : 0f);
            float dy = y < k.rect.top ? k.rect.top - y : (y > k.rect.bottom ? y - k.rect.bottom : 0f);
            if (dx > maxDx || dy > maxDy) continue;
            float sc = dx * dx + dy * dy * 1.45f;
            if (sc < bestScore) { bestScore = sc; best = k; }
        }
        return best;
    }

    private String transformChar(String ch) {
        if (!"normal".equals(cachedFancyFont) && layer == KeyboardLayer.ABC && activeLayout.isCased) {
            return FancyTextEngine.transform(ch, cachedFancyFont);
        }
        return ch;
    }

    private void recordGlidePoint(float x, float y) {
        if (glideCount > 0) {
            float dx = x - glideX[glideCount - 1];
            float dy = y - glideY[glideCount - 1];
            float seg = (float) Math.hypot(dx, dy);
            if (seg < dp(4f)) return; // skip redundant jitter samples
            glideTotalDist += seg;
        }
        if (glideCount < MAX_GLIDE_PTS) {
            glideX[glideCount] = x;
            glideY[glideCount] = y;
            glideCount++;
        } else {
            // Downsample odd points instead of deleting the start of long words!
            int w = 0;
            for (int i = 0; i < glideCount; i += 2) {
                glideX[w] = glideX[i];
                glideY[w] = glideY[i];
                w++;
            }
            glideCount = w;
            glideX[glideCount] = x;
            glideY[glideCount] = y;
            glideCount++;
        }
    }

    private void emitNormalKey(KeySpec k) {
        if (listener == null) return;
        if (k.isShift) listener.onShiftTap();
        else if (k.isSymToggle) listener.onSymToggle();
        else if (k.isLayer) listener.onLayerToggle();
        else if (k.isEmoji) listener.onEmojiTap();
        else if (k.isEnter) listener.onEnter();
        else {
            boolean chordUpper = (shiftPointerId != -1) && activeLayout.isCased && layer == KeyboardLayer.ABC;
            if (chordUpper) shiftUsedAsChord = true;
            boolean doUpper = !k.isNumRow && layer == KeyboardLayer.ABC && activeLayout.isCased
                && !activeLayout.periodChar.equals(k.id) && !".".equals(k.id)
                && (shiftState != ShiftState.OFF || chordUpper);
            String out = doUpper ? k.label.toUpperCase(cachedLocale) : k.label;
            listener.onKeyChar(transformChar(out));
        }
    }

    private final List<Integer> flushedPids = new ArrayList<>(4);

    /** Flushes earlier held letter keys in exact order before Space/Backspace/Enter fires during fast roll-over typing! */
    private void flushPendingLettersBefore(int excludePid) {
        if (activePointers.isEmpty() || glideActive || lpActiveKey != null) return;
        flushedPids.clear();
        for (Map.Entry<Integer, KeySpec> entry : activePointers.entrySet()) {
            int p = entry.getKey();
            KeySpec pk = entry.getValue();
            if (p != excludePid && pk.isRound && !pk.isEmoji && !pk.isRail && !pk.isBackspace && !pk.isSpace && !pk.isEnter && !pk.isShift) {
                flushedPids.add(p);
            }
        }
        if (flushedPids.isEmpty()) return;
        long nowMs = android.os.SystemClock.uptimeMillis();
        for (int i = 0; i < flushedPids.size(); i++) {
            int p = flushedPids.get(i);
            KeySpec pk = activePointers.remove(p);
            if (pk != null) {
                if (p == lpPendingPid) clearLongPress();
                if (p == glidePointerId) clearGlide();
                if (cachedLevers && cachedAnimLevers) releaseAnims.put(pk, nowMs);
                emitNormalKey(pk);
            }
        }
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        int idx = e.getActionIndex();
        int pid = e.getPointerId(idx);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN: {
                float ex = e.getX(idx), ey = e.getY(idx);
                // If second thumb lands during fast roll-over typing before glide started, cancel pending glide so both letters type cleanly!
                if (e.getPointerCount() > 1 && glidePointerId != -1 && !glideActive) {
                    clearGlide();
                }
                KeySpec k = findKeyAt(ex, ey);
                if (k != null) {
                    // Preserve exact key order on fast rollover into Backspace / Space / Enter!
                    if (k.isBackspace || k.isSpace || k.isEnter) {
                        flushPendingLettersBefore(pid);
                    }
                    activePointers.put(pid, k);
                    if (k.isRail) {
                        if (listener != null) {
                            listener.onKeyFeedback("key");
                            listener.onOneHandedChange(k.railAction);
                        }
                        invalidate();
                        return true;
                    }
                    if (k.isShift && activeLayout.isCased && layer == KeyboardLayer.ABC) {
                        shiftPointerId = pid;
                        shiftUsedAsChord = false;
                    }
                    if (k.isSpace) {
                        spacePointerId = pid;
                        spaceDownX = ex;
                        spaceLastStepX = ex;
                        spaceThumbX = ex;
                        spaceCursorSteps = 0;
                        spaceSwiped = false;
                        spaceLpFired = false;
                        handler.removeCallbacks(spaceLongPressRunnable);
                        handler.postDelayed(spaceLongPressRunnable, 380L);
                    }
                    if (k.isBackspace) {
                        bsPointerId = pid;
                        bsDownX = ex;
                        bsWordMode = false;
                        if (listener != null) listener.onBackspace();
                        bsRepeating = true;
                        handler.removeCallbacks(bsRunnable);
                        handler.postDelayed(bsRunnable, 380L);
                    } else {
                        if (listener != null) {
                            listener.onKeyFeedback(k.isSpace ? "space" : (k.isEnter ? "enter" : "key"));
                        }
                        if (k.isRound && !k.isEmoji && !k.isNumRow && getLongPressOptions(k.id) != null) {
                            clearLongPress();
                            lpPendingKey = k;
                            lpPendingPid = pid;
                            lpDownX = ex;
                            lpDownY = ey;
                            handler.postDelayed(longPressRunnable, 310L);
                        }
                        // Initialize Glide-type candidate only on single-finger touch over ABC letter key
                        if (!isPreview && cachedGlide && layer == KeyboardLayer.ABC
                            && k.isRound && !k.isEmoji && !k.isNumRow && k.label.length() == 1
                            && e.getPointerCount() == 1 && !activeLayout.periodChar.equals(k.id) && !".".equals(k.id)) {
                            glidePointerId = pid;
                            glideStartKey = k;
                            glideStartX = ex; glideStartY = ey;
                            glideTotalDist = 0f;
                            glideActive = false;
                            glideSeq.setLength(0);
                            glideSeq.append(k.label);
                            glideCount = 0;
                            recordGlidePoint(ex, ey);
                        }
                    }
                    invalidate();
                }
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                boolean handledAny = false;

                // 1. Spacebar Trackpad Cursor Scrubbing OR Language Swipe (responsive 16dp deadzone + live visual overlay!)
                if (spacePointerId != -1 && !spaceLpFired) {
                    int sIdx = e.findPointerIndex(spacePointerId);
                    if (sIdx != -1) {
                        float mx = e.getX(sIdx);
                        spaceThumbX = mx;
                        if ("cursor".equals(cachedSpaceMode)) {
                            if (!spaceSwiped) {
                                if (Math.abs(mx - spaceDownX) >= dp(16f)) {
                                    handler.removeCallbacks(spaceLongPressRunnable);
                                    spaceSwiped = true;
                                    spaceLastStepX = mx;
                                    spaceCursorSteps = 0;
                                    if (listener != null) listener.onKeyFeedback("tick");
                                    invalidate();
                                }
                            } else {
                                float step = dp(10f);
                                float dx = mx - spaceLastStepX;
                                if (Math.abs(dx) >= step) {
                                    int steps = (int) (dx / step);
                                    spaceLastStepX += steps * step;
                                    spaceCursorSteps += steps;
                                    if (listener != null) {
                                        listener.onCursorMove(steps);
                                        listener.onKeyFeedback("tick");
                                    }
                                }
                                invalidate();
                            }
                        } else {
                            float dx = mx - spaceDownX;
                            if (Math.abs(dx) > dp(34f)) {
                                handler.removeCallbacks(spaceLongPressRunnable);
                                spaceSwiped = true;
                                spaceDownX = mx;
                                if (cachedEnabledLangCount > 1 && listener != null) {
                                    listener.onKeyFeedback("lp");
                                    listener.onLanguageCycle(dx > 0 ? 1 : -1);
                                }
                            }
                        }
                        handledAny = true;
                    }
                }

                // 2. Backspace Swipe-Left Delete Word (44dp deliberate threshold)
                if (bsPointerId != -1) {
                    int bIdx = e.findPointerIndex(bsPointerId);
                    if (bIdx != -1) {
                        float mx = e.getX(bIdx);
                        float thresh = bsWordMode ? dp(42f) : dp(44f);
                        if (bsDownX - mx > thresh) {
                            bsWordMode = true;
                            bsDownX = mx;
                            handler.removeCallbacks(bsRunnable);
                            if (listener != null) {
                                listener.onKeyFeedback("lp");
                                listener.onDeleteWord();
                            }
                            handledAny = true;
                        }
                    }
                }

                // 3. Long-Press drift cancellation & Strip Selection
                if (lpPendingKey != null && lpActiveKey == null && lpPendingPid != -1) {
                    int pIdx = e.findPointerIndex(lpPendingPid);
                    if (pIdx != -1) {
                        if (Math.hypot(e.getX(pIdx) - lpDownX, e.getY(pIdx) - lpDownY) > dp(16f)) {
                            clearLongPress();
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
                        handledAny = true;
                    }
                }

                // 4. Glide / Swipe-to-Type Ribbon Tracking (deliberate threshold prevents sloppy taps triggering glide!)
                if (glidePointerId != -1 && lpActiveKey == null && spacePointerId == -1 && bsPointerId == -1) {
                    int gIdx = e.findPointerIndex(glidePointerId);
                    if (gIdx != -1) {
                        float mx = e.getX(gIdx), my = e.getY(gIdx);
                        float startW = glideStartKey != null ? glideStartKey.rect.width() : avgKeyUnit;
                        float startThresh = Math.max(dp(42f), startW * 1.15f);
                        if (!glideActive && Math.hypot(mx - glideStartX, my - glideStartY) > startThresh) {
                            glideActive = true;
                            clearLongPress();
                        }
                        if (glideActive) {
                            recordGlidePoint(mx, my);
                            KeySpec hit = findKeyAt(mx, my);
                            if (hit != null && hit.isRound && !hit.isEmoji && !hit.isNumRow
                                && hit.label.length() == 1 && !activeLayout.periodChar.equals(hit.id) && !".".equals(hit.id)) {
                                char c = hit.label.charAt(0);
                                if (glideSeq.length() == 0 || glideSeq.charAt(glideSeq.length() - 1) != c) {
                                    glideSeq.append(c);
                                }
                            }
                            invalidate();
                            return true;
                        }
                    }
                }
                return handledAny || true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP: {
                KeySpec k = activePointers.remove(pid);
                if (k != null) {
                    if (cachedLevers && cachedAnimLevers && !k.isRail) {
                        releaseAnims.put(k, android.os.SystemClock.uptimeMillis());
                    }
                    if (k.isRail) { invalidate(); return true; }
                    if (pid == shiftPointerId) {
                        shiftPointerId = -1;
                        if (shiftUsedAsChord) {
                            shiftUsedAsChord = false;
                            invalidate();
                            return true;
                        }
                    }
                    if (pid == spacePointerId) {
                        boolean consumed = spaceSwiped || spaceLpFired;
                        clearSpaceTracking();
                        if (!consumed && listener != null) listener.onSpace();
                        invalidate();
                        return true;
                    }
                    if (pid == bsPointerId) {
                        bsPointerId = -1;
                        bsWordMode = false;
                        bsRepeating = false;
                        handler.removeCallbacks(bsRunnable);
                        invalidate();
                        return true;
                    }
                    if (pid == glidePointerId) {
                        boolean wasGlide = glideActive;
                        KeySpec startKey = glideStartKey;
                        float pathLen = glideTotalDist;
                        int ptCount = glideCount;
                        String seq = glideSeq.toString();
                        if (wasGlide) {
                            if (ptCount >= 2 && pathLen >= avgKeyUnit * 1.35f && seq.length() >= 2 && listener != null) {
                                float[] pxCopy = Arrays.copyOf(glideX, ptCount);
                                float[] pyCopy = Arrays.copyOf(glideY, ptCount);
                                clearGlide();
                                listener.onGlidePath(pxCopy, pyCopy, ptCount, letterCoords, avgKeyUnit, seq);
                                invalidate();
                                return true;
                            }
                            clearGlide();
                            // Short slip back onto start key -> emit normal keypress instead of dropping tap!
                            if (startKey != null) emitNormalKey(startKey);
                            invalidate();
                            return true;
                        }
                        clearGlide();
                    }
                    if (pid == lpPendingPid && lpActiveKey != null && lpOptions != null) {
                        String chosen = lpOptions[lpSelectedIdx];
                        clearLongPress();
                        if (listener != null) listener.onKeyChar(transformChar(chosen));
                        invalidate();
                        return true;
                    }
                    if (pid == lpPendingPid) clearLongPress();
                    if (k.isBackspace) {
                        bsRepeating = false;
                        handler.removeCallbacks(bsRunnable);
                    } else {
                        emitNormalKey(k);
                    }
                    invalidate();
                }
                return true;
            }
            case MotionEvent.ACTION_CANCEL:
                activePointers.clear();
                releaseAnims.clear();
                shiftPointerId = -1;
                shiftUsedAsChord = false;
                bsPointerId = -1;
                bsWordMode = false;
                bsRepeating = false;
                clearSpaceTracking();
                clearLongPress();
                clearGlide();
                handler.removeCallbacks(bsRunnable);
                invalidate();
                return true;
        }
        return super.onTouchEvent(e);
    }

    @Override protected void onDetachedFromWindow() {
        bsRepeating = false;
        shiftPointerId = -1;
        shiftUsedAsChord = false;
        releaseAnims.clear();
        clearSpaceTracking();
        clearLongPress();
        clearGlide();
        handler.removeCallbacks(bsRunnable);
        if (baseBitmap != null && !baseBitmap.isRecycled()) {
            baseBitmap.recycle();
            baseBitmap = null;
        }
        baseCacheKey = "";
        super.onDetachedFromWindow();
    }
}
