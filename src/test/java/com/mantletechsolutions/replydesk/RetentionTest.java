package com.mantletechsolutions.replydesk;

import static org.assertj.core.api.Assertions.assertThat;

import com.mantletechsolutions.replydesk.retention.RetentionService;
import com.mantletechsolutions.replydesk.support.ApiTest;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** What the privacy notice promises: old data is deleted, paid and recent data stay. */
class RetentionTest extends ApiTest {
    @Autowired RetentionService retention;

    @Test
    @DisplayName("old questions and long-expired unpaid trials are deleted; paid and recent data stay")
    void purge() {
        Owner a = owner("a@x.com");
        owner("b@x.com");
        owner("c@x.com");
        fill(a);
        call("/api/public/" + a.key() + "/ask", Map.of("question", "Can I bring my dog?"));
        call("/api/public/" + a.key() + "/ask", Map.of("question", "Is there parking?"));
        db.sql("UPDATE questions SET created = now() - interval '366 days' WHERE id = 1").update();
        db.sql("UPDATE businesses SET trial_ends = now() - interval '91 days' WHERE reply_email IN ('b@x.com', 'c@x.com')").update();
        db.sql("UPDATE businesses SET plan = 'none', stripe_customer = 'cus' WHERE reply_email = 'c@x.com'").update();

        assertThat(retention.purge()).isEqualTo(new RetentionService.Purged(1, 1));
        assertThat(a.call("/api/questions").json().size()).isEqualTo(1);
        assertThat(a.call("/api/documents").json().size()).isEqualTo(3);
        assertThat(call("/api/login", Map.of("email", "b@x.com", "password", "longenough1")).status()).isEqualTo(401);
        assertThat(call("/api/login", Map.of("email", "c@x.com", "password", "longenough1")).status()).isEqualTo(200);
    }
}
