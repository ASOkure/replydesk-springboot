package com.mantletechsolutions.replydesk;

import static org.assertj.core.api.Assertions.assertThat;

import com.mantletechsolutions.replydesk.mail.Mailer;
import com.mantletechsolutions.replydesk.support.ApiTest;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** Rules 4, 5, 6 and 7: enquiries are saved first, need approval, send once, and keep failed replies. */
class EnquiriesTest extends ApiTest {

    @Test
    @DisplayName("reply needs approval, sends once, then follows up at most twice")
    void approvalAndFollowUps() {
        List<Mailer.Mail> toCustomer = new CopyOnWriteArrayList<>(), notices = new CopyOnWriteArrayList<>();
        mailer.handler = m -> (m.to().equals("a@x.com") ? notices : toCustomer).add(m);
        Owner o = owner("a@x.com");
        fill(o);
        JsonNode e = enquire(o);
        long id = e.get("id").asLong();
        String draft = e.get("draft").asString();
        assertThat(draft).contains("Monday to Saturday").contains("case by case");
        assertThat(toCustomer).isEmpty();

        // a double click: both requests at once, only one email
        var r1 = o.callAsync("/api/enquiries/" + id + "/send", Map.of("body", draft));
        var r2 = o.callAsync("/api/enquiries/" + id + "/send", Map.of("body", draft));
        CompletableFuture.allOf(r1, r2).join();
        assertThat(List.of(r1.join().status(), r2.join().status())).containsExactlyInAnyOrder(200, 409);
        assertThat(toCustomer).hasSize(1);
        assertThat(toCustomer.get(0).replyTo()).isEqualTo("a@x.com");

        for (int i = 1; i <= 2; i++) {
            db.sql("UPDATE enquiries SET followup_at = now() - interval '1 second'").update();
            JsonNode f = o.call("/api/enquiries").json().get(0);
            assertThat(f.get("status").asString()).isEqualTo("followup");
            assertThat(toCustomer).hasSize(i);
            o.call("/api/enquiries/" + id + "/send", Map.of("body", f.get("draft").asString()));
        }
        assertThat(o.call("/api/enquiries").json().get(0).get("followup_at").isNull()).isTrue();
        assertThat(toCustomer).hasSize(3);
        for (int i = 0; i < 100 && notices.size() < 3; i++) sleep(20); // notices to the owner are sent in the background
        assertThat(notices).hasSize(3);
    }

    @Test
    @DisplayName("a draft never borrows an unrelated sentence")
    void draftDoesNotBorrow() {
        Owner o = owner("a@x.com");
        fill(o);
        assertThat(enquire(o, "Do you take bitcoin?").get("draft").asString()).contains("checking this for you");
    }

    @Test
    @DisplayName("failed email keeps the reply and says so")
    void failedEmailKeepsReply() {
        mailer.handler = m -> { throw new RuntimeException("down"); };
        Owner o = owner("a@x.com");
        long id = enquire(o).get("id").asLong();
        assertThat(o.call("/api/enquiries/" + id + "/send", Map.of("body", "edited")).status()).isEqualTo(502);
        JsonNode x = o.call("/api/enquiries").json().get(0);
        assertThat(x.get("status").asString()).isEqualTo("new");
        assertThat(x.get("draft").asString()).isEqualTo("edited");
        assertThat(x.get("messages").size()).isZero();
    }

    @Test
    @DisplayName("no email set up never claims sent")
    void noEmailNeverClaimsSent() {
        Owner o = owner("a@x.com");
        long id = enquire(o).get("id").asLong();
        assertThat(o.call("/api/enquiries/" + id + "/send", Map.of("body", "x")).status()).isEqualTo(409);
    }

    @Test
    @DisplayName("expired trial pauses answers but still saves enquiries")
    void expiredTrial() {
        Owner o = owner("a@x.com");
        fill(o);
        db.sql("UPDATE businesses SET trial_ends = now() - interval '1 day'").update();
        assertThat(call("/api/public/" + o.key() + "/ask", Map.of("question", "Is there parking?")).json().get("answered").asBoolean()).isFalse();
        assertThat(enquire(o).get("id").asLong()).isPositive();
    }

    @Test
    @DisplayName("the enquiry is saved even when the AI service hangs")
    void savedBeforeAi() {
        ai.key = "k";
        ai.handler = (k, sys, u) -> { Thread.sleep(10_000); return null; };
        Owner o = owner("a@x.com");
        long start = System.currentTimeMillis();
        assertThat(call("/api/public/" + o.key() + "/enquiry",
                Map.of("name", "Tom Reyes", "email", "tom@example.com", "message", "Hello?")).status()).isEqualTo(201);
        assertThat(System.currentTimeMillis() - start).isLessThan(5_000);
        assertThat(o.call("/api/enquiries").json().size()).isEqualTo(1);
    }
}
