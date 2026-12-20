package com.mantletechsolutions.replydesk.questions;

import com.mantletechsolutions.replydesk.shared.BusinessId;
import com.mantletechsolutions.replydesk.shared.Db;
import com.mantletechsolutions.replydesk.shared.OwnerScoped;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

@Repository
@OwnerScoped
public class QuestionRepository {
    private final JdbcClient db;
    private final JsonMapper json;

    public QuestionRepository(JdbcClient db, JsonMapper json) {
        this.db = db;
        this.json = json;
    }

    /** Questions asked in the last 30 days, for the monthly limit. */
    public int lastMonth(BusinessId b) {
        return db.sql("SELECT count(*) FROM questions WHERE business_id = ? AND created > ?").params(b.value(), Db.daysAgo(30))
                .query(Integer.class).single();
    }

    public void insert(BusinessId b, String question, String answer, boolean answered, Object sources) {
        db.sql("INSERT INTO questions(business_id, question, answer, answered, sources, created) VALUES (?, ?, ?, ?, ?::jsonb, ?)")
                .params(b.value(), question, answer, answered, json.writeValueAsString(sources), Db.now()).update();
    }

    public List<Map<String, Object>> list(BusinessId b) {
        return db.sql("SELECT id, question, answer, answered, sources, created FROM questions WHERE business_id = ? ORDER BY id DESC LIMIT 200")
                .param(b.value()).query((rs, n) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", rs.getLong("id"));
                    m.put("question", rs.getString("question"));
                    m.put("answer", rs.getString("answer"));
                    m.put("answered", rs.getBoolean("answered") ? 1 : 0); // 0 or 1, as the Node app sent it
                    m.put("sources", json.readTree(rs.getString("sources")));
                    m.put("created", Db.millis(rs, "created"));
                    return m;
                }).list();
    }
}
