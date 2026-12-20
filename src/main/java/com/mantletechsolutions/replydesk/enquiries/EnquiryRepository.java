package com.mantletechsolutions.replydesk.enquiries;

import com.mantletechsolutions.replydesk.shared.BusinessId;
import com.mantletechsolutions.replydesk.shared.Db;
import com.mantletechsolutions.replydesk.shared.OwnerScoped;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@OwnerScoped
public class EnquiryRepository {
    private final JdbcClient db;

    public EnquiryRepository(JdbcClient db) { this.db = db; }

    public record Enquiry(long id, String name, String email, String status, int followups) {}

    public long insert(BusinessId b, String name, String email, String message) {
        return db.sql("INSERT INTO enquiries(business_id, name, email, message, created) VALUES (?, ?, ?, ?, ?) RETURNING id")
                .params(b.value(), name, email, message, Db.now()).query(Long.class).single();
    }

    /** Fills the draft only while it is still empty and nobody has acted on the enquiry. */
    public void setDraft(BusinessId b, long id, String draft, String note) {
        db.sql("UPDATE enquiries SET draft = ?, draft_note = ? WHERE id = ? AND business_id = ? AND draft = '' AND status = 'new'")
                .params(draft, note, id, b.value()).update();
    }

    public Optional<Enquiry> find(BusinessId b, long id) {
        return db.sql("SELECT id, name, email, status, followups FROM enquiries WHERE id = ? AND business_id = ?").params(id, b.value())
                .query((rs, n) -> new Enquiry(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getInt(5))).optional();
    }

    /** The newest 200, each with the messages sent, in the Node app's JSON shape. */
    public List<Map<String, Object>> list(BusinessId b) {
        List<Map<String, Object>> list = db.sql("SELECT * FROM enquiries WHERE business_id = ? ORDER BY id DESC LIMIT 200").param(b.value())
                .query((rs, n) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", rs.getLong("id"));
                    m.put("business_id", rs.getLong("business_id"));
                    m.put("name", rs.getString("name"));
                    m.put("email", rs.getString("email"));
                    m.put("message", rs.getString("message"));
                    m.put("status", rs.getString("status"));
                    m.put("draft", rs.getString("draft"));
                    m.put("draft_note", rs.getString("draft_note"));
                    m.put("followup_at", Db.millis(rs, "followup_at"));
                    m.put("followups", rs.getInt("followups"));
                    m.put("created", Db.millis(rs, "created"));
                    return m;
                }).list();
        for (Map<String, Object> e : list)
            e.put("messages", db.sql("SELECT body, via, created FROM messages WHERE enquiry_id = ? ORDER BY id").param(e.get("id"))
                    .query((rs, n) -> {
                        Map<String, Object> m = new LinkedHashMap<>();
                        m.put("body", rs.getString("body"));
                        m.put("via", rs.getString("via"));
                        m.put("created", Db.millis(rs, "created"));
                        return m;
                    }).list());
        return list;
    }

    /** Rule 6: claims the send before any email goes, so a double click cannot send twice. */
    public boolean claim(BusinessId b, long id, String fromStatus) {
        return db.sql("UPDATE enquiries SET status = 'waiting', followup_at = NULL WHERE id = ? AND business_id = ? AND status = ?")
                .params(id, b.value(), fromStatus).update() > 0;
    }

    /** The email failed: put the status back and keep what the owner wrote. */
    public void restore(BusinessId b, long id, String status, String draft) {
        db.sql("UPDATE enquiries SET status = ?, draft = ? WHERE id = ? AND business_id = ?").params(status, draft, id, b.value()).update();
    }

    public void addMessage(BusinessId b, long id, String body, String via) {
        db.sql("INSERT INTO messages(enquiry_id, body, via, created) SELECT id, ?, ?, ? FROM enquiries WHERE id = ? AND business_id = ?")
                .params(body, via, Db.now(), id, b.value()).update();
    }

    public void sent(BusinessId b, long id, int followups, Instant followupAt) {
        db.sql("UPDATE enquiries SET draft = '', draft_note = '', followups = ?, followup_at = ? WHERE id = ? AND business_id = ?")
                .params(followups, Db.ts(followupAt), id, b.value()).update();
    }

    public void close(BusinessId b, long id) {
        db.sql("UPDATE enquiries SET status = 'closed', followup_at = NULL WHERE id = ? AND business_id = ?").params(id, b.value()).update();
    }

    public void delete(BusinessId b, long id) {
        db.sql("DELETE FROM enquiries WHERE id = ? AND business_id = ?").params(id, b.value()).update();
    }
}
