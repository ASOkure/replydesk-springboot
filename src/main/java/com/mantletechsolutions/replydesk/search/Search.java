package com.mantletechsolutions.replydesk.search;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds the passages that best match a question. A line-by-line port of the Node app's src/search.js:
 * same word lists, same stemming, same scores, so customers get the same answers after the switch.
 * SearchParityTest compares it with output from the Node code.
 */
public final class Search {
    private Search() {}

    private static final Set<String> STOP = Set.of(("a an and are as at be by can could do does did for from get got has have how i if in is it its me my of on or our "
            + "please so tell that the their them there they this to us was we what when where which who why will with would you your about any am im id "
            + "much many need want like know hi hello thanks thank allow also possible ok okay take").split(" "));
    private static final String[][] SAME = {{"pet", "dog", "cat", "animal"}, {"repair", "fix", "broken", "leak", "fault"}, {"price", "cost", "fee", "charge"},
            {"open", "hour", "opening"}, {"cancel", "cancellation"}, {"refund", "moneyback"}, {"park", "parking", "car"},
            {"view", "viewing", "visit"}, {"book", "booking", "appointment"}, {"boiler", "heating"}, {"weekend", "saturday", "sunday"},
            {"contact", "phone", "email", "call"}, {"deliver", "delivery", "shipping"}};
    private static final Map<String, List<String>> SYN = new HashMap<>();

