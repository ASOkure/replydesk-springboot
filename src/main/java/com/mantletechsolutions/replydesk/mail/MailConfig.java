package com.mantletechsolutions.replydesk.mail;

import com.mantletechsolutions.replydesk.shared.AppProperties;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;

/**
 * Email over SMTP, set by SMTP_URL and MAIL_FROM exactly as for the Node app, for example
 * smtps://hello%40example.com:password@smtp.ionos.co.uk:465. Without both, email is off and
 * owners copy replies and mark them as sent by hand.
 */
@Configuration
public class MailConfig {
    private static final Logger log = LoggerFactory.getLogger(MailConfig.class);

    @Bean
    Mailer mailer(AppProperties props) {
        String url = props.mail() == null ? null : props.mail().smtpUrl();
        String from = props.mail() == null ? null : props.mail().from();
        if (url == null || url.isBlank() || from == null || from.isBlank()) {
            log.info("Email: off (set SMTP_URL and MAIL_FROM to turn it on)");
            return new Mailer() {
                @Override public boolean enabled() { return false; }
                @Override public void send(Mail mail) { throw new IllegalStateException("Email is not set up"); }
            };
        }
        JavaMailSenderImpl smtp = sender(url);
        log.info("Email: on, through {}", smtp.getHost());
        return new Mailer() {
            @Override public boolean enabled() { return true; }

            @Override
            public void send(Mail m) throws Exception {
                MimeMessage msg = smtp.createMimeMessage();
                MimeMessageHelper h = new MimeMessageHelper(msg, false, "UTF-8");
                h.setFrom(new InternetAddress(from, m.fromName(), "UTF-8"));
                h.setTo(m.to());
                if (m.replyTo() != null) h.setReplyTo(m.replyTo());
                h.setSubject(m.subject());
                h.setText(m.text(), false);
                smtp.send(msg);
            }
        };
    }

    /** smtps:// connects with TLS straight away (port 465); smtp:// upgrades with STARTTLS when the server offers it (port 587). */
    static JavaMailSenderImpl sender(String url) {
        URI u = URI.create(url);
        boolean ssl = "smtps".equalsIgnoreCase(u.getScheme());
        JavaMailSenderImpl s = new JavaMailSenderImpl();
        s.setHost(u.getHost());
        s.setPort(u.getPort() > 0 ? u.getPort() : ssl ? 465 : 587);
        s.setDefaultEncoding("UTF-8");
        Properties p = s.getJavaMailProperties();
        if (u.getRawUserInfo() != null) {
            String[] parts = u.getRawUserInfo().split(":", 2);
            s.setUsername(URLDecoder.decode(parts[0], StandardCharsets.UTF_8));
            if (parts.length > 1) s.setPassword(URLDecoder.decode(parts[1], StandardCharsets.UTF_8));
            p.put("mail.smtp.auth", "true");
        }
        if (ssl) {
            s.setProtocol("smtps");
            p.put("mail.smtps.auth", String.valueOf(u.getRawUserInfo() != null));
            p.put("mail.smtps.ssl.checkserveridentity", "true");
        } else {
            p.put("mail.smtp.starttls.enable", "true");
        }
        for (String proto : new String[] {"smtp", "smtps"}) {
            p.put("mail." + proto + ".connectiontimeout", "20000");
            p.put("mail." + proto + ".timeout", "20000");
            p.put("mail." + proto + ".writetimeout", "20000");
        }
        return s;
    }
}
