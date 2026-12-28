package com.typewriter.keyboard;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/**
 * Pure-Java recursive-descent scientific calculator evaluator
 * (+, -, *, /, %, ^, parentheses, unary minus, √/sqrt, π/pi, sin/cos/tan in degrees, log, ln, implicit multiply).
 * Zero dependencies, safe (no ScriptEngine/eval), instant evaluation right inside the keyboard.
 */
public class CalcEngine {
    private final String s;
    private int pos;

    public static String evaluate(String expr) {
        if (expr == null) return "";
        String clean = expr
            .replace('×', '*')
            .replace('÷', '/')
            .replace('−', '-')
            .replace("√", "sqrt")
            .replace("π", "pi")
            .replace(",", "")
            .replaceAll("\\s+", "")
            .toLowerCase(Locale.US);
        if (clean.isEmpty()) return "";
        try {
            CalcEngine p = new CalcEngine(clean);
            double v = p.parseExpr();
            if (p.pos != clean.length() || Double.isNaN(v) || Double.isInfinite(v)) return "";
            if (Math.abs(v) < 1e-12) v = 0.0;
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
    private static boolean isIdentStart(int c) {
        return c >= 'a' && c <= 'z';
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
            } else if (ch() == '(' || isIdentStart(ch())) {
                x *= parsePower();
            } else {
                return x;
            }
        }
    }

    private double parsePower() {
        double x = parseFactor();
        if (eat('^')) x = Math.pow(x, parsePower());
        return x;
    }

    private double parseFuncArg() {
        if (eat('(')) {
            double x = parseExpr();
            if (!eat(')')) {
                // Allow unclosed trailing paren during live typing preview
            }
            return x;
        }
        return parseFactor();
    }

    private double parseFactor() {
        if (eat('+')) return parseFactor();
        if (eat('-')) return -parseFactor();
        if (eat('(')) {
            double x = parseExpr();
            eat(')');
            return x;
        }
        if (isIdentStart(ch())) {
            int start = pos;
            while (isIdentStart(ch())) pos++;
            String fn = s.substring(start, pos);
            switch (fn) {
                case "pi":
                    return Math.PI;
                case "e":
                    return Math.E;
                case "sqrt": {
                    double a = parseFuncArg();
                    if (a < 0.0) throw new ArithmeticException("neg_sqrt");
                    return Math.sqrt(a);
                }
                case "sin":
                    return Math.sin(Math.toRadians(parseFuncArg()));
                case "cos":
                    return Math.cos(Math.toRadians(parseFuncArg()));
                case "tan": {
                    double rad = Math.toRadians(parseFuncArg());
                    if (Math.abs(Math.cos(rad)) < 1e-12) throw new ArithmeticException("tan_undef");
                    return Math.tan(rad);
                }
                case "log": {
                    double a = parseFuncArg();
                    if (a <= 0.0) throw new ArithmeticException("bad_log");
                    return Math.log10(a);
                }
                case "ln": {
                    double a = parseFuncArg();
                    if (a <= 0.0) throw new ArithmeticException("bad_ln");
                    return Math.log(a);
                }
                default:
                    throw new IllegalArgumentException("unknown fn: " + fn);
            }
        }
        int start = pos;
        while ((ch() >= '0' && ch() <= '9') || ch() == '.') pos++;
        if (pos == start) throw new IllegalArgumentException("bad token");
        return Double.parseDouble(s.substring(start, pos));
    }
}
