package dev.lumen.core;

import java.util.Locale;

/** Калькулятор: + - * / ( ), «:» как деление. */
public final class Calc {
    private final String s;
    private int i, depth;
    private Calc(String s) { this.s = s; }

    /** Результат или NaN, если пример непонятен. */
    public static double eval(String t) {
        Calc c = new Calc(t.replace(',', '.').replace('х', '*').replace('x', '*').replace(':', '/').replaceAll("\\s+", ""));
        try {
            double v = c.sum();
            return c.i == c.s.length() && Double.isFinite(v) ? v : Double.NaN;
        } catch (RuntimeException e) { return Double.NaN; }
    }
    private char at() { return i < s.length() ? s.charAt(i) : 0; }
    private double sum() {
        double v = mul();
        while (at() == '+' || at() == '-') v = s.charAt(i++) == '+' ? v + mul() : v - mul();
        return v;
    }
    private double mul() {
        double v = one();
        while (at() == '*' || at() == '/') v = s.charAt(i++) == '*' ? v * one() : v / one();
        return v;
    }
    private double one() {
        if (++depth > 200) throw new IllegalStateException();
        try {
            if (at() == '-') { i++; return -one(); }
            if (at() == '(') { i++; double v = sum(); if (at() != ')') throw new IllegalStateException(); i++; return v; }
            int b = i;
            while (Character.isDigit(at()) || at() == '.') i++;
            return Double.parseDouble(s.substring(b, i));
        } finally { depth--; }
    }
    public static String text(String q) {
        double v = eval(q);
        if (Double.isNaN(v)) return null;
        String r = v == Math.rint(v) && Math.abs(v) < 1e15 ? String.valueOf((long) v) : String.format(Locale.ROOT, "%.3f", v);
        long n = (long) Math.ceil(v);
        return q.trim() + " = " + r + (v >= 64 && v < 1e9 ? "  (" + n / 64 + " стаков" + (n % 64 > 0 ? " и " + n % 64 : "") + ")" : "");
    }
}
