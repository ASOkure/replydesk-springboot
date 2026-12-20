package com.mantletechsolutions.replydesk.billing;

import com.mantletechsolutions.replydesk.shared.Db;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Plan changes from Stripe events. Each event id is recorded, so a repeated event changes nothing. */
@Repository
public class BillingRepository {
    private final JdbcClient db;

    public BillingRepository(JdbcClient db) { this.db = db; }

    /** True the first time this event id is seen. */
    public boolean firstTime(String eventId) {
        return db.sql("INSERT INTO stripe_events(id, created) VALUES (?, ?) ON CONFLICT DO NOTHING").params(eventId, Db.now()).update() > 0;
    }

    public void paid(long businessId, String plan, String customer, String subscription) {
        db.sql("UPDATE businesses SET plan = ?, stripe_customer = ?, stripe_subscription = ? WHERE id = ?")
                .params(plan, customer, subscription, businessId).update();
    }

    /** Only the subscription on record may change a plan, so a one-off buyer is never downgraded by an old subscription. */
    public void subscription(String subscriptionId, boolean active) {
        db.sql("UPDATE businesses SET plan = ? WHERE stripe_subscription = ? AND plan IN ('monthly', 'none')")
                .params(active ? "monthly" : "none", subscriptionId).update();
    }
}
