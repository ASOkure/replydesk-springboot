package com.mantletechsolutions.replydesk.mail;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Email is off until phase 3 adds SMTP: owners copy replies and mark them as sent by hand. */
@Configuration
public class MailConfig {
    @Bean
    Mailer mailer() {
        return new Mailer() {
            @Override public boolean enabled() { return false; }
            @Override public void send(Mail mail) { throw new IllegalStateException("Email is not set up"); }
        };
    }
}
