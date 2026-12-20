package com.mantletechsolutions.replydesk.business;

import com.mantletechsolutions.replydesk.shared.BusinessId;
import java.time.Instant;
import java.util.Map;

public record Business(long id, String publicKey, String name, String replyEmail, String signature, int followupDays,
                       String aiKeyEnc, String plan, Instant trialEnds, String stripeCustomer, String stripeSubscription) {

    /** Questions a month per plan. */
    public static final Map<String, Integer> LIMITS = Map.of("trial", 200, "monthly", 2000, "oneoff", 2000, "none", 0);

    public BusinessId bid() { return new BusinessId(id); }

    /** Rule 7: answers run on a paid plan or a trial that has not ended. */
    public boolean active() {
        return plan.equals("monthly") || plan.equals("oneoff") || (plan.equals("trial") && trialEnds.isAfter(Instant.now()));
    }

    public int limit() { return LIMITS.getOrDefault(plan, 0); }

    /** How replies are signed. */
    public String sign() { return signature == null || signature.isEmpty() ? name : signature; }
}
