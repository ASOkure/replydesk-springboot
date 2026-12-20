package com.mantletechsolutions.replydesk.mail;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** SMTP_URL is read the same way as by the Node app (nodemailer). */
class MailSettingsTest {
    @Test
    @DisplayName("an smtps address with an encoded user name connects with TLS on 465")
    void smtps() {
        var s = MailConfig.sender("smtps://hello%40example.com:p%40ss%3Aword@smtp.ionos.co.uk:465");
        assertThat(s.getHost()).isEqualTo("smtp.ionos.co.uk");
        assertThat(s.getPort()).isEqualTo(465);
        assertThat(s.getProtocol()).isEqualTo("smtps");
        assertThat(s.getUsername()).isEqualTo("hello@example.com");
        assertThat(s.getPassword()).isEqualTo("p@ss:word");
    }

    @Test
    @DisplayName("an smtp address uses STARTTLS on 587")
    void smtp() {
        var s = MailConfig.sender("smtp://u:p@mail.example.com");
        assertThat(s.getPort()).isEqualTo(587);
        assertThat(s.getJavaMailProperties().getProperty("mail.smtp.starttls.enable")).isEqualTo("true");
    }

    @Test
    @DisplayName("a password with a plain @ or + in it still finds the right server, as in Node")
    void plainAtInPassword() {
        var s = MailConfig.sender("smtps://hello@example.com:pa@ss+1@smtp.ionos.co.uk:465");
        assertThat(s.getHost()).isEqualTo("smtp.ionos.co.uk");
        assertThat(s.getPort()).isEqualTo(465);
        assertThat(s.getUsername()).isEqualTo("hello@example.com");
        assertThat(s.getPassword()).isEqualTo("pa@ss+1");
    }
}
