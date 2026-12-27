package com.typewriter.keyboard;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.media.AudioManager;
import android.os.Build;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;

/**
 * Full-screen Canvas-drawn cinematic mechanical typewriter intro splash screen.
 * Types "Typewriter" / "Keyboard" onto warm archival paper with live key lighting,
 * striker hammer flicks, carriage return lever slide, brass/teal divider sweep,
 * and "Developed by Md Shahid" underneath — zero WRAP_CONTENT clipping at any DPI.
 */
public class TypewriterIntroView extends View {
    private static final String LINE1 = "Typewriter";
    private static final String LINE2 = "Keyboard";
    private static final String CREDIT = "Developed by Md Shahid";
    private static final String[] KEY_ROWS = {"QWERTYUIOP", "ASDFGHJKL", "ZXCVBNM"};

    // Timeline milestones (ms)
    private static final long T_INTRO_IN = 260L;
    private static final long T_L1_START = 280L;
    private static final long T_L1_CHAR = 64L;
    private static final long T_L1_END = T_L1_START + LINE1.length() * T_L1_CHAR; // 920
    private static final long T_RETURN_END = T_L1_END + 220L; // 1140
    private static final long T_L2_START = T_RETURN_END; // 1140
    private static final long T_L2_CHAR = 62L;
    private static final long T_L2_END = T_L2_START + LINE2.length() * T_L2_CHAR; // 1636
    private static final long T_RULE_END = T_L2_END + 240L; // 1876
    private static final long T_CRED_START = T_L2_END + 160L; // 1796
    private static final long T_CRED_CHAR = 36L;
    private static final long T_CRED_END = T_CRED_START + CREDIT.length() * T_CRED_CHAR; // 2588
    private static final long T_HOLD_END = T_CRED_END + 820L; // 3408
    private static final long T_TOTAL = T_HOLD_END + 360L; // 3768

    private final SoundEngine sound;
    private final AudioManager audioManager;
    private final Runnable onFinish;
    private final float density;

    private long startMs = 0L;
    private long exitStartMs = -1L;
    private boolean finished = false;
    private int lastL1Count = 0;
    private int lastL2Count = 0;
    private int lastCredCount = 0;
    private boolean bellPlayed = false;
    private long lastStrikeMs = -1000L;
    private char activeKeyChar = 0;
    private boolean activeSpace = false;
    private int lastHammerIdx = 4;

