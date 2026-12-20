package com.mantletechsolutions.replydesk;

import static org.assertj.core.api.Assertions.assertThat;

import com.mantletechsolutions.replydesk.support.ApiTest;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** Rule 1: every owner query is limited to the logged-in user's business; another business's record returns 404. */
class IsolationTest extends ApiTest {

    @Test
    @DisplayName("one business can never see or change another")
    void businessesAreIsolated() {
        Owner a = owner("a@x.com"), b = owner("b@x.com");
        fill(a);
        JsonNode e = enquire(a);
        JsonNode d = a.call("/api/documents").json().get(0);
        long docId = d.get("id").asLong(), enqId = e.get("id").asLong();

        assertThat(b.call("/api/enquiries").json().isEmpty()).isTrue();
        assertThat(b.call("/api/documents").json().isEmpty()).isTrue();

        assertThat(b.call("/api/documents/" + docId).status()).isEqualTo(404);
        assertThat(b.call("/api/documents", Map.of("id", docId, "title", "x", "body", "x")).status()).isEqualTo(404);
        assertThat(b.call("/api/documents/" + docId, null, "DELETE").status()).isEqualTo(404);
        assertThat(b.call("/api/enquiries/" + enqId + "/send", Map.of("body", "x", "manual", true)).status()).isEqualTo(404);
        assertThat(b.call("/api/enquiries/" + enqId + "/close", Map.of()).status()).isEqualTo(404);
        assertThat(b.call("/api/enquiries/" + enqId, null, "DELETE").status()).isEqualTo(404);

        assertThat(call("/api/public/" + b.key() + "/ask", Map.of("question", "Can I bring my dog?")).json().get("answered").asBoolean()).isFalse();
        assertThat(a.call("/api/documents/" + docId).json().get("title").asString()).isEqualTo(d.get("title").asString());
    }
}
