package com.typewriter.keyboard;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.*;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class KeyboardToolbarView extends LinearLayout {
    public interface Listener {
        void onThemesClick();
        void onAiClick();
        void onVoiceClick();
        void onGifClick();
        void onTranslateClick();
        void onClipboardClick();
        void onToolsClick();
        void onSuggestionClick(String word);
    }

    private final Prefs prefs;
    private final float density;
    public Listener listener;
    private final List<TextView> sugViews = new ArrayList<>();
    private final MiniIconButton btnThemes, btnAi, btnVoice, btnGif, btnTranslate, btnClipboard, btnTools;
    private final View div1, div2;

    public String activeDrawer = "keys";
    public boolean translateOpen = false;
    public boolean showClipDot = false;
    public boolean voiceActive = false;
    public boolean aiReady = false;
    public boolean incognitoActive = false;

    public KeyboardToolbarView(Context context, Prefs prefs) {
        super(context);
        this.prefs = prefs;
        this.density = context.getResources().getDisplayMetrics().density;
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setPadding(dp(3), 0, dp(3), 0);
        setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, barHeightPx(context)));

        btnThemes = new MiniIconButton(context, MiniIconButton.Kind.TYPEWRITER, () -> { if (listener != null) listener.onThemesClick(); });
        btnAi = new MiniIconButton(context, MiniIconButton.Kind.AI, () -> { if (listener != null) listener.onAiClick(); });
        addView(btnThemes, new LayoutParams(dp(31), dp(36)));
        addView(btnAi, new LayoutParams(dp(27), dp(36)));

        LinearLayout sugWrap = new LinearLayout(context);
        sugWrap.setOrientation(HORIZONTAL);
        sugWrap.setGravity(Gravity.CENTER);
        sugWrap.setLayoutParams(new LayoutParams(0, LayoutParams.MATCH_PARENT, 1f));
        div1 = new View(context);
        div1.setLayoutParams(new LayoutParams(dp(1), dp(18)));
        div2 = new View(context);
        div2.setLayoutParams(new LayoutParams(dp(1), dp(18)));

        for (int i = 0; i < 3; i++) {
            final TextView tv = new TextView(context);
            tv.setGravity(Gravity.CENTER);
            tv.setTextSize(12.5f);
            tv.setSingleLine(true);
            tv.setEllipsize(TextUtils.TruncateAt.END);
            tv.setPadding(dp(2), 0, dp(2), 0);
            tv.setLayoutParams(new LayoutParams(0, LayoutParams.MATCH_PARENT, 1f));
            tv.setOnClickListener(v -> {
                String w = tv.getText().toString();
                if (!w.isEmpty() && listener != null) listener.onSuggestionClick(w);
            });
            sugViews.add(tv);
            sugWrap.addView(tv);
            if (i == 0) sugWrap.addView(div1);
            if (i == 1) sugWrap.addView(div2);
        }
        addView(sugWrap);

        btnVoice = new MiniIconButton(context, MiniIconButton.Kind.VOICE, () -> { if (listener != null) listener.onVoiceClick(); });
        btnGif = new MiniIconButton(context, MiniIconButton.Kind.GIF, () -> { if (listener != null) listener.onGifClick(); });
        btnTranslate = new MiniIconButton(context, MiniIconButton.Kind.TRANSLATE, () -> { if (listener != null) listener.onTranslateClick(); });
        btnClipboard = new MiniIconButton(context, MiniIconButton.Kind.CLIPBOARD, () -> { if (listener != null) listener.onClipboardClick(); });
        btnTools = new MiniIconButton(context, MiniIconButton.Kind.TOOLS, () -> { if (listener != null) listener.onToolsClick(); });
        addView(btnVoice, new LayoutParams(dp(27), dp(36)));
        addView(btnGif, new LayoutParams(dp(28), dp(36)));
        addView(btnTranslate, new LayoutParams(dp(27), dp(36)));
        addView(btnClipboard, new LayoutParams(dp(27), dp(36)));
        addView(btnTools, new LayoutParams(dp(27), dp(36)));

        setSuggestions(Arrays.asList("I'm", "I", "The"));
        applyTheme();
    }

    private int dp(float v) { return (int) (v * density); }

    private int barHeightPx(Context ctx) {
        boolean land = ctx.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        return dp(land ? 36f : 44f);
    }

    private boolean isToolsDrawer(String d) {
        return "tools".equals(d) || "textedit".equals(d) || "calc".equals(d) || "numpad".equals(d)
            || "snippets".equals(d) || "symbols".equals(d) || "fonts".equals(d) || "ghost".equals(d);
    }

    private boolean highlightPrimary = false;
    private int primaryIndex = 1;

    public void setSuggestions(List<String> words) {
        setSuggestions(words, false, 1);
    }

    public void setSuggestions(List<String> words, boolean isAutoCorrect, int primaryIdx) {
        highlightPrimary = isAutoCorrect;
        primaryIndex = primaryIdx;
        for (int i = 0; i < 3; i++) {
            sugViews.get(i).setText(i < words.size() ? words.get(i) : "");
        }
        applySuggestionStyle();
    }

    private void applySuggestionStyle() {
        TypewriterTheme t = prefs.getTheme();
        for (int i = 0; i < 3; i++) {
            TextView tv = sugViews.get(i);
            boolean isPrimary = (i == primaryIndex && tv.getText().length() > 0);
            if (isPrimary && highlightPrimary) {
                tv.setTextColor(t.accentInk);
                tv.setTypeface(Typeface.DEFAULT_BOLD);
                tv.setBackgroundColor(t.accentSoft);
            } else if (isPrimary) {
                tv.setTextColor(t.text);
                tv.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
                tv.setBackgroundColor(Color.TRANSPARENT);
            } else {
                tv.setTextColor(t.muted);
                tv.setTypeface(Typeface.DEFAULT);
                tv.setBackgroundColor(Color.TRANSPARENT);
            }
        }
    }

    public void setActiveDrawer(String d) { activeDrawer = d; applyTheme(); }
    public void setTranslateOpen(boolean o) { translateOpen = o; applyTheme(); }
    public void setShowClipDot(boolean show) { showClipDot = show; btnClipboard.showDot = show; btnClipboard.invalidate(); }
    public void setVoiceActive(boolean active) { voiceActive = active; btnVoice.showDot = active; applyTheme(); }
    public void setAiReady(boolean ready) { aiReady = ready; btnAi.showDot = ready; applyTheme(); }
    public void setIncognito(boolean active) { incognitoActive = active; btnTools.showDot = active; applyTheme(); }

    public void applyTheme() {
        int h = barHeightPx(getContext());
        android.view.ViewGroup.LayoutParams lp = getLayoutParams();
        if (lp != null && lp.height != h) {
            lp.height = h;
            setLayoutParams(lp);
        }
        TypewriterTheme t = prefs.getTheme();
        setBackgroundColor(incognitoActive ? blend(t.toolbarBg, Color.parseColor("#312E81"), 0.16f) : t.toolbarBg);
        div1.setBackgroundColor(t.toolbarBorder);
        div2.setBackgroundColor(t.toolbarBorder);
        applySuggestionStyle();

        btnThemes.apply(t.text, t.accent, t.accentSoft, "themes".equals(activeDrawer));
        btnAi.dotColor = t.accent;
        btnAi.apply(t.text, t.accent, t.accentSoft, "ai".equals(activeDrawer));
        int voiceAccent = voiceActive ? Color.parseColor("#EF4444") : t.accent;
        int voiceSoft = voiceActive ? 0x26EF4444 : t.accentSoft;
        btnVoice.apply(t.text, voiceAccent, voiceSoft, voiceActive || "voice".equals(activeDrawer));
        btnGif.apply(t.text, t.accent, t.accentSoft, "gif".equals(activeDrawer));
        btnTranslate.apply(t.text, t.accent, t.accentSoft, translateOpen);
        btnClipboard.apply(t.text, t.accent, t.accentSoft, "clipboard".equals(activeDrawer));
        int toolsAccent = incognitoActive ? Color.parseColor("#6366F1") : t.accent;
        int toolsSoft = incognitoActive ? 0x266366F1 : t.accentSoft;
        btnTools.dotColor = Color.parseColor("#6366F1");
        btnTools.apply(t.text, toolsAccent, toolsSoft, isToolsDrawer(activeDrawer) || incognitoActive);
    }

    private static int blend(int base, int tint, float ratio) {
        float inv = 1f - ratio;
        int r = (int) (Color.red(base) * inv + Color.red(tint) * ratio);
        int g = (int) (Color.green(base) * inv + Color.green(tint) * ratio);
        int b = (int) (Color.blue(base) * inv + Color.blue(tint) * ratio);
        return Color.argb(Color.alpha(base), r, g, b);
    }

    private static class MiniIconButton extends View {
        enum Kind { TYPEWRITER, AI, VOICE, GIF, TRANSLATE, CLIPBOARD, TOOLS }
        private final Kind kind;
        private final float density;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private int iconColor = Color.DKGRAY, accentColor = Color.parseColor("#0D9488"), activeBg = 0x220D9488;
        int dotColor = 0;
        private boolean active = false;
        boolean showDot = false;

        MiniIconButton(Context ctx, Kind kind, Runnable onClick) {
            super(ctx);
            this.kind = kind;
            this.density = ctx.getResources().getDisplayMetrics().density;
            sp.setStyle(Paint.Style.STROKE);
            sp.setStrokeCap(Paint.Cap.ROUND);
            sp.setStrokeJoin(Paint.Join.ROUND);
            tp.setTextAlign(Paint.Align.CENTER);
            tp.setTypeface(Typeface.DEFAULT_BOLD);
            setClickable(true);
            setFocusable(true);
            setOnClickListener(v -> onClick.run());
        }

        private float dp(float v) { return v * density; }

        void apply(int ink, int accent, int bg, boolean isActive) {
            iconColor = ink; accentColor = accent; activeBg = bg; active = isActive;
            invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            float cx = getWidth() / 2f, cy = getHeight() / 2f;
            if (active) {
                p.setColor(activeBg);
                canvas.drawRoundRect(dp(1.5f), dp(4f), getWidth() - dp(1.5f), getHeight() - dp(4f), dp(8f), dp(8f), p);
                sp.setColor(accentColor);
                sp.setStrokeWidth(dp(1.1f));
                canvas.drawRoundRect(dp(1.5f), dp(4f), getWidth() - dp(1.5f), getHeight() - dp(4f), dp(8f), dp(8f), sp);
            }
            int col = active ? accentColor : iconColor;
            switch (kind) {
                case TYPEWRITER: {
                    RectF rect = new RectF(cx - dp(9f), cy - dp(9f), cx + dp(9f), cy + dp(9f));
                    p.setColor(Color.parseColor("#5CE1D6"));
                    canvas.drawRoundRect(rect, dp(4.2f), dp(4.2f), p);
                    sp.setColor(Color.parseColor("#183238"));
                    sp.setStrokeWidth(dp(1.4f));
                    canvas.drawRoundRect(rect, dp(4.2f), dp(4.2f), sp);
                    RectF paper = new RectF(cx - dp(6f), cy - dp(6f), cx + dp(6f), cy - dp(1f));
                    p.setColor(Color.parseColor("#E8FFFC"));
                    canvas.drawRoundRect(paper, dp(1.4f), dp(1.4f), p);
                    sp.setStrokeWidth(dp(1.0f));
                    canvas.drawRoundRect(paper, dp(1.4f), dp(1.4f), sp);
                    p.setColor(Color.parseColor("#183238"));
                    canvas.drawCircle(cx - dp(4.2f), cy + dp(2.1f), dp(1.15f), p);
                    canvas.drawCircle(cx, cy + dp(2.1f), dp(1.15f), p);
                    canvas.drawCircle(cx + dp(4.2f), cy + dp(2.1f), dp(1.15f), p);
                    canvas.drawRoundRect(cx - dp(4.6f), cy + dp(4.8f), cx + dp(4.6f), cy + dp(6.4f), dp(1f), dp(1f), p);
                    break;
                }
                case AI: {
                    p.setColor(col);
                    drawSparkle(canvas, cx - dp(1.2f), cy + dp(0.9f), dp(6.8f), dp(1.9f));
                    drawSparkle(canvas, cx + dp(5.1f), cy - dp(4.7f), dp(3.0f), dp(0.9f));
                    if (showDot && !active) {
                        p.setColor(dotColor != 0 ? dotColor : accentColor);
                        canvas.drawCircle(cx + dp(7.2f), cy + dp(6.0f), dp(2.2f), p);
                    }
                    break;
                }
                case VOICE: {
                    p.setColor(col);
                    canvas.drawRoundRect(cx - dp(3.1f), cy - dp(7.6f), cx + dp(3.1f), cy + dp(0.8f), dp(3.1f), dp(3.1f), p);
                    sp.setColor(col);
                    sp.setStrokeWidth(dp(1.5f));
                    canvas.drawArc(new RectF(cx - dp(5.5f), cy - dp(4.5f), cx + dp(5.5f), cy + dp(3.9f)), 0f, 180f, false, sp);
                    canvas.drawLine(cx, cy + dp(3.9f), cx, cy + dp(7.2f), sp);
                    canvas.drawLine(cx - dp(3.4f), cy + dp(7.2f), cx + dp(3.4f), cy + dp(7.2f), sp);
                    if (showDot) {
                        p.setColor(Color.parseColor("#EF4444"));
                        canvas.drawCircle(cx + dp(6.8f), cy - dp(7.2f), dp(2.6f), p);
                    }
                    break;
                }
                case GIF: {
                    sp.setColor(col);
                    sp.setStrokeWidth(dp(1.45f));
                    canvas.drawRoundRect(cx - dp(10.5f), cy - dp(6.8f), cx + dp(10.5f), cy + dp(6.8f), dp(3f), dp(3f), sp);
                    tp.setColor(col);
                    tp.setTextSize(dp(8.4f));
                    Paint.FontMetrics fm = tp.getFontMetrics();
                    canvas.drawText("GIF", cx, cy - (fm.ascent + fm.descent) / 2f, tp);
                    break;
                }
                case TRANSLATE: {
                    sp.setColor(col); sp.setStrokeWidth(dp(1.5f));
                    canvas.drawLine(cx - dp(7.6f), cy - dp(4.6f), cx - dp(0.4f), cy - dp(4.6f), sp);
                    canvas.drawLine(cx - dp(4f), cy - dp(7f), cx - dp(4f), cy - dp(4.6f), sp);
                    canvas.drawLine(cx - dp(6.5f), cy + dp(1.2f), cx - dp(1.4f), cy - dp(4.6f), sp);
                    canvas.drawLine(cx - dp(5.6f), cy - dp(2.2f), cx - dp(1.4f), cy + dp(1.8f), sp);
                    path.reset();
                    path.moveTo(cx + dp(0.4f), cy + dp(6.8f));
                    path.lineTo(cx + dp(4f), cy - dp(1.3f));
                    path.lineTo(cx + dp(7.6f), cy + dp(6.8f));
                    canvas.drawPath(path, sp);
                    canvas.drawLine(cx + dp(1.8f), cy + dp(3.8f), cx + dp(6.2f), cy + dp(3.8f), sp);
                    break;
                }
                case CLIPBOARD: {
                    sp.setColor(col); sp.setStrokeWidth(dp(1.55f));
                    canvas.drawRoundRect(cx - dp(6.2f), cy - dp(5.2f), cx + dp(6.2f), cy + dp(7.8f), dp(2f), dp(2f), sp);
                    p.setColor(col);
                    canvas.drawRoundRect(cx - dp(3.1f), cy - dp(7.4f), cx + dp(3.1f), cy - dp(3.5f), dp(1.1f), dp(1.1f), p);
                    if (showDot) {
                        p.setColor(accentColor);
                        canvas.drawCircle(cx + dp(6.8f), cy - dp(6.4f), dp(2.6f), p);
                    }
                    break;
                }
                case TOOLS: {
                    // Clean 4-square rounded grid icon
                    sp.setColor(col);
                    sp.setStrokeWidth(dp(1.45f));
                    float g = dp(1.4f), s = dp(5.2f), r = dp(1.6f);
                    canvas.drawRoundRect(cx - g - s, cy - g - s, cx - g, cy - g, r, r, sp);
                    canvas.drawRoundRect(cx + g, cy - g - s, cx + g + s, cy - g, r, r, sp);
                    canvas.drawRoundRect(cx - g - s, cy + g, cx - g, cy + g + s, r, r, sp);
                    p.setColor(col);
                    canvas.drawRoundRect(cx + g, cy + g, cx + g + s, cy + g + s, r, r, p);
                    if (showDot) {
                        p.setColor(dotColor != 0 ? dotColor : accentColor);
                        canvas.drawCircle(cx + dp(7.4f), cy - dp(6.8f), dp(2.6f), p);
                    }
                    break;
                }
            }
        }

        private void drawSparkle(Canvas canvas, float sx, float sy, float outerR, float innerR) {
            path.reset();
            path.moveTo(sx, sy - outerR);
            path.quadTo(sx + innerR * 0.45f, sy - innerR * 0.45f, sx + outerR, sy);
            path.quadTo(sx + innerR * 0.45f, sy + innerR * 0.45f, sx, sy + outerR);
            path.quadTo(sx - innerR * 0.45f, sy + innerR * 0.45f, sx - outerR, sy);
            path.quadTo(sx - innerR * 0.45f, sy - innerR * 0.45f, sx, sy - outerR);
            path.close();
            canvas.drawPath(path, p);
        }
    }
}
