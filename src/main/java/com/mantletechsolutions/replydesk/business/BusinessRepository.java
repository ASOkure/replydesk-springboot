package com.mantletechsolutions.replydesk.business;

import com.mantletechsolutions.replydesk.shared.BusinessId;
import com.mantletechsolutions.replydesk.shared.Db;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class BusinessRepository {
    private final JdbcClient db;

    public BusinessRepository(JdbcClient db) { this.db = db; }

    static Business map(ResultSet rs, int n) throws SQLException {
        return new Business(rs.getLong("id"), rs.getString("public_key"), rs.getString("name"), rs.getString("reply_email"),
                rs.getString("signature"), rs.getInt("followup_days"), rs.getString("ai_key_enc"), rs.getString("plan"),
                Db.instant(rs, "trial_ends"), rs.getString("stripe_customer"), rs.getString("stripe_subscription"));
    }

    public Business get(BusinessId id) {
        return db.sql("SELECT * FROM businesses WHERE id = ?").param(id.value()).query(BusinessRepository::map).single();
    }

    /** The customer side finds a business only by its public key. */
    public Optional<Business> byPublicKey(String key) {
        return db.sql("SELECT * FROM businesses WHERE public_key = ?").param(key).query(BusinessRepository::map).optional();
    }

    public BusinessId create(String publicKey, String name, String replyEmail, Instant trialEnds) {
        return new BusinessId(db.sql("INSERT INTO businesses(public_key, name, reply_email, trial_ends, created) VALUES (?, ?, ?, ?, ?) RETURNING id")
                .params(publicKey, name, replyEmail, Db.ts(trialEnds), Db.now()).query(Long.class).single());
    }

    public void updateSettings(BusinessId id, String name, String replyEmail, String signature, int followupDays) {
        db.sql("UPDATE businesses SET name = ?, reply_email = ?, signature = ?, followup_days = ? WHERE id = ?")
                .params(name, replyEmail, signature, followupDays, id.value()).update();
    }

    public void setAiKey(BusinessId id, String sealed) {
        db.sql("UPDATE businesses SET ai_key_enc = ? WHERE id = ?").params(sealed, id.value()).update();
    }
}
