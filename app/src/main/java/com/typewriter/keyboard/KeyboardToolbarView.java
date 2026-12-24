package com.typewriter.keyboard;

import android.content.Context;
import android.graphics.*;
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
        void onTranslateClick();
        void onClipboardClick();
        void onGhostClick();
        void onSuggestionClick(String word);
    }

    private final Prefs prefs;
    private final float density;
    public Listener listener;
    private final List<TextView> sugViews = new ArrayList<>();
    private final MiniIconButton btnThemes, btnTranslate, btnClipboard, btnGhost;
    private final View div1, div2;

    public String activeDrawer = "keys";
    public boolean translateOpen = false;
    public boolean showClipDot = false;

    public KeyboardToolbarView(Context context, Prefs prefs) {
        super(context);
        this.prefs = prefs;
        this.density = context.getResources().getDisplayMetrics().density;
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setPadding(dp(6), 0, dp(6), 0);
        setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, dp(44)));

        btnThemes = new MiniIconButton(context, MiniIconButton.Kind.TYPEWRITER, () -> { if (listener != null) listener.onThemesClick(); });
        addView(btnThemes, new LayoutParams(dp(36), dp(36)));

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
            tv.setTextSize(14f);
            tv.setSingleLine(true);
            tv.setPadding(dp(4), 0, dp(4), 0);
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

        btnTranslate = new MiniIconButton(context, MiniIconButton.Kind.TRANSLATE, () -> { if (listener != null) listener.onTranslateClick(); });
        btnClipboard = new MiniIconButton(context, MiniIconButton.Kind.CLIPBOARD, () -> { if (listener != null) listener.onClipboardClick(); });
        btnGhost = new MiniIconButton(context, MiniIconButton.Kind.GHOST, () -> { if (listener != null) listener.onGhostClick(); });
        addView(btnTranslate, new LayoutParams(dp(35), dp(36)));
        addView(btnClipboard, new LayoutParams(dp(35), dp(36)));
        addView(btnGhost, new LayoutParams(dp(35), dp(36)));

        setSuggestions(Arrays.asList("I'm", "I", "The"));
        applyTheme();
    }

    private int dp(float v) { return (int) (v * density); }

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

    public void applyTheme() {
        TypewriterTheme t = prefs.getTheme();
        setBackgroundColor(t.toolbarBg);
        div1.setBackgroundColor(t.toolbarBorder);
        div2.setBackgroundColor(t.toolbarBorder);
        applySuggestionStyle();

        btnThemes.apply(t.text, t.accent, t.accentSoft, "themes".equals(activeDrawer));
        btnTranslate.apply(t.text, t.accent, t.accentSoft, translateOpen);
        btnClipboard.apply(t.text, t.accent, t.accentSoft, "clipboard".equals(activeDrawer));
        btnGhost.apply(t.text, t.accent, t.accentSoft, "ghost".equals(activeDrawer));
    }

    private static class MiniIconButton extends View {
        enum Kind { TYPEWRITER, TRANSLATE, CLIPBOARD, GHOST }
        private final Kind kind;
        private final float density;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private int iconColor = Color.DKGRAY, accentColor = Color.parseColor("#0D9488"), activeBg = 0x220D9488;
        private boolean active = false;
        boolean showDot = false;

        MiniIconButton(Context ctx, Kind kind, Runnable onClick) {
            super(ctx);
            this.kind = kind;
            this.density = ctx.getResources().getDisplayMetrics().density;
            sp.setStyle(Paint.Style.STROKE);
            sp.setStrokeCap(Paint.Cap.ROUND);
            sp.setStrokeJoin(Paint.Join.ROUND);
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
                canvas.drawRoundRect(dp(2f), dp(3f), getWidth() - dp(2f), getHeight() - dp(3f), dp(9f), dp(9f), p);
                sp.setColor(accentColor);
                sp.setStrokeWidth(dp(1.2f));
                canvas.drawRoundRect(dp(2f), dp(3f), getWidth() - dp(2f), getHeight() - dp(3f), dp(9f), dp(9f), sp);
            }
            int col = active ? accentColor : iconColor;
            switch (kind) {
                case TYPEWRITER: {
                    RectF rect = new RectF(cx - dp(9.5f), cy - dp(9.5f), cx + dp(9.5f), cy + dp(9.5f));
                    p.setColor(Color.parseColor("#5CE1D6"));
                    canvas.drawRoundRect(rect, dp(4.5f), dp(4.5f), p);
                    sp.setColor(Color.parseColor("#183238"));
                    sp.setStrokeWidth(dp(1.5f));
                    canvas.drawRoundRect(rect, dp(4.5f), dp(4.5f), sp);
                    RectF paper = new RectF(cx - dp(6.5f), cy - dp(6.5f), cx + dp(6.5f), cy - dp(1f));
                    p.setColor(Color.parseColor("#E8FFFC"));
                    canvas.drawRoundRect(paper, dp(1.5f), dp(1.5f), p);
                    sp.setStrokeWidth(dp(1.1f));
                    canvas.drawRoundRect(paper, dp(1.5f), dp(1.5f), sp);
                    p.setColor(Color.parseColor("#183238"));
                    canvas.drawCircle(cx - dp(4.5f), cy + dp(2.2f), dp(1.2f), p);
                    canvas.drawCircle(cx, cy + dp(2.2f), dp(1.2f), p);
                    canvas.drawCircle(cx + dp(4.5f), cy + dp(2.2f), dp(1.2f), p);
                    canvas.drawRoundRect(cx - dp(5f), cy + dp(5f), cx + dp(5f), cy + dp(6.8f), dp(1f), dp(1f), p);
                    break;
                }
                case TRANSLATE: {
                    sp.setColor(col); sp.setStrokeWidth(dp(1.6f));
                    canvas.drawLine(cx - dp(8.5f), cy - dp(5f), cx - dp(0.5f), cy - dp(5f), sp);
                    canvas.drawLine(cx - dp(4.5f), cy - dp(7.5f), cx - dp(4.5f), cy - dp(5f), sp);
                    canvas.drawLine(cx - dp(7f), cy + dp(1.5f), cx - dp(1.5f), cy - dp(5f), sp);
                    canvas.drawLine(cx - dp(6.2f), cy - dp(2.5f), cx - dp(1.5f), cy + dp(2f), sp);
                    path.reset();
                    path.moveTo(cx + dp(0.5f), cy + dp(7.5f));
                    path.lineTo(cx + dp(4.5f), cy - dp(1.5f));
                    path.lineTo(cx + dp(8.5f), cy + dp(7.5f));
                    canvas.drawPath(path, sp);
                    canvas.drawLine(cx + dp(2f), cy + dp(4.2f), cx + dp(7f), cy + dp(4.2f), sp);
                    break;
                }
                case CLIPBOARD: {
                    sp.setColor(col); sp.setStrokeWidth(dp(1.65f));
                    canvas.drawRoundRect(cx - dp(6.8f), cy - dp(5.5f), cx + dp(6.8f), cy + dp(8.5f), dp(2.2f), dp(2.2f), sp);
                    p.setColor(col);
                    canvas.drawRoundRect(cx - dp(3.4f), cy - dp(8f), cx + dp(3.4f), cy - dp(3.8f), dp(1.2f), dp(1.2f), p);
                    if (showDot) {
                        p.setColor(accentColor);
                        canvas.drawCircle(cx + dp(7.5f), cy - dp(7f), dp(2.8f), p);
                    }
                    break;
                }
                case GHOST: {
                    sp.setColor(col); sp.setStrokeWidth(dp(1.65f));
                    float top = cy - dp(8f), bot = cy + dp(8f);
                    path.reset();
                    path.moveTo(cx - dp(7f), bot);
                    path.lineTo(cx - dp(7f), cy - dp(1f));
                    path.arcTo(new RectF(cx - dp(7f), top, cx + dp(7f), cy + dp(6f)), 180f, 180f, false);
                    path.lineTo(cx + dp(7f), bot);
                    path.lineTo(cx + dp(3.5f), bot - dp(2.2f));
                    path.lineTo(cx, bot);
                    path.lineTo(cx - dp(3.5f), bot - dp(2.2f));
                    path.close();
                    canvas.drawPath(path, sp);
                    p.setColor(col);
                    canvas.drawCircle(cx - dp(2.4f), cy - dp(1f), dp(1.05f), p);
                    canvas.drawCircle(cx + dp(2.4f), cy - dp(1f), dp(1.05f), p);
                    break;
                }
            }
        }
    }
}
