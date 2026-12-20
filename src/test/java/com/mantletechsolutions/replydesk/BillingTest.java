package com.mantletechsolutions.replydesk;

import static org.assertj.core.api.Assertions.assertThat;

import com.mantletechsolutions.replydesk.support.ApiTest;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** Rule 8: check the signature, apply each event once, never let an old subscription downgrade a one-off buyer. */
class BillingTest extends ApiTest {

    private Res hook(Map<String, Object> event) { return hook(event, "wh"); }

    private Res hook(Map<String, Object> event, String secret) {
        String raw = JSON.writeValueAsString(event);
        long ts = System.currentTimeMillis() / 1000;
        return call("/stripe/webhook", raw, Opts.none().headers(Map.of("stripe-signature", "t=" + ts + ",v1=" + hmac(secret, ts + "." + raw))));
    }

    static String hmac(String secret, String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static Map<String, Object> paid(String id, String plan, String sub) {
        var object = new java.util.HashMap<String, Object>(Map.of("client_reference_id", "1", "metadata", Map.of("plan", plan),
                "payment_status", "paid", "customer", "cus"));
        if (sub != null) object.put("subscription", sub);
        return Map.of("id", id, "type", "checkout.session.completed", "data", Map.of("object", object));
    }

    private static Map<String, Object> subscription(String id, String type, Map<String, Object> object) {
        return Map.of("id", id, "type", type, "data", Map.of("object", object));
    }

    @Test
    @DisplayName("payments: signature checked, each event once, both plans, cancellation")
    void payments() {
        Owner o = owner("a@x.com");
        java.util.function.Supplier<String> plan = () -> o.call("/api/me").json().get("plan").asString();

        assertThat(hook(paid("e0", "monthly", "sub"), "wrong").status()).isEqualTo(400);
        assertThat(plan.get()).isEqualTo("trial");
        hook(paid("e1", "monthly", "sub"));
        assertThat(plan.get()).isEqualTo("monthly");
        hook(subscription("e2", "customer.subscription.deleted", Map.of("id", "sub")));
        assertThat(plan.get()).isEqualTo("none");
        hook(paid("e1", "monthly", "sub")); // the same event again changes nothing
        assertThat(plan.get()).isEqualTo("none");
        hook(paid("e3", "oneoff", null));
        assertThat(plan.get()).isEqualTo("oneoff");
        hook(subscription("e4", "customer.subscription.deleted", Map.of("id", "sub")));
        assertThat(plan.get()).isEqualTo("oneoff");
    }

    @Test
    @DisplayName("a monthly customer who cancels keeps access until the paid period ends")
    void cancelAtPeriodEnd() {
        Owner o = owner("a@x.com");
        java.util.function.Supplier<JsonNode> me = () -> o.call("/api/me").json();
        hook(paid("e1", "monthly", "sub"));
        hook(subscription("e2", "customer.subscription.updated", Map.of("id", "sub", "status", "active", "cancel_at_period_end", true)));
        assertThat(me.get().get("plan").asString()).isEqualTo("monthly");
        assertThat(me.get().get("active").asBoolean()).isTrue();
        hook(subscription("e3", "customer.subscription.deleted", Map.of("id", "sub", "status", "canceled")));
        assertThat(me.get().get("plan").asString()).isEqualTo("none");
    }
}