    private int insetTop = 0, insetBottom = 0;
    private int cachedW = 0, cachedH = 0;
    private Shader bgShader, glowShader, paperShader, bodyShader, rollerShader, brassShader;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint keyTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final Path path = new Path();
    private final Typeface monoBold = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD);
    private final Typeface monoReg = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL);
    private final Typeface serifBold = Typeface.create(Typeface.SERIF, Typeface.BOLD);

    public TypewriterIntroView(Context context, SoundEngine sound, Runnable onFinish) {
        super(context);
        this.sound = sound;
        this.onFinish = onFinish;
        this.density = context.getResources().getDisplayMetrics().density;
        this.audioManager = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        setClickable(true);
        setFocusable(true);
        setElevation(dp(28f));
        stroke.setStyle(Paint.Style.STROKE);
        textPaint.setTextAlign(Paint.Align.CENTER);
        keyTextPaint.setTextAlign(Paint.Align.CENTER);
        keyTextPaint.setTypeface(serifBold);

        setOnApplyWindowInsetsListener((v, insets) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets sys = insets.getInsets(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                insetTop = sys.top;
                insetBottom = sys.bottom;
            } else {
                insetTop = insets.getSystemWindowInsetTop();
                insetBottom = insets.getSystemWindowInsetBottom();
            }
            return insets;
        });
    }

    private float dp(float v) { return v * density; }

    private boolean canPlaySound() {
        if (sound == null) return false;
        try {
            if (audioManager != null && audioManager.getRingerMode() != AudioManager.RINGER_MODE_NORMAL) {
                return false;
            }
        } catch (Exception ignored) {}
        return true;
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        startMs = SystemClock.uptimeMillis();
        exitStartMs = -1L;
        finished = false;
        lastL1Count = 0; lastL2Count = 0; lastCredCount = 0;
        bellPlayed = false;
        activeKeyChar = 0; activeSpace = false;
        requestApplyInsets();
        postInvalidateOnAnimation();
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            beginEarlyExit();
            return true;
        }
        return true;
    }

    public void cancel() {
        finished = true;
    }

    @Override protected void onDetachedFromWindow() {
        finished = true;
        super.onDetachedFromWindow();
    }

    private void beginEarlyExit() {
        if (exitStartMs < 0L && !finished) {
            exitStartMs = SystemClock.uptimeMillis();
            postInvalidateOnAnimation();
        }
    }

    private void rebuildShadersIfNeeded(int w, int h, float cx, float midY, float unit, RectF paper, RectF body, RectF roller) {
        if (w == cachedW && h == cachedH && bgShader != null) return;
        cachedW = w;
        cachedH = h;
        bgShader = new RadialGradient(
            w * 0.5f, h * 0.44f, Math.max(w, h) * 0.68f,
            new int[]{0xFF28303D, 0xFF161B23, 0xFF0A0D12},
            new float[]{0f, 0.55f, 1f},
            Shader.TileMode.CLAMP);
        glowShader = new RadialGradient(
            cx, midY - unit * 0.04f, unit * 0.72f,
            new int[]{0x2E14B8A6, 0x12D4A75A, 0x00000000},
            new float[]{0f, 0.52f, 1f},
            Shader.TileMode.CLAMP);
        paperShader = new LinearGradient(
            0, paper.top, 0, paper.bottom,
            new int[]{0xFFFCF8EE, 0xFFF4EDE0, 0xFFE6DCC8},
            new float[]{0f, 0.68f, 1f},
            Shader.TileMode.CLAMP);
        bodyShader = new LinearGradient(
            0, body.top, 0, body.bottom,
            new int[]{0xFF333B47, 0xFF21262F, 0xFF151920},
            new float[]{0f, 0.40f, 1f},
            Shader.TileMode.CLAMP);
        rollerShader = new LinearGradient(
            0, roller.top, 0, roller.bottom,
            new int[]{0xFF0D1015, 0xFF3A4250, 0xFF1B2028, 0xFF090B0E},
            new float[]{0f, 0.30f, 0.72f, 1f},
            Shader.TileMode.CLAMP);
        brassShader = new LinearGradient(
            roller.left, 0, roller.right, 0,
            new int[]{0xFF9F7A38, 0xFFE7C87E, 0xFF14B8A6, 0xFFE7C87E, 0xFF9F7A38},
            new float[]{0f, 0.25f, 0.50f, 0.75f, 1f},
            Shader.TileMode.CLAMP);
    }

    private float clamp01(float v) { return v < 0f ? 0f : (v > 1f ? 1f : v); }

    private float easeOutCubic(float t) {
        float u = 1f - clamp01(t);
        return 1f - u * u * u;
    }

    private float easeOutBack(float t) {
        t = clamp01(t) - 1f;
        return 1f + 2.1f * t * t * t + 1.1f * t * t;
    }

    private float fitTextSize(Paint p, String text, float maxW, float preferredPx, float minPx) {
        float sz = preferredPx;
        p.setTextSize(sz);
        float w = p.measureText(text);
        if (w > maxW && w > 0f) {
            sz = Math.max(minPx, sz * (maxW / w));
            p.setTextSize(sz);
        }
        return sz;
    }

    @Override protected void onDraw(Canvas c) {
        if (finished) return;
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) {
            postInvalidateOnAnimation();
            return;
        }

        long now = SystemClock.uptimeMillis();
        long elapsed = Math.max(0L, now - startMs);

        float globalAlpha = 1f;
        float globalScale = 1f;
        if (exitStartMs >= 0L) {
            float et = (now - exitStartMs) / 240f;
            if (et >= 1f) {
                finished = true;
                if (onFinish != null) post(onFinish);
                return;
            }
            globalAlpha = 1f - easeOutCubic(et);
            globalScale = 1f + 0.03f * et;
        } else if (elapsed >= T_HOLD_END) {
            float et = (elapsed - T_HOLD_END) / (float) (T_TOTAL - T_HOLD_END);
            if (et >= 1f) {
                finished = true;
                if (onFinish != null) post(onFinish);
                return;
            }
            globalAlpha = 1f - easeOutCubic(et);
            globalScale = 1f + 0.03f * et;
        }

        // Advance typed character counts & fire soft audio/strikes once per letter
        int l1Count = elapsed < T_L1_START ? 0 : (int) Math.min(LINE1.length(), 1 + (elapsed - T_L1_START) / T_L1_CHAR);
        int l2Count = elapsed < T_L2_START ? 0 : (int) Math.min(LINE2.length(), 1 + (elapsed - T_L2_START) / T_L2_CHAR);
        int credCount = elapsed < T_CRED_START ? 0 : (int) Math.min(CREDIT.length(), 1 + (elapsed - T_CRED_START) / T_CRED_CHAR);

        if (l1Count > lastL1Count) {
            lastL1Count = l1Count;
            triggerStrike(LINE1.charAt(l1Count - 1), now, 0.36f);
        }
        if (!bellPlayed && elapsed >= T_L1_END + 60L) {
            bellPlayed = true;
            if (canPlaySound()) sound.playIntroBell();
        }
        if (l2Count > lastL2Count) {
            lastL2Count = l2Count;
            triggerStrike(LINE2.charAt(l2Count - 1), now, 0.36f);
        }
        if (credCount > lastCredCount) {
            lastCredCount = credCount;
            char cc = CREDIT.charAt(credCount - 1);
            triggerStrike(cc, now, cc == ' ' ? 0.14f : 0.18f);
        }

        // Responsive unit sized cleanly for portrait, landscape & narrow screens
        float availH = Math.max(dp(260f), h - insetTop - insetBottom);
        float maxW = Math.min(w * 0.90f, dp(380f));
        float unit = Math.min(maxW, availH * 0.68f);
        float cx = w * 0.5f;
        float topSafe = insetTop + dp(20f);
        float botSafe = h - insetBottom - dp(24f);
        float midY = topSafe + (botSafe - topSafe) * 0.48f;

        // Compute main typewriter geometry relative to `unit`
        float totalH = unit * 1.18f;
        float topY = midY - totalH * 0.5f;
        float paperW = unit * 0.86f;
        float paperH = unit * 0.58f;
        float paperL = cx - paperW * 0.5f;
        float paperT = topY;
        float rollerH = unit * 0.088f;
        float rollerW = unit * 0.92f;
        float rollerT = paperT + paperH - rollerH * 0.42f;
        float bodyW = unit * 0.98f;
        float bodyH = unit * 0.50f;
        float bodyL = cx - bodyW * 0.5f;
        float bodyT = rollerT + rollerH * 0.55f;

        RectF paperRect = new RectF(paperL, paperT, paperL + paperW, paperT + paperH + rollerH * 0.18f);
        RectF rollerRect = new RectF(cx - rollerW * 0.5f, rollerT, cx + rollerW * 0.5f, rollerT + rollerH);
        RectF bodyRect = new RectF(bodyL, bodyT, bodyL + bodyW, bodyT + bodyH);
        rebuildShadersIfNeeded(w, h, cx, midY, unit, paperRect, bodyRect, rollerRect);

        int saveAlpha = c.saveLayerAlpha(0, 0, w, h, Math.round(255 * clamp01(globalAlpha)));

        // 1. Atmospheric vignette desk background + subtle horizontal brushed grain
        paint.setShader(bgShader);
        paint.setStyle(Paint.Style.FILL);
        c.drawRect(0, 0, w, h, paint);
        paint.setShader(null);

        paint.setColor(0x09FFFFFF);
        float step = dp(6f);
        for (float y = 0; y < h; y += step) {
            c.drawRect(0, y, w, y + dp(0.7f), paint);
        }

        // Brass corner ticks framing the screen cleanly inside system insets
        float pad = dp(20f), tick = dp(18f);
        stroke.setColor(0x66D4A75A);
        stroke.setStrokeWidth(dp(1.4f));
        float ft = insetTop + pad, fb = h - insetBottom - pad, fl = pad, fr = w - pad;
        c.drawLine(fl, ft, fl + tick, ft, stroke); c.drawLine(fl, ft, fl, ft + tick, stroke);
        c.drawLine(fr, ft, fr - tick, ft, stroke); c.drawLine(fr, ft, fr, ft + tick, stroke);
        c.drawLine(fl, fb, fl + tick, fb, stroke); c.drawLine(fl, fb, fl, fb - tick, stroke);
        c.drawLine(fr, fb, fr - tick, fb, stroke); c.drawLine(fr, fb, fr, fb - tick, stroke);

        float enterT = easeOutCubic(elapsed / (float) T_INTRO_IN);
        float riseY = (1f - enterT) * dp(18f);
        float strikeAge = now - lastStrikeMs;
        float strikeAmt = (strikeAge >= 0 && strikeAge < 115L) ? (float) Math.sin((strikeAge / 115f) * Math.PI) : 0f;
        float paperBounceY = strikeAmt * dp(1.5f);

        c.save();
        c.scale(globalScale, globalScale, cx, midY);
        c.translate(0f, riseY);

        // Soft warm radial ambient halo behind the hero typewriter (smooth glow, zero hard box!)
        paint.setShader(glowShader);
        c.drawCircle(cx, midY - unit * 0.04f, unit * 0.72f, paint);
        paint.setShader(null);

        // 2. Cream archival paper sheet rising out of the roller
        float feedProgress = easeOutCubic(elapsed / 320f);
        float carriageSlide = 0f;
        if (elapsed >= T_L1_END && elapsed < T_RETURN_END) {
            float rt = (elapsed - T_L1_END) / (float) (T_RETURN_END - T_L1_END);
            carriageSlide = (1f - easeOutCubic(rt)) * dp(10f);
        }

        c.save();
        float feedOffset = (1f - feedProgress) * paperH * 0.34f;
        c.clipRect(0, 0, w, rollerRect.centerY() + dp(2f));
        c.translate(carriageSlide, feedOffset + paperBounceY);

        // Paper shadow
        paint.setColor(0x55000000);
        r.set(paperRect.left + dp(3f), paperRect.top + dp(5f), paperRect.right + dp(3f), paperRect.bottom + dp(5f));
        c.drawRoundRect(r, dp(6f), dp(6f), paint);

        // Crisp archival cotton paper fill
        paint.setShader(paperShader);
        c.drawRoundRect(paperRect, dp(6f), dp(6f), paint);
        paint.setShader(null);

        // Subtle vintage stationery border inset + delicate header underline (zero lines cutting through text!)
        stroke.setColor(0x1C8B7355);
        stroke.setStrokeWidth(dp(0.9f));
        r.set(paperRect.left + dp(8f), paperRect.top + dp(8f), paperRect.right - dp(8f), paperRect.bottom + dp(4f));
        c.drawRoundRect(r, dp(3f), dp(3f), stroke);

        // Tiny top archival header stamp inside paper margin (reset Align.CENTER every frame!)
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(monoReg);
        textPaint.setColor(0x8864748B);
        textPaint.setTextSize(dp(7.4f));
        textPaint.setLetterSpacing(0.16f);
        float stampY = paperRect.top + paperH * 0.135f;
        c.drawText("EST. CLASSIC · MECHANICAL", cx, stampY, textPaint);
        textPaint.setLetterSpacing(0f);

        // Subtle double hairline under top stamp
        stroke.setColor(0x228B7355);
        stroke.setStrokeWidth(dp(0.8f));
        c.drawLine(paperRect.left + dp(22f), stampY + dp(8f), paperRect.right - dp(22f), stampY + dp(8f), stroke);

        // Line 1: "Typewriter" (typed char-by-char, guaranteed single-line fit!)
        float innerW = paperW - dp(38f);
        textPaint.setTypeface(monoBold);
        float titlePx = fitTextSize(textPaint, LINE1, innerW, unit * 0.106f, dp(16f));
        float l1Y = paperRect.top + paperH * 0.39f;
        String s1 = LINE1.substring(0, l1Count);
        float fullW1 = textPaint.measureText(LINE1);
        float l1Left = cx - fullW1 * 0.5f;
        if (!s1.isEmpty()) {
            // Subtle letterpress impression shadow
            textPaint.setTextAlign(Paint.Align.LEFT);
            textPaint.setColor(0x1E000000);
            c.drawText(s1, l1Left + dp(0.6f), l1Y + dp(0.9f), textPaint);
            textPaint.setColor(0xFF171B21);
            c.drawText(s1, l1Left, l1Y, textPaint);
        }

        // Line 2: "Keyboard"
        float l2Y = l1Y + titlePx * 1.12f;
        String s2 = LINE2.substring(0, l2Count);
        float fullW2 = textPaint.measureText(LINE2);
        float l2Left = cx - fullW2 * 0.5f;
        if (!s2.isEmpty()) {
            textPaint.setTextAlign(Paint.Align.LEFT);
            textPaint.setColor(0x1E000000);
            c.drawText(s2, l2Left + dp(0.6f), l2Y + dp(0.9f), textPaint);
            textPaint.setColor(0xFF0F766E);
            c.drawText(s2, l2Left, l2Y, textPaint);
        }

        // Ornamental brass + teal divider rule sweeping outward under "Keyboard"
        float ruleProg = easeOutCubic((elapsed - T_L2_END) / 240f);
        float ruleY = l2Y + paperH * 0.088f;
        if (ruleProg > 0.01f) {
            float half = (paperW * 0.30f) * ruleProg;
            stroke.setColor(0xFFC8A25A);
            stroke.setStrokeWidth(dp(1.6f));
            c.drawLine(cx - half, ruleY, cx + half, ruleY, stroke);
            paint.setColor(0xFF14B8A6);
            c.save();
            c.rotate(45f, cx, ruleY);
            float dm = dp(3.0f) * ruleProg;
            c.drawRect(cx - dm, ruleY - dm, cx + dm, ruleY + dm, paint);
            c.restore();
        }

        // Credit line: "Developed by Md Shahid" — guaranteed single-line centered fit with generous margin above roller!
        textPaint.setTypeface(monoReg);
        textPaint.setLetterSpacing(0.03f);
        float credPx = fitTextSize(textPaint, CREDIT, innerW, Math.min(dp(12.2f), unit * 0.042f), dp(9.5f));
        float credY = ruleY + credPx * 1.85f;
        String sc = CREDIT.substring(0, credCount);
        float fullWC = textPaint.measureText(CREDIT);
        float cLeft = cx - fullWC * 0.5f;
        if (!sc.isEmpty()) {
            textPaint.setTextAlign(Paint.Align.LEFT);
            textPaint.setColor(0xFF475569);
            c.drawText(sc, cLeft, credY, textPaint);
        }
        textPaint.setLetterSpacing(0f);

        // Live blinking ink cursor tracking active line & character
        boolean cursorBlinkOn = ((elapsed / 260L) % 2L == 0L) || strikeAmt > 0.1f;
        if (elapsed >= T_INTRO_IN * 0.6f && cursorBlinkOn && elapsed < T_HOLD_END) {
            float curX, curTop, curBot;
            if (elapsed < T_L2_START) {
                textPaint.setTypeface(monoBold);
                textPaint.setTextSize(titlePx);
                curX = l1Left + textPaint.measureText(s1) + dp(2f);
                curTop = l1Y - titlePx * 0.80f;
                curBot = l1Y + titlePx * 0.12f;
                paint.setColor(0xFF14B8A6);
            } else if (elapsed < T_CRED_START) {
                textPaint.setTypeface(monoBold);
                textPaint.setTextSize(titlePx);
                curX = l2Left + textPaint.measureText(s2) + dp(2f);
                curTop = l2Y - titlePx * 0.80f;
                curBot = l2Y + titlePx * 0.12f;
                paint.setColor(0xFF0F766E);
            } else {
                textPaint.setTypeface(monoReg);
                textPaint.setTextSize(credPx);
                textPaint.setLetterSpacing(0.03f);
                curX = cLeft + textPaint.measureText(sc) + dp(1.5f);
                textPaint.setLetterSpacing(0f);
                curTop = credY - credPx * 0.82f;
                curBot = credY + credPx * 0.14f;
                paint.setColor(0xFF14B8A6);
            }
            c.drawRoundRect(curX, curTop, curX + dp(2.2f), curBot, dp(1f), dp(1f), paint);
        }

        // Subtle glossy diagonal sheen sweeping across the finished archival card during hold
        if (elapsed > T_CRED_END && elapsed < T_HOLD_END) {
            float sp = (elapsed - T_CRED_END) / 700f;
            if (sp <= 1f) {
                float sx = paperRect.left - paperW * 0.3f + (paperW * 1.6f) * sp;
                paint.setColor(0x28FFFFFF);
                path.reset();
                path.moveTo(sx, paperRect.top);
                path.lineTo(sx + dp(26f), paperRect.top);
                path.lineTo(sx - dp(12f), paperRect.bottom);
                path.lineTo(sx - dp(38f), paperRect.bottom);
                path.close();
                c.drawPath(path, paint);
            }
        }

        // Paper border stroke
        stroke.setColor(0x308B7355);
        stroke.setStrokeWidth(dp(1f));
        c.drawRoundRect(paperRect, dp(6f), dp(6f), stroke);
        c.restore();

        // 3. Chrome Carriage Return Lever on left of roller
        float leverPull = (elapsed >= T_L1_END && elapsed < T_RETURN_END)
            ? (float) Math.sin(((elapsed - T_L1_END) / (float) (T_RETURN_END - T_L1_END)) * Math.PI) * dp(12f)
            : 0f;
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeWidth(dp(4.2f));
        stroke.setColor(0xFFCBD5E1);
        float lx0 = rollerRect.left + dp(2f) + leverPull;
        float ly0 = rollerRect.centerY();
        c.drawLine(lx0, ly0, lx0 - dp(14f), ly0 - dp(10f), stroke);
        c.drawLine(lx0 - dp(14f), ly0 - dp(10f), lx0 - dp(4f), ly0 - dp(22f), stroke);
        paint.setColor(0xFFE2E8F0);
        c.drawCircle(lx0 - dp(4f), ly0 - dp(22f), dp(3.6f), paint);

        // 4. Rubber Platen Roller + Chrome End Knobs
        float knobW = dp(10f);
        paint.setColor(0xFF94A3B8);
        c.drawRoundRect(rollerRect.left - knobW, rollerRect.centerY() - dp(8f), rollerRect.left + dp(2f), rollerRect.centerY() + dp(8f), dp(3f), dp(3f), paint);
        c.drawRoundRect(rollerRect.right - dp(2f), rollerRect.centerY() - dp(8f), rollerRect.right + knobW, rollerRect.centerY() + dp(8f), dp(3f), dp(3f), paint);
        paint.setShader(rollerShader);
        c.drawRoundRect(rollerRect, dp(6f), dp(6f), paint);
        paint.setShader(null);

        // Paper bail bar across front edge with two tiny pinch rollers
        float bailY = rollerRect.top + dp(3.5f);
        stroke.setColor(0xFFD1D8E2);
        stroke.setStrokeWidth(dp(2.0f));
        c.drawLine(paperRect.left + dp(4f), bailY, paperRect.right - dp(4f), bailY, stroke);
        paint.setColor(0xFF1E293B);
        c.drawRoundRect(cx - paperW * 0.28f - dp(5f), bailY - dp(3.2f), cx - paperW * 0.28f + dp(5f), bailY + dp(3.2f), dp(2f), dp(2f), paint);
        c.drawRoundRect(cx + paperW * 0.28f - dp(5f), bailY - dp(3.2f), cx + paperW * 0.28f + dp(5f), bailY + dp(3.2f), dp(2f), dp(2f), paint);

        // 5. Typewriter Gunmetal Body Chassis
        paint.setColor(0x66000000);
        r.set(bodyRect.left + dp(3f), bodyRect.top + dp(8f), bodyRect.right + dp(3f), bodyRect.bottom + dp(8f));
        c.drawRoundRect(r, dp(22f), dp(22f), paint);

        paint.setShader(bodyShader);
        c.drawRoundRect(bodyRect, dp(22f), dp(22f), paint);
        paint.setShader(null);

        // Outer metallic bevel rim + top brass/teal nameplate accent strip
        stroke.setColor(0x5594A3B8);
        stroke.setStrokeWidth(dp(1.5f));
        c.drawRoundRect(bodyRect, dp(22f), dp(22f), stroke);

        paint.setShader(brassShader);
        r.set(cx - bodyW * 0.26f, bodyRect.top + dp(6f), cx + bodyW * 0.26f, bodyRect.top + dp(9f));
        c.drawRoundRect(r, dp(2f), dp(2f), paint);
        paint.setShader(null);

        // 6. Curved Steel Type-Basket & Dynamic Flicking Striker Hammer
        float strikeX = cx;
        float strikeY = rollerRect.bottom + dp(2f);
        float deckTop = bodyRect.top + bodyH * 0.28f;
        r.set(cx - bodyW * 0.34f, bodyRect.top + dp(12f), cx + bodyW * 0.34f, deckTop + dp(22f));
        paint.setColor(0xFF0E1218);
        c.drawArc(r, 180f, 180f, true, paint);
        stroke.setColor(0xFF475569);
        stroke.setStrokeWidth(dp(1.2f));
        c.drawArc(r, 180f, 180f, false, stroke);

        int barCount = 13;
        for (int i = 0; i < barCount; i++) {
            float frac = (i / (float) (barCount - 1)) * 2f - 1f;
            float bx = cx + frac * bodyW * 0.28f;
            float by = deckTop + dp(4f) - Math.abs(frac) * dp(2.5f);
            boolean hit = (i == lastHammerIdx && strikeAmt > 0.05f);
            float tx = hit ? bx + (strikeX - bx) * (0.45f + 0.55f * strikeAmt) : bx + (strikeX - bx) * 0.56f;
            float ty = hit ? by + (strikeY - by) * (0.55f + 0.45f * strikeAmt) : by + (strikeY - by) * 0.62f;
            stroke.setColor(hit ? 0xFFF1F5F9 : 0xFF7B8BA1);
            stroke.setStrokeWidth(hit ? dp(2.2f) : dp(1.15f));
            c.drawLine(bx, by, tx, ty, stroke);
            if (hit) {
                paint.setColor(Color.argb(Math.round(180 * strikeAmt), 20, 184, 166));
                c.drawCircle(strikeX, strikeY, dp(3f + 7f * (1f - strikeAmt)), paint);
            }
        }

        // Ink ribbon strike point cap
        paint.setColor(0xFFCBD5E1);
        c.drawRoundRect(cx - dp(8f), rollerRect.bottom - dp(1f), cx + dp(8f), rollerRect.bottom + dp(6f), dp(2f), dp(2f), paint);

        // 7. Miniature Iconic 3-Row Round Chrome Typewriter Keys + Spacebar (live-lit!)
        float keyAreaL = bodyRect.left + dp(14f);
        float keyAreaR = bodyRect.right - dp(14f);
        float keyAreaW = keyAreaR - keyAreaL;
        float rowGap = bodyH * 0.165f;
        float keyR = Math.min(keyAreaW / 24.5f, rowGap * 0.44f);
        char litUp = Character.toUpperCase(activeKeyChar);
        boolean keyLitActive = strikeAge >= 0 && strikeAge < 155L;

        for (int row = 0; row < KEY_ROWS.length; row++) {
            String letters = KEY_ROWS[row];
            int n = letters.length();
            float spacing = keyAreaW / 10.6f;
            float rowW = (n - 1) * spacing;
            float startX = cx - rowW * 0.5f;
            float ky = deckTop + dp(20f) + row * rowGap;
            for (int col = 0; col < n; col++) {
                char kc = letters.charAt(col);
                boolean lit = keyLitActive && !activeSpace && kc == litUp;
                float kx = startX + col * spacing;
                float pressDy = lit ? dp(2.0f) : 0f;

                // Key shadow
                paint.setColor(0x70000000);
                c.drawCircle(kx, ky + dp(2.4f), keyR * 1.04f, paint);

                // Outer chrome rim (teal-illuminated when struck!)
                paint.setColor(lit ? 0xFF14B8A6 : 0xFFB8C2CE);
                c.drawCircle(kx, ky + pressDy, keyR * 1.04f, paint);

                // Inner ivory keycap
                paint.setColor(lit ? 0xFFCCFBF1 : 0xFFF5F3EE);
                c.drawCircle(kx, ky + pressDy, keyR * 0.80f, paint);

                keyTextPaint.setColor(lit ? 0xFF0F766E : 0xFF1E242C);
                keyTextPaint.setTextSize(keyR * 1.02f);
                Paint.FontMetrics fm = keyTextPaint.getFontMetrics();
                c.drawText(String.valueOf(kc), kx, ky + pressDy - (fm.ascent + fm.descent) * 0.5f, keyTextPaint);
            }
        }

        // Miniature chrome-rimmed Spacebar
        float sbY = deckTop + dp(20f) + 3 * rowGap - dp(1f);
        float sbH = Math.max(dp(11f), keyR * 1.25f);
        float sbW = keyAreaW * 0.52f;
        boolean sbLit = keyLitActive && activeSpace;
        float sbDy = sbLit ? dp(2.0f) : 0f;
        paint.setColor(0x70000000);
        c.drawRoundRect(cx - sbW * 0.5f, sbY - sbH * 0.5f + dp(2.2f), cx + sbW * 0.5f, sbY + sbH * 0.5f + dp(2.2f), sbH * 0.5f, sbH * 0.5f, paint);
        paint.setColor(sbLit ? 0xFF14B8A6 : 0xFF334155);
        c.drawRoundRect(cx - sbW * 0.5f, sbY - sbH * 0.5f + sbDy, cx + sbW * 0.5f, sbY + sbH * 0.5f + sbDy, sbH * 0.5f, sbH * 0.5f, paint);
        stroke.setColor(sbLit ? 0xFF99F6E4 : 0xFF94A3B8);
        stroke.setStrokeWidth(dp(1.2f));
        c.drawRoundRect(cx - sbW * 0.5f, sbY - sbH * 0.5f + sbDy, cx + sbW * 0.5f, sbY + sbH * 0.5f + sbDy, sbH * 0.5f, sbH * 0.5f, stroke);

        c.restore(); // end scale/rise

        // 8. Subtle "TAP ANYWHERE TO SKIP" caption safely above gesture bar
        float hintAlpha = clamp01((elapsed - 350L) / 350f) * (1f - clamp01((elapsed - T_HOLD_END + 120L) / 220f));
        if (hintAlpha > 0.01f) {
            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setTypeface(monoReg);
            textPaint.setTextSize(dp(9.6f));
            textPaint.setLetterSpacing(0.14f);
            textPaint.setColor(Color.argb(Math.round(135 * hintAlpha), 148, 163, 184));
            c.drawText("TAP ANYWHERE TO SKIP", cx, h - insetBottom - dp(38f), textPaint);
            textPaint.setLetterSpacing(0f);
        }

        c.restoreToCount(saveAlpha);
        postInvalidateOnAnimation();
    }

    private void triggerStrike(char ch, long now, float soundGain) {
        lastStrikeMs = now;
        activeSpace = (ch == ' ');
        activeKeyChar = activeSpace ? 0 : ch;
        lastHammerIdx = activeSpace ? 6 : (Math.abs(Character.toUpperCase(ch) - 'A') % 13);
        if (canPlaySound()) sound.playIntroClack(soundGain);
    }
}