    static {
        for (String[] g : SAME) {
            List<String> s = new ArrayList<>();
            for (String w : g) s.add(stem(w));
            for (String w : s) SYN.put(w, List.copyOf(s));
        }
    }

    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{N}]+");
    private static final Pattern BLOCKS = Pattern.compile("\\n{2,}|\\n(?=#)");
    private static final Pattern HEADING = Pattern.compile("^#{1,4}[\\s\\u00A0\\uFEFF]+(.+?)(?:\\n([\\s\\S]*))?\\z",
            Pattern.UNIX_LINES | Pattern.UNICODE_CHARACTER_CLASS);
    private static final Pattern SENTENCE = Pattern.compile("[^.!?\\n]+(?:[.!?](?![\\s\\u00A0\\uFEFF]|\\z)[^.!?\\n]*)*[.!?]?",
            Pattern.UNICODE_CHARACTER_CLASS);

    public static String stem(String w) {
        if (w.length() > 5 && w.endsWith("ing")) w = w.substring(0, w.length() - 3);
        else if (w.length() > 4 && w.endsWith("ies")) return w.substring(0, w.length() - 3) + "y";
        else if (w.length() > 4 && w.endsWith("ed")) w = w.substring(0, w.length() - 2);
        else if (w.length() > 3 && w.endsWith("s") && !w.endsWith("ss")) w = w.substring(0, w.length() - 1);
        if (w.length() > 4 && w.endsWith("e")) w = w.substring(0, w.length() - 1);
        return w;
    }

    public static List<String> words(String text) {
        String s = String.valueOf(text).toLowerCase(Locale.ROOT).replace("’", "").replace("'", "");
        List<String> out = new ArrayList<>();
        Matcher m = WORD.matcher(s);
        while (m.find()) if (!STOP.contains(m.group())) out.add(stem(m.group()));
        return out;
    }

    public record Chunk(String heading, String text) {}

    public static List<Chunk> chunk(String text) { return chunk(text, 700); }

    public static List<Chunk> chunk(String text, int max) {
        List<Chunk> out = new ArrayList<>();
        String head = "";
        StringBuilder buf = new StringBuilder();
        for (String raw : BLOCKS.split(String.valueOf(text).replace("\r", ""), -1)) {
            String p = JsText.trim(raw);
            if (p.isEmpty()) continue;
            Matcher h = HEADING.matcher(p);
            if (h.find()) {
                push(out, head, buf);
                head = JsText.trim(h.group(1));
                p = JsText.trim(h.group(2) == null ? "" : h.group(2));
                if (p.isEmpty()) continue;
            }
            while (p.length() > max) {
                int cut = p.lastIndexOf(". ", max);
                if (cut < max / 3.0) cut = p.lastIndexOf(' ', max);
                if (cut < 1) cut = max - 1;
                push(out, head, buf);
                buf.append(p, 0, cut + 1);
                push(out, head, buf);
                p = JsText.trim(p.substring(cut + 1));
            }
            if (buf.length() + p.length() > max) push(out, head, buf);
            if (!buf.isEmpty()) buf.append('\n');
            buf.append(p);
        }
        push(out, head, buf);
        return out;
    }

    private static void push(List<Chunk> out, String head, StringBuilder buf) {
        String t = JsText.trim(buf.toString());
        if (!t.isEmpty()) out.add(new Chunk(head, t));
        buf.setLength(0);
    }

    public record Ranked(Passage passage, double score, double coverage, int matches) {
        public String text() { return passage.text(); }
        public String title() { return passage.title(); }
        public String heading() { return passage.heading(); }
    }

    private static List<String> group(String w) { return SYN.getOrDefault(w, List.of(w)); }

    /** Passages that match the question, best first, with score and coverage (0 to 1). */
    public static List<Ranked> rank(String question, List<Passage> passages, int limit) {
        List<String> q = new ArrayList<>(new LinkedHashSet<>(words(question)));
        if (q.isEmpty() || passages.isEmpty()) return List.of();
        List<List<String>> docs = new ArrayList<>();
        for (Passage p : passages)
            docs.add(words(nz(p.title()) + " " + nz(p.heading()) + " " + p.heading() + " " + p.text()));
        double avg = 0;
        for (List<String> d : docs) avg += d.size();
        avg = avg / docs.size();
        double[] idf = new double[q.size()];
        double total = 0;
        for (int k = 0; k < q.size(); k++) {
            List<String> g = group(q.get(k));
            int n = 0;
            for (List<String> d : docs) if (d.stream().anyMatch(g::contains)) n++;
            idf[k] = Math.log(1 + (docs.size() - n + 0.5) / (n + 0.5));
            total += idf[k];
        }
        List<Ranked> out = new ArrayList<>();
        for (int i = 0; i < passages.size(); i++) {
            double score = 0, hit = 0;
            int matches = 0;
            List<String> doc = docs.get(i);
            for (int k = 0; k < q.size(); k++) {
                String w = q.get(k);
                List<String> g = group(w);
                double tf = 0;
                for (String x : doc) tf += x.equals(w) ? 1 : g.contains(x) ? 0.7 : 0;
                if (tf != 0) {
                    matches++;
                    hit += idf[k];
                    score += idf[k] * tf * 2.2 / (tf + 1.2 * (0.25 + 0.75 * doc.size() / avg));
                }
            }
            if (score > 0) out.add(new Ranked(passages.get(i), score, hit / total, matches));
        }
        out.sort(Comparator.comparingDouble(Ranked::score).reversed());
        return out.size() > limit ? List.copyOf(out.subList(0, limit)) : out;
    }

    private static String nz(String s) { return s == null || s.isEmpty() ? "" : s; }

    /** The one or two sentences in a passage closest to the question, always copied word for word. */
    public static String bestSentences(String question, String text) { return bestSentences(question, text, 2); }

    public static String bestSentences(String question, String text, int n) {
        Set<String> q = new java.util.HashSet<>();
        for (String w : words(question)) q.addAll(group(w));
        List<String> s = new ArrayList<>();
        Matcher m = SENTENCE.matcher(text);
        boolean any = false;
        while (m.find()) {
            any = true;
            String t = JsText.trim(m.group());
            if (!t.isEmpty()) s.add(t);
        }
        if (!any) s.add(text);
        if (s.isEmpty()) return text;
        int best = 0, bestV = -1;
        for (int i = 0; i < s.size(); i++) {
            int v = (int) words(s.get(i)).stream().filter(q::contains).distinct().count();
            if (v > bestV) { bestV = v; best = i; }
        }
        return String.join(" ", s.subList(best, Math.min(s.size(), best + n)));
    }

    public record Source(String title, String heading, String quote) {}

    public record Answer(boolean answered, String answer, List<Source> sources) {
        public static final Answer NONE = new Answer(false, "", List.of());
    }

    public static Answer searchAnswer(String question, List<Passage> passages) {
        List<Ranked> r = rank(question, passages, 1);
        if (r.isEmpty() || r.get(0).coverage() < 0.5) return Answer.NONE;
        Ranked best = r.get(0);
        String quote = bestSentences(question, best.text());
        return new Answer(true, quote, List.of(new Source(best.title(), best.heading(), quote)));
    }
}
