package com.mantletechsolutions.replydesk;

import static org.assertj.core.api.Assertions.assertThat;

import com.mantletechsolutions.replydesk.answers.ClaudeTransport;
import com.mantletechsolutions.replydesk.support.ApiTest;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Rule 9: monthly and trial use our AI key; one-off buyers use their own, stored encrypted. */
class AiKeyTest extends ApiTest {

    @Test
    @DisplayName("one-off plan never uses your AI key; their own key is stored encrypted")
    void oneOffUsesOwnKey() {
        AtomicInteger used = new AtomicInteger();
        ai.key = "mine";
        ai.handler = (key, body) -> {
            used.incrementAndGet();
            assertThat(key).isEqualTo("theirs");
            return new ClaudeTransport.Response(500, "{}");
        };
        Owner o = owner("a@x.com");
        db.sql("UPDATE businesses SET plan = 'oneoff'").update();
        fill(o);
        Runnable ask = () -> call("/api/public/" + o.key() + "/ask", Map.of("question", "Is there parking?"));

        ask.run();
        assertThat(used).hasValue(0);
        o.call("/api/settings", Map.of("name", "N", "replyEmail", "a@x.com", "followupDays", 3, "aiKey", "theirs"));
        String stored = db.sql("SELECT ai_key_enc FROM businesses").query(String.class).single();
        assertThat(stored).isNotNull().doesNotContain("theirs");
        ask.run();
        assertThat(used).hasValue(1);
    }
}
