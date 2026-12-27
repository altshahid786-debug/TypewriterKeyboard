package com.typewriter.keyboard;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.*;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.text.style.UnderlineSpan;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Uncluttered, Gboard-inspired smart toolbar:
 *  - Idle / expanded mode: spacious action rail with Themes, dedicated Cursor Pad (◁▷),
 *    Voice, GIF, Translate, Clipboard, and Tools Hub.
 *  - Typing mode: smoothly collapses secondary icons behind a single "▸" expand button so
 *    all 3 suggestion chips get generous width (~85dp each on 360dp portrait) with crisp
 *    micro-annotations (AUTO / Aa / ’ / ABBR / MY) without ever committing badge characters.
 */
public class KeyboardToolbarView extends LinearLayout {
    public interface Listener {
        void onThemesClick();
        void onCursorClick();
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
    private final LinearLayout sugWrap, railWrap;
    private final List<TextView> sugViews = new ArrayList<>();
    private final String[] rawWords = {"", "", ""};
    private final String[] chipTags = {"", "", ""};
    private final MiniIconButton btnThemes, btnExpand, btnCursor, btnVoice, btnGif, btnTranslate, btnClipboard, btnTools, btnCursorQuick;
    private final View div1, div2;

    public String activeDrawer = "keys";
    public boolean translateOpen = false;
    public boolean showClipDot = false;
    public boolean voiceActive = false;
    public boolean incognitoActive = false;
    private boolean userForcedRail = false;
    private boolean typingMode = false;
    private boolean highlightPrimary = false;
    private int primaryIndex = 1;

    public KeyboardToolbarView(Context context, Prefs prefs) {
        super(context);
        this.prefs = prefs;
        this.density = context.getResources().getDisplayMetrics().density;
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setPadding(dp(5), 0, dp(5), 0);
        setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, barHeightPx(context)));

        btnThemes = new MiniIconButton(context, MiniIconButton.Kind.TYPEWRITER, () -> { if (listener != null) listener.onThemesClick(); });
        addView(btnThemes, new LayoutParams(dp(34), dp(36)));

        // Typing mode: 3 wide annotated suggestion chips
        sugWrap = new LinearLayout(context);
        sugWrap.setOrientation(HORIZONTAL);
        sugWrap.setGravity(Gravity.CENTER);
        sugWrap.setLayoutParams(new LayoutParams(0, LayoutParams.MATCH_PARENT, 1f));
        div1 = new View(context);
        div1.setLayoutParams(new LayoutParams(dp(1), dp(16)));
        div2 = new View(context);
        div2.setLayoutParams(new LayoutParams(dp(1), dp(16)));

        for (int i = 0; i < 3; i++) {
            final int idx = i;
            final TextView tv = new TextView(context);
            tv.setGravity(Gravity.CENTER);
            tv.setTextSize(13f);
            tv.setSingleLine(true);
            tv.setEllipsize(TextUtils.TruncateAt.END);
            tv.setPadding(dp(4), dp(2), dp(4), dp(2));
            tv.setLayoutParams(new LayoutParams(0, LayoutParams.MATCH_PARENT, 1f));
            tv.setOnClickListener(v -> {
                String w = rawWords[idx];
                if (w != null && !w.isEmpty() && listener != null) listener.onSuggestionClick(w);
            });
            sugViews.add(tv);
            sugWrap.addView(tv);
            if (i == 0) sugWrap.addView(div1);
            if (i == 1) sugWrap.addView(div2);
        }
        addView(sugWrap);

        // Quick controls kept visible during typing (toggle full rail or open Cursor!)
        btnCursorQuick = new MiniIconButton(context, MiniIconButton.Kind.CURSOR, () -> { if (listener != null) listener.onCursorClick(); });
        btnExpand = new MiniIconButton(context, MiniIconButton.Kind.MORE, () -> {
            userForcedRail = !userForcedRail;
            updateBarMode();
            applyTheme();
        });
        addView(btnCursorQuick, new LayoutParams(dp(31), dp(36)));
        addView(btnExpand, new LayoutParams(dp(30), dp(36)));

        // Spacious full action rail (shown when idle or expanded via "⋯")
        railWrap = new LinearLayout(context);
        railWrap.setOrientation(HORIZONTAL);
        railWrap.setGravity(Gravity.CENTER_VERTICAL);
        railWrap.setLayoutParams(new LayoutParams(0, LayoutParams.MATCH_PARENT, 1f));

