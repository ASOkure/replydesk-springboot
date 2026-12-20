package com.mantletechsolutions.replydesk.billing;

import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

/** Rule 8: applies each Stripe event once, in one transaction with the record that it was seen. */
@Service
public class BillingService {
    private static final Set<String> LIVE = Set.of("active", "trialing", "past_due");
    private final BillingRepository billing;

    public BillingService(BillingRepository billing) { this.billing = billing; }

    @Transactional
    public void apply(JsonNode ev) {
        String id = text(ev.get("id")), type = text(ev.get("type"));
        JsonNode o = ev.path("data").path("object");
        if (id == null || !billing.firstTime(id)) return;
        if (("checkout.session.completed".equals(type) || "checkout.session.async_payment_succeeded".equals(type))
                && !"unpaid".equals(text(o.get("payment_status")))) {
            String plan = text(o.path("metadata").get("plan"));
            long businessId = number(o.get("client_reference_id"));
            if (("monthly".equals(plan) || "oneoff".equals(plan)) && businessId > 0)
                billing.paid(businessId, plan, text(o.get("customer")), text(o.get("subscription")));
        }
        if ("customer.subscription.updated".equals(type) || "customer.subscription.deleted".equals(type)) {
            String sub = text(o.get("id"));
            if (sub != null) billing.subscription(sub, type.endsWith("updated") && LIVE.contains(text(o.get("status"))));
        }
    }

    private static String text(JsonNode v) { return v == null || v.isNull() || v.isMissingNode() ? null : v.isString() ? v.asString() : v.toString(); }

    private static long number(JsonNode v) {
        String s = text(v);
        if (s == null) return 0;
        try {
            double d = Double.parseDouble(s.trim());
            return d == Math.rint(d) ? (long) d : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
