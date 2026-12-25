package com.typewriter.keyboard;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/**
 * Pure-Java recursive-descent calculator evaluator (+, -, *, /, %, ^, parentheses, unary minus).
 * Zero dependencies, safe (no ScriptEngine/eval), instant evaluation right inside the keyboard.
 */
public class CalcEngine {
    private String s;
    private int pos;

    public static String evaluate(String expr) {
        if (expr == null) return "";
        String clean = expr.replace('×', '*').replace('÷', '/').replace('−', '-').replace(",", "").replaceAll("\\s+", "");
        if (clean.isEmpty()) return "";
        try {
            CalcEngine p = new CalcEngine(clean);
            double v = p.parseExpr();
            if (p.pos != clean.length() || Double.isNaN(v) || Double.isInfinite(v)) return "";
            DecimalFormat df = new DecimalFormat("0.########", DecimalFormatSymbols.getInstance(Locale.US));
            String out = df.format(v);
            return "-0".equals(out) ? "0" : out;
        } catch (Exception e) {
            return "";
        }
    }

    private CalcEngine(String s) { this.s = s; this.pos = 0; }

    private int ch() { return pos < s.length() ? s.charAt(pos) : -1; }
    private boolean eat(int target) {
        if (ch() == target) { pos++; return true; }
        return false;
    }

    private double parseExpr() {
        double x = parseTerm();
        while (true) {
            if (eat('+')) x += parseTerm();
            else if (eat('-')) x -= parseTerm();
            else return x;
        }
    }

    private double parseTerm() {
        double x = parsePower();
        while (true) {
            if (eat('*')) x *= parsePower();
            else if (eat('/')) {
                double d = parsePower();
                if (d == 0.0) throw new ArithmeticException("div0");
                x /= d;
            } else if (eat('%')) {
                x = x / 100.0;
            } else return x;
        }
    }

    private double parsePower() {
        double x = parseFactor();
        if (eat('^')) x = Math.pow(x, parsePower());
        return x;
    }

    private double parseFactor() {
        if (eat('+')) return parseFactor();
        if (eat('-')) return -parseFactor();
        if (eat('(')) {
            double x = parseExpr();
            eat(')');
            return x;
        }
        int start = pos;
        while ((ch() >= '0' && ch() <= '9') || ch() == '.') pos++;
        if (pos == start) throw new IllegalArgumentException("bad token");
        return Double.parseDouble(s.substring(start, pos));
    }
}
