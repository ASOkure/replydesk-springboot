package com.mantletechsolutions.replydesk.documents;

import com.mantletechsolutions.replydesk.search.Passage;
import com.mantletechsolutions.replydesk.search.Search;
import com.mantletechsolutions.replydesk.shared.BusinessId;
import com.mantletechsolutions.replydesk.shared.Db;
import com.mantletechsolutions.replydesk.shared.OwnerScoped;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@OwnerScoped
public class DocumentRepository {
    private final JdbcClient db;

    public DocumentRepository(JdbcClient db) { this.db = db; }

    public List<Map<String, Object>> list(BusinessId b) {
        return db.sql("SELECT id, title, length(body) AS size, updated FROM documents WHERE business_id = ? ORDER BY title")
                .param(b.value()).query((rs, n) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", rs.getLong("id"));
                    m.put("title", rs.getString("title"));
                    m.put("size", rs.getLong("size"));
                    m.put("updated", Db.millis(rs, "updated"));
                    return m;
                }).list();
    }

    public Optional<Map<String, Object>> get(BusinessId b, long id) {
        return db.sql("SELECT id, title, body FROM documents WHERE id = ? AND business_id = ?").params(id, b.value())
                .query((rs, n) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", rs.getLong("id"));
                    m.put("title", rs.getString("title"));
                    m.put("body", rs.getString("body"));
                    return m;
                }).optional();
    }

    public int count(BusinessId b) {
        return db.sql("SELECT count(*) FROM documents WHERE business_id = ?").param(b.value()).query(Integer.class).single();
    }

    /** Locks the business row, so two uploads at once cannot both pass the 100-document limit. */
    public void lock(BusinessId b) {
        db.sql("SELECT id FROM businesses WHERE id = ? FOR UPDATE").param(b.value()).query(Long.class).list();
    }

    public long insert(BusinessId b, String title, String body) {
        return db.sql("INSERT INTO documents(business_id, title, body, updated) VALUES (?, ?, ?, ?) RETURNING id")
                .params(b.value(), title, body, Db.now()).query(Long.class).single();
    }

    public boolean update(BusinessId b, long id, String title, String body) {
        return db.sql("UPDATE documents SET title = ?, body = ?, updated = ? WHERE id = ? AND business_id = ?")
                .params(title, body, Db.now(), id, b.value()).update() > 0;
    }

    public void replacePassages(BusinessId b, long documentId, List<Search.Chunk> chunks) {
        db.sql("DELETE FROM passages WHERE document_id = ? AND business_id = ?").params(documentId, b.value()).update();
        for (Search.Chunk c : chunks)
            db.sql("INSERT INTO passages(business_id, document_id, heading, text) VALUES (?, ?, ?, ?)")
                    .params(b.value(), documentId, c.heading(), c.text()).update();
    }

    public boolean delete(BusinessId b, long id) {
        return db.sql("DELETE FROM documents WHERE id = ? AND business_id = ?").params(id, b.value()).update() > 0;
    }

    /** Every passage of the business, in the order they were saved. */
    public List<Passage> passages(BusinessId b) {
        return db.sql("SELECT d.title, p.heading, p.text FROM passages p JOIN documents d ON d.id = p.document_id WHERE p.business_id = ? ORDER BY p.id")
                .param(b.value()).query((rs, n) -> new Passage(rs.getString("title"), rs.getString("heading"), rs.getString("text"))).list();
    }
}
