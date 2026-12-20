package com.mantletechsolutions.replydesk.billing;

import com.mantletechsolutions.replydesk.auth.Owner;
import com.mantletechsolutions.replydesk.business.Business;
import com.mantletechsolutions.replydesk.shared.ApiException;
import com.mantletechsolutions.replydesk.shared.AppProperties;
import com.mantletechsolutions.replydesk.shared.Inputs;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@RestController
public class BillingController {
    private final StripeClient stripe;
    private final BillingService billing;
    private final AppProperties props;
    private final JsonMapper json = JsonMapper.builder().build();

    public BillingController(StripeClient stripe, BillingService billing, AppProperties props) {
        this.stripe = stripe;
        this.billing = billing;
        this.props = props;
    }

    @PostMapping("/api/billing/checkout")
    public Map<String, String> checkout(Owner owner, @RequestBody(required = false) JsonNode body) throws Exception {
        String plan = Inputs.raw(body, "plan");
        if (!"monthly".equals(plan) && !"oneoff".equals(plan)) throw new ApiException(400, "Choose a plan");
        if (!stripe.enabled()) throw new ApiException(409, "Payments are not set up yet");
        Business b = owner.business();
        if (b.plan().equals("monthly")) throw new ApiException(409, "You already have a monthly plan. Cancel it first under Manage billing.");
        if (b.plan().equals("oneoff")) throw new ApiException(409, "You already own the one-off plan");
        return Map.of("url", stripe.checkout(b, plan, owner.email()));
    }

    @PostMapping("/api/billing/portal")
    public Map<String, String> portal(Owner owner) throws Exception {
        if (!stripe.enabled() || owner.business().stripeCustomer() == null) throw new ApiException(409, "No billing account yet");
        return Map.of("url", stripe.portal(owner.business()));
    }

    /** Stripe calls this. The signature is checked on the exact bytes received, before anything is read. */
    @PostMapping("/stripe/webhook")
    public Map<String, Boolean> webhook(@RequestBody(required = false) byte[] body, @RequestHeader(value = "stripe-signature", required = false) String sig) {
        String raw = body == null ? "" : new String(body, StandardCharsets.UTF_8);
        if (body != null && body.length > 1024 * 1024) throw new ApiException(413, "That file is too big");
        String secret = props.stripe() == null ? null : props.stripe().webhookSecret();
        if (!StripeSignature.verify(raw, sig, secret, System.currentTimeMillis())) throw new ApiException(400, "Bad signature");
        billing.apply(json.readTree(raw));
        return Map.of("ok", true);
    }
}
