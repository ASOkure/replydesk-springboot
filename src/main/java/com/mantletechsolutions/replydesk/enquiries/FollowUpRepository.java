package com.mantletechsolutions.replydesk.enquiries;

import com.mantletechsolutions.replydesk.shared.BusinessId;
import com.mantletechsolutions.replydesk.shared.Db;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** The follow-up job looks across all businesses, so it lives apart from the owner-scoped repository. */
@Repository
public class FollowUpRepository {
    private final JdbcClient db;

    public FollowUpRepository(JdbcClient db) { this.db = db; }

    public record Due(long id, BusinessId business, String name) {}

    public List<Due> due() {
        return db.sql("SELECT id, business_id, name FROM enquiries WHERE status = 'waiting' AND followup_at <= ?").param(Db.now())
                .query((rs, n) -> new Due(rs.getLong(1), new BusinessId(rs.getLong(2)), rs.getString(3))).list();
    }

    /** Turns a sent reply that is still open into a follow-up draft. It still waits for the owner. */
    public boolean toFollowUp(long id, String draft) {
        return db.sql("UPDATE enquiries SET status = 'followup', draft = ?, draft_note = 'No reply so far. Edit or close it.' WHERE id = ? AND status = 'waiting'")
                .params(draft, id).update() > 0;
    }
}
