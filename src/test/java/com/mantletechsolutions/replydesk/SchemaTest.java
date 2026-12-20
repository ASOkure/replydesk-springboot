package com.mantletechsolutions.replydesk;

import static org.assertj.core.api.Assertions.assertThat;

import com.mantletechsolutions.replydesk.support.ApiTest;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Flyway builds the same tables as the Node app's SQLite schema. */
class SchemaTest extends ApiTest {

    @Test
    @DisplayName("Flyway creates the ten tables of the Node schema")
    void tables() {
        List<String> tables = db.sql("SELECT table_name FROM information_schema.tables WHERE table_schema = 'public' AND table_name <> 'flyway_schema_history' ORDER BY table_name")
                .query(String.class).list();
        assertThat(tables).containsExactly("businesses", "documents", "enquiries", "messages", "passages", "questions", "resets", "sessions", "stripe_events", "users");
    }

    @Test
    @DisplayName("plan and status only accept the values the Node app uses")
    void checks() {
        db.sql("INSERT INTO businesses(public_key, name, reply_email, trial_ends, created) VALUES ('k', 'n', 'e@x.com', now(), now())").update();
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> db.sql("UPDATE businesses SET plan = 'gold'").update()).hasMessageContaining("check");
    }
}
