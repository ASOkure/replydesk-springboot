package com.mantletechsolutions.replydesk;

import static org.assertj.core.api.Assertions.assertThat;

import com.mantletechsolutions.replydesk.auth.Passwords;
import com.mantletechsolutions.replydesk.shared.Secrets;
import java.io.InputStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Values made by the Node app's src/secrets.js (see node-fixtures.json), so owners keep their
 * passwords and saved AI keys after the switch. No database needed.
 */
class NodeCompatibilityTest {
    static final JsonNode FIX;

    static {
        try (InputStream in = NodeCompatibilityTest.class.getResourceAsStream("/node-fixtures.json")) {
            FIX = JsonMapper.builder().build().readTree(in);
        } catch (Exception e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    @Test
    @DisplayName("a password hashed by the Node app still logs in")
    void nodePassword() {
        String hash = FIX.get("passwordHash").asString();
        assertThat(Passwords.check(FIX.get("password").asString(), hash)).isTrue();
        assertThat(Passwords.check("wrongpassword", hash)).isFalse();
    }

    @Test
    @DisplayName("an AI key sealed by the Node app still opens")
    void nodeSealedKey() {
        String secret = FIX.get("secret").asString();
        assertThat(Secrets.unseal(FIX.get("sealedAiKey").asString(), secret)).isEqualTo(FIX.get("aiKey").asString());
        assertThat(Secrets.unseal(Secrets.seal("round trip", secret), secret)).isEqualTo("round trip");
    }
}
