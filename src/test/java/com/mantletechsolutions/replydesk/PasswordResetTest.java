package com.mantletechsolutions.replydesk;

import static org.assertj.core.api.Assertions.assertThat;

import com.mantletechsolutions.replydesk.mail.Mailer;
import com.mantletechsolutions.replydesk.support.ApiTest;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PasswordResetTest extends ApiTest {

    private Res forgot(String email) { return call("/api/password/forgot", Map.of("email", email)); }

    private Res reset(String token, String password) { return call("/api/password/reset", Map.of("token", token, "password", password)); }

    private Res login(String password) { return call("/api/login", Map.of("email", "a@x.com", "password", password)); }

    @Test
    @DisplayName("password reset: same answer for any email, link works once within an hour, logs out old sessions")
    void resetFlow() {
        List<Mailer.Mail> sent = new CopyOnWriteArrayList<>();
        mailer.handler = sent::add;
        Owner o = owner("a@x.com");

        assertThat(forgot("nobody@x.com").json().toString()).isEqualTo("{\"ok\":true}");
        assertThat(forgot("A@x.com").json().toString()).isEqualTo("{\"ok\":true}");
        waitFor(() -> sent.size() >= 1);
        assertThat(sent).hasSize(1);
        assertThat(sent.get(0).to()).isEqualTo("a@x.com");

        Matcher link = Pattern.compile("http://x/app#reset=([\\w-]+)").matcher(sent.get(0).text());
        assertThat(link.find()).isTrue();
        String token = link.group(1);
        assertThat(db.sql("SELECT token_hash FROM resets").query(String.class).single()).doesNotContain(token);

        assertThat(reset(token, "short").status()).isEqualTo(400); // a bad password does not use up the link
        Res ok = reset(token, "brandnewpass1");
        assertThat(ok.status()).isEqualTo(200);
        assertThat(call("/api/me", null, Opts.cookie(o.cookie)).status()).isEqualTo(401);
        assertThat(call("/api/me", null, Opts.cookie(ok.cookie())).status()).isEqualTo(200);
        assertThat(reset(token, "anotherpass12").status()).isEqualTo(400);
        assertThat(login("longenough1").status()).isEqualTo(401);
        assertThat(login("brandnewpass1").status()).isEqualTo(200);

        forgot("a@x.com");
        waitFor(() -> sent.size() >= 2);
        Matcher late = Pattern.compile("#reset=([\\w-]+)").matcher(sent.get(1).text());
        assertThat(late.find()).isTrue();
        db.sql("UPDATE resets SET expires = now() - interval '1 second'").update();
        assertThat(reset(late.group(1), "brandnewpass2").status()).isEqualTo(400);
    }

    @Test
    @DisplayName("password reset is refused when email is not set up")
    void noEmail() {
        owner("a@x.com");
        assertThat(forgot("a@x.com").status()).isEqualTo(409);
    }

    private static void waitFor(java.util.function.BooleanSupplier done) {
        for (int i = 0; i < 100 && !done.getAsBoolean(); i++) sleep(20);
    }
}
