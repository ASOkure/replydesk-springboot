package com.mantletechsolutions.replydesk.search;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.regex.Pattern;

/** Reply drafts written without AI, from the business's own sentences. Port of plainDraft and followupDraft in src/ai.js. */
public final class Drafts {
    private Drafts() {}

    public record Draft(String draft, String note) {}

    private static final Pattern PARTS = Pattern.compile("(?<=[?.!])[\\s\\u00A0\\uFEFF]+|\\n+", Pattern.UNICODE_CHARACTER_CLASS);

    public static String firstName(String name) { return name.split(" ", -1)[0]; }

    public static Draft plain(String name, String message, List<Passage> passages, String signature) {
        record Hit(Search.Ranked r, String q) {}
        List<Hit> hits = new ArrayList<>();
        for (String part : PARTS.split(message, -1)) {
            List<Search.Ranked> top = Search.rank(part, passages, 1);
            if (top.isEmpty()) continue;
            Search.Ranked a = top.get(0);
            if ((a.coverage() >= 0.5 || (a.coverage() >= 0.3 && a.matches() > 1)) && hits.stream().noneMatch(h -> h.r().text().equals(a.text())))
                hits.add(new Hit(a, part));
        }
        List<Hit> used = hits.subList(0, Math.min(3, hits.size()));
        List<String> bits = used.stream().map(h -> Search.bestSentences(h.q(), h.r().text())).toList();
        String middle = bits.isEmpty() ? "I'm checking this for you and will come back with a full answer." : String.join("\n\n", bits);
        String draft = "Hi " + firstName(name) + ",\n\nThanks for getting in touch.\n\n" + middle + "\n\n" + signature;
        String note = bits.isEmpty() ? "Nothing in your documents answers this. Please write the reply yourself."
                : "Taken from: " + String.join(", ", new LinkedHashSet<>(used.stream().map(h -> h.r().title()).toList())) + ". Read it before sending.";
        return new Draft(draft, note);
    }

    public static String followUp(String name, String signature) {
        return "Hi " + firstName(name) + ",\n\nJust checking you got my last message. Is there anything else you'd like to know, or would you like to go ahead?\n\n" + signature;
    }
}
