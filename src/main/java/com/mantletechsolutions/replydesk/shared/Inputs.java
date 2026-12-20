package com.mantletechsolutions.replydesk.shared;

import com.mantletechsolutions.replydesk.search.JsText;
import java.util.Locale;
import java.util.regex.Pattern;
import tools.jackson.databind.JsonNode;

/** Checks request fields the way the Node app's str() and mail() helpers do, with the same messages. */
public final class Inputs {
    private Inputs() {}

    private static final Pattern EMAIL = Pattern.compile("^[^\\s@<>,;\"]+@[^\\s@<>,;\"]+\\.[^\\s@<>,;\"]+$");
    private static final Pattern NEWLINES = Pattern.compile("[\\r\\n]+");

    /** The field when it is a JSON string, otherwise null. */
    public static String raw(JsonNode body, String field) {
        if (body == null) return null;
        JsonNode v = body.get(field);
        return v != null && v.isString() ? v.asString() : null;
    }

    public static String str(JsonNode body, String field, String name, int max) { return str(raw(body, field), name, max, 1); }

    public static String str(JsonNode body, String field, String name, int max, int min) { return str(raw(body, field), name, max, min); }

    public static String str(String v, String name, int max, int min) {
        String s = v == null ? "" : JsText.trim(v);
        if (s.length() < min) throw new ApiException(400, min > 1 ? name + " must be at least " + min + " characters" : name + " is required");
        if (s.length() > max) throw new ApiException(400, name + " is too long");
        return s;
    }

    public static String oneLine(String s) { return NEWLINES.matcher(s).replaceAll(" "); }

    public static String mail(JsonNode body, String field) { return mail(raw(body, field)); }

    public static String mail(String v) {
        String s = str(v, "Email", 200, 1).toLowerCase(Locale.ROOT);
        if (!EMAIL.matcher(s).matches()) throw new ApiException(400, "That email address does not look right");
        return s;
    }

    /** JavaScript's Number(v) for a JSON value: numbers as they are, strings parsed, anything else NaN. */
    public static double number(JsonNode body, String field) {
        JsonNode v = body == null ? null : body.get(field);
        if (v == null || v.isNull()) return Double.NaN;
        if (v.isNumber()) return v.asDouble();
        if (v.isBoolean()) return v.asBoolean() ? 1 : 0;
        if (v.isString()) {
            String s = JsText.trim(v.asString());
            if (s.isEmpty()) return 0;
            try { return Double.parseDouble(s); } catch (NumberFormatException e) { return Double.NaN; }
        }
        return Double.NaN;
    }

    /** A record id from a path or body: a positive whole number, or 0 when it is not one. */
    public static long id(String s) {
        try {
            long n = Long.parseLong(JsText.trim(s));
            return n > 0 ? n : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** JavaScript truthiness of a JSON field. */
    public static boolean truthy(JsonNode body, String field) {
        JsonNode v = body == null ? null : body.get(field);
        if (v == null || v.isNull() || v.isMissingNode()) return false;
        if (v.isBoolean()) return v.asBoolean();
        if (v.isNumber()) { double d = v.asDouble(); return d != 0 && !Double.isNaN(d); }
        if (v.isString()) return !v.asString().isEmpty();
        return true;
    }
}
