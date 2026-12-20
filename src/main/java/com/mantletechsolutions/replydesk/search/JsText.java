package com.mantletechsolutions.replydesk.search;

/** String helpers that behave exactly like their JavaScript namesakes, so the search port ranks as Node does. */
public final class JsText {
    private JsText() {}

    /** JavaScript's String.prototype.trim: strips whitespace and line terminators as ECMAScript defines them. */
    public static String trim(String s) {
        int start = 0, end = s.length();
        while (start < end && isJsSpace(s.charAt(start))) start++;
        while (end > start && isJsSpace(s.charAt(end - 1))) end--;
        return s.substring(start, end);
    }

    static boolean isJsSpace(char c) {
        return c == ' ' || c == '\t' || c == '\n' || c == '\r' || c == '\u000B' || c == '\f' || c == '\u00A0' || c == '\uFEFF'
                || c == '\u1680' || (c >= '\u2000' && c <= '\u200A') || c == '\u2028' || c == '\u2029' || c == '\u202F'
                || c == '\u205F' || c == '\u3000';
    }

    /** JavaScript's slice(0, n) for a prefix. */
    public static String prefix(String s, int n) {
        return s.length() <= n ? s : s.substring(0, n);
    }
}