        btnCursor = new MiniIconButton(context, MiniIconButton.Kind.CURSOR, () -> { if (listener != null) listener.onCursorClick(); });
        btnVoice = new MiniIconButton(context, MiniIconButton.Kind.VOICE, () -> { if (listener != null) listener.onVoiceClick(); });
        btnGif = new MiniIconButton(context, MiniIconButton.Kind.GIF, () -> { if (listener != null) listener.onGifClick(); });
        btnTranslate = new MiniIconButton(context, MiniIconButton.Kind.TRANSLATE, () -> { if (listener != null) listener.onTranslateClick(); });
        btnClipboard = new MiniIconButton(context, MiniIconButton.Kind.CLIPBOARD, () -> { if (listener != null) listener.onClipboardClick(); });
        btnTools = new MiniIconButton(context, MiniIconButton.Kind.TOOLS, () -> { if (listener != null) listener.onToolsClick(); });

        MiniIconButton[] railBtns = {btnCursor, btnVoice, btnGif, btnTranslate, btnClipboard, btnTools};
        for (MiniIconButton b : railBtns) {
            railWrap.addView(b, new LayoutParams(0, dp(36), 1f));
        }
        addView(railWrap);

        setSuggestions(Arrays.asList("I'm", "I", "The"), false, 1, new String[]{"", "", ""}, false);
        applyTheme();
    }

    private int dp(float v) { return (int) (v * density); }

    private int barHeightPx(Context ctx) {
        boolean land = ctx.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        return dp(land ? 35f : 42f);
    }

    private boolean isToolsDrawer(String d) {
        return "tools".equals(d) || "calc".equals(d) || "numpad".equals(d)
            || "snippets".equals(d) || "symbols".equals(d) || "fonts".equals(d) || "ghost".equals(d);
    }

    public void setSuggestions(List<String> words) {
        setSuggestions(words, false, 1, new String[]{"", "", ""}, false);
    }

    public void setSuggestions(List<String> words, boolean isAutoCorrect, int primaryIdx) {
        setSuggestions(words, isAutoCorrect, primaryIdx, new String[]{"", "", ""}, false);
    }

    public void setSuggestions(List<String> words, boolean isAutoCorrect, int primaryIdx, String[] tags, boolean isTypingWord) {
        highlightPrimary = isAutoCorrect;
        primaryIndex = primaryIdx;
        if (isTypingWord && !typingMode) {
            userForcedRail = false; // auto-show wide suggestions when user starts typing a word
        }
        typingMode = isTypingWord;
        for (int i = 0; i < 3; i++) {
            rawWords[i] = i < words.size() && words.get(i) != null ? words.get(i) : "";
            chipTags[i] = (tags != null && i < tags.length && tags[i] != null) ? tags[i] : "";
        }
        updateBarMode();
        applySuggestionStyle();
    }

    private void updateBarMode() {
        boolean showSuggestions = typingMode && !userForcedRail;
        sugWrap.setVisibility(showSuggestions ? VISIBLE : GONE);
        btnCursorQuick.setVisibility(showSuggestions ? VISIBLE : GONE);
        btnExpand.setVisibility(VISIBLE);
        railWrap.setVisibility(showSuggestions ? GONE : VISIBLE);
        btnExpand.flipBack = !showSuggestions && typingMode;
        btnExpand.invalidate();
    }

    private void applySuggestionStyle() {
        TypewriterTheme t = prefs.getTheme();
        for (int i = 0; i < 3; i++) {
            TextView tv = sugViews.get(i);
            String w = rawWords[i];
            String tag = chipTags[i];
            if (w.isEmpty()) {
                tv.setText("");
                tv.setBackgroundColor(Color.TRANSPARENT);
                continue;
            }
            boolean isPrimary = (i == primaryIndex);
            // Render clean annotated label without mutating rawWords[i]!
            if (!tag.isEmpty()) {
                String badge = "MY".equals(tag) ? " ★" : ("’".equals(tag) ? " · ’" : " · " + tag);
                SpannableString ss = new SpannableString(w + badge);
                if (isPrimary && highlightPrimary) {
                    ss.setSpan(new UnderlineSpan(), 0, w.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    ss.setSpan(new StyleSpan(Typeface.BOLD), 0, w.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
                ss.setSpan(new RelativeSizeSpan(0.68f), w.length(), ss.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                ss.setSpan(new ForegroundColorSpan(isPrimary ? t.accent : t.muted), w.length(), ss.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                tv.setText(ss);
            } else if (isPrimary && highlightPrimary) {
                SpannableString ss = new SpannableString(w);
                ss.setSpan(new UnderlineSpan(), 0, w.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                tv.setText(ss);
            } else {
                tv.setText(w);
            }

            if (isPrimary && highlightPrimary) {
                tv.setTextColor(t.accentInk);
                tv.setTypeface(Typeface.DEFAULT_BOLD);
                tv.setBackground(KeyboardDrawers.roundBg(t.accentSoft, t.accent, dp(1), dp(8)));
            } else if (isPrimary) {
                tv.setTextColor(t.text);
                tv.setTypeface(Typeface.DEFAULT_BOLD);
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
        updateBarMode();
        applySuggestionStyle();

        btnThemes.apply(t.text, t.accent, t.accentSoft, "themes".equals(activeDrawer));
        boolean cursorOpen = "textedit".equals(activeDrawer);
        btnCursor.apply(t.text, t.accent, t.accentSoft, cursorOpen);
        btnCursorQuick.apply(t.text, t.accent, t.accentSoft, cursorOpen);
        btnExpand.apply(t.text, t.accent, t.accentSoft, userForcedRail && typingMode);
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
        enum Kind { TYPEWRITER, CURSOR, MORE, VOICE, GIF, TRANSLATE, CLIPBOARD, TOOLS }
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
        boolean flipBack = false;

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
                canvas.drawRoundRect(dp(2f), dp(4f), getWidth() - dp(2f), getHeight() - dp(4f), dp(8f), dp(8f), p);
                sp.setColor(accentColor);
                sp.setStrokeWidth(dp(1.1f));
                canvas.drawRoundRect(dp(2f), dp(4f), getWidth() - dp(2f), getHeight() - dp(4f), dp(8f), dp(8f), sp);
            }
            int col = active ? accentColor : iconColor;
            switch (kind) {
                case TYPEWRITER: {
                    RectF rect = new RectF(cx - dp(8.5f), cy - dp(8.5f), cx + dp(8.5f), cy + dp(8.5f));
                    p.setColor(Color.parseColor("#5CE1D6"));
                    canvas.drawRoundRect(rect, dp(4f), dp(4f), p);
                    sp.setColor(Color.parseColor("#183238"));
                    sp.setStrokeWidth(dp(1.3f));
                    canvas.drawRoundRect(rect, dp(4f), dp(4f), sp);
                    RectF paper = new RectF(cx - dp(5.6f), cy - dp(5.6f), cx + dp(5.6f), cy - dp(0.9f));
                    p.setColor(Color.parseColor("#E8FFFC"));
                    canvas.drawRoundRect(paper, dp(1.2f), dp(1.2f), p);
                    sp.setStrokeWidth(dp(0.9f));
                    canvas.drawRoundRect(paper, dp(1.2f), dp(1.2f), sp);
                    p.setColor(Color.parseColor("#183238"));
                    canvas.drawCircle(cx - dp(3.8f), cy + dp(2f), dp(1.05f), p);
                    canvas.drawCircle(cx, cy + dp(2f), dp(1.05f), p);
                    canvas.drawCircle(cx + dp(3.8f), cy + dp(2f), dp(1.05f), p);
                    canvas.drawRoundRect(cx - dp(4.2f), cy + dp(4.4f), cx + dp(4.2f), cy + dp(5.9f), dp(1f), dp(1f), p);
                    break;
                }
                case CURSOR: {
                    // Clean I-beam caret with subtle left/right arrows (◁ | ▷)
                    sp.setColor(col);
                    sp.setStrokeWidth(dp(1.5f));
                    canvas.drawLine(cx, cy - dp(6.2f), cx, cy + dp(6.2f), sp);
                    canvas.drawLine(cx - dp(2.2f), cy - dp(6.2f), cx + dp(2.2f), cy - dp(6.2f), sp);
                    canvas.drawLine(cx - dp(2.2f), cy + dp(6.2f), cx + dp(2.2f), cy + dp(6.2f), sp);
                    // Left chevron
                    path.reset();
                    path.moveTo(cx - dp(4.8f), cy - dp(3.2f));
                    path.lineTo(cx - dp(8.2f), cy);
                    path.lineTo(cx - dp(4.8f), cy + dp(3.2f));
                    canvas.drawPath(path, sp);
                    // Right chevron
                    path.reset();
                    path.moveTo(cx + dp(4.8f), cy - dp(3.2f));
                    path.lineTo(cx + dp(8.2f), cy);
                    path.lineTo(cx + dp(4.8f), cy + dp(3.2f));
                    canvas.drawPath(path, sp);
                    break;
                }
                case MORE: {
                    if (flipBack) {
                        sp.setColor(col); sp.setStrokeWidth(dp(1.7f));
                        path.reset();
                        path.moveTo(cx - dp(3f), cy - dp(4.5f));
                        path.lineTo(cx + dp(2.5f), cy);
                        path.lineTo(cx - dp(3f), cy + dp(4.5f));
                        canvas.drawPath(path, sp);
                    } else {
                        p.setColor(col);
                        canvas.drawCircle(cx - dp(5f), cy, dp(1.5f), p);
                        canvas.drawCircle(cx, cy, dp(1.5f), p);
                        canvas.drawCircle(cx + dp(5f), cy, dp(1.5f), p);
                    }
                    break;
                }
                case VOICE: {
                    p.setColor(col);
                    canvas.drawRoundRect(cx - dp(3.0f), cy - dp(7.4f), cx + dp(3.0f), cy + dp(0.7f), dp(3f), dp(3f), p);
                    sp.setColor(col);
                    sp.setStrokeWidth(dp(1.45f));
                    canvas.drawArc(new RectF(cx - dp(5.4f), cy - dp(4.3f), cx + dp(5.4f), cy + dp(3.8f)), 0f, 180f, false, sp);
                    canvas.drawLine(cx, cy + dp(3.8f), cx, cy + dp(7.0f), sp);
                    canvas.drawLine(cx - dp(3.2f), cy + dp(7.0f), cx + dp(3.2f), cy + dp(7.0f), sp);
                    if (showDot) {
                        p.setColor(Color.parseColor("#EF4444"));
                        canvas.drawCircle(cx + dp(6.4f), cy - dp(7.0f), dp(2.5f), p);
                    }
                    break;
                }
                case GIF: {
                    sp.setColor(col);
                    sp.setStrokeWidth(dp(1.4f));
                    canvas.drawRoundRect(cx - dp(10.2f), cy - dp(6.5f), cx + dp(10.2f), cy + dp(6.5f), dp(3f), dp(3f), sp);
                    tp.setColor(col);
                    tp.setTextSize(dp(8.1f));
                    Paint.FontMetrics fm = tp.getFontMetrics();
                    canvas.drawText("GIF", cx, cy - (fm.ascent + fm.descent) / 2f, tp);
                    break;
                }
                case TRANSLATE: {
                    sp.setColor(col); sp.setStrokeWidth(dp(1.45f));
                    canvas.drawLine(cx - dp(7.4f), cy - dp(4.5f), cx - dp(0.4f), cy - dp(4.5f), sp);
                    canvas.drawLine(cx - dp(3.9f), cy - dp(6.8f), cx - dp(3.9f), cy - dp(4.5f), sp);
                    canvas.drawLine(cx - dp(6.3f), cy + dp(1.2f), cx - dp(1.4f), cy - dp(4.5f), sp);
                    canvas.drawLine(cx - dp(5.4f), cy - dp(2.1f), cx - dp(1.4f), cy + dp(1.7f), sp);
                    path.reset();
                    path.moveTo(cx + dp(0.4f), cy + dp(6.6f));
                    path.lineTo(cx + dp(3.9f), cy - dp(1.3f));
                    path.lineTo(cx + dp(7.4f), cy + dp(6.6f));
                    canvas.drawPath(path, sp);
                    canvas.drawLine(cx + dp(1.7f), cy + dp(3.7f), cx + dp(6.1f), cy + dp(3.7f), sp);
                    break;
                }
                case CLIPBOARD: {
                    sp.setColor(col); sp.setStrokeWidth(dp(1.5f));
                    canvas.drawRoundRect(cx - dp(6.0f), cy - dp(5.0f), cx + dp(6.0f), cy + dp(7.5f), dp(2f), dp(2f), sp);
                    p.setColor(col);
                    canvas.drawRoundRect(cx - dp(3.0f), cy - dp(7.2f), cx + dp(3.0f), cy - dp(3.4f), dp(1.1f), dp(1.1f), p);
                    if (showDot) {
                        p.setColor(accentColor);
                        canvas.drawCircle(cx + dp(6.4f), cy - dp(6.2f), dp(2.5f), p);
                    }
                    break;
                }
                case TOOLS: {
                    sp.setColor(col);
                    sp.setStrokeWidth(dp(1.4f));
                    float g = dp(1.4f), s = dp(5.0f), r = dp(1.5f);
                    canvas.drawRoundRect(cx - g - s, cy - g - s, cx - g, cy - g, r, r, sp);
                    canvas.drawRoundRect(cx + g, cy - g - s, cx + g + s, cy - g, r, r, sp);
                    canvas.drawRoundRect(cx - g - s, cy + g, cx - g, cy + g + s, r, r, sp);
                    canvas.drawRoundRect(cx + g, cy + g, cx + g + s, cy + g + s, r, r, sp);
                    if (showDot) {
                        p.setColor(dotColor != 0 ? dotColor : accentColor);
                        canvas.drawCircle(cx + g + s + dp(1.4f), cy - g - s - dp(1.0f), dp(2.5f), p);
                    }
                    break;
                }
            }
        }
    }
}
