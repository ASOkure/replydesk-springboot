package com.mantletechsolutions.replydesk;

import static org.assertj.core.api.Assertions.assertThat;

import com.mantletechsolutions.replydesk.search.Drafts;
import com.mantletechsolutions.replydesk.search.Passage;
import com.mantletechsolutions.replydesk.search.Search;
import com.mantletechsolutions.replydesk.support.Sample;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The Java search gives exactly what the Node search gave. node-search-parity.json was written by
 * running the Node app's src/search.js and src/ai.js on the sample documents and questions.
 */
class SearchParityTest {
    static final JsonNode NODE;
    static final List<Passage> PASSAGES = new ArrayList<>();

    static {
        try (InputStream in = SearchParityTest.class.getResourceAsStream("/node-search-parity.json")) {
            NODE = JsonMapper.builder().build().readTree(in);
        } catch (Exception e) {
            throw new ExceptionInInitializerError(e);
        }
        for (Sample.Doc d : Sample.DOCUMENTS)
            for (Search.Chunk c : Search.chunk(d.body())) PASSAGES.add(new Passage(d.title(), c.heading(), c.text()));
    }

    private static List<String> strings(JsonNode a) {
        List<String> out = new ArrayList<>();
        a.forEach(x -> out.add(x.asString()));
        return out;
    }

    @Test
    @DisplayName("documents are split into the same passages")
    void chunks() {
        for (JsonNode c : NODE.get("chunks")) {
            List<String> want = new ArrayList<>();
            c.get("chunks").forEach(x -> want.add(x.get("heading").asString() + "|" + x.get("text").asString()));
            assertThat(Search.chunk(c.get("text").asString()).stream().map(x -> x.heading() + "|" + x.text()).toList()).isEqualTo(want);
        }
    }

    @Test
    @DisplayName("questions are split into the same words")
    void words() {
        for (JsonNode w : NODE.get("words")) assertThat(Search.words(w.get("q").asString())).as(w.get("q").asString()).isEqualTo(strings(w.get("words")));
    }

    @Test
    @DisplayName("passages are ranked in the same order with the same scores")
    void rank() {
        for (JsonNode r : NODE.get("rank")) {
            String q = r.get("q").asString();
            List<Search.Ranked> got = Search.rank(q, PASSAGES, 5);
            assertThat(got).as(q).hasSize(r.get("top").size());
            for (int i = 0; i < got.size(); i++) {
                JsonNode want = r.get("top").get(i);
                assertThat(got.get(i).text()).as(q).isEqualTo(want.get("text").asString());
                assertThat(got.get(i).score()).as(q).isEqualTo(want.get("score").asDouble());
                assertThat(got.get(i).coverage()).as(q).isEqualTo(want.get("coverage").asDouble());
                assertThat(got.get(i).matches()).as(q).isEqualTo(want.get("matches").asInt());
            }
        }
    }

    @Test
    @DisplayName("the same sentences are quoted")
    void bestSentences() {
        for (JsonNode b : NODE.get("best"))
            assertThat(Search.bestSentences(b.get("q").asString(), b.get("text").asString())).as(b.get("q").asString()).isEqualTo(b.get("out").asString());
    }

    @Test
    @DisplayName("search answers match the Node app's answers")
    void answers() {
        for (JsonNode a : NODE.get("answers")) {
            String q = a.get("q").asString();
            Search.Answer got = Search.searchAnswer(q, PASSAGES);
            JsonNode want = a.get("out");
            assertThat(got.answered()).as(q).isEqualTo(want.get("answered").asBoolean());
            assertThat(got.answer()).as(q).isEqualTo(want.get("answer").asString());
            assertThat(got.sources().size()).as(q).isEqualTo(want.get("sources").size());
            for (int i = 0; i < got.sources().size(); i++) {
                assertThat(got.sources().get(i).title()).isEqualTo(want.get("sources").get(i).get("title").asString());
                assertThat(got.sources().get(i).quote()).isEqualTo(want.get("sources").get(i).get("quote").asString());
            }
        }
    }

    @Test
    @DisplayName("drafts written without AI match the Node app's drafts")
    void drafts() {
        String signature = NODE.get("signature").asString();
        for (JsonNode d : NODE.get("drafts")) {
            Drafts.Draft got = Drafts.plain(d.get("name").asString(), d.get("message").asString(), PASSAGES, signature);
            assertThat(got.draft()).isEqualTo(d.get("out").get("draft").asString());
            assertThat(got.note()).isEqualTo(d.get("out").get("note").asString());
        }
    }
}
