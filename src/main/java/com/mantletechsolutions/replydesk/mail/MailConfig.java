package com.mantletechsolutions.replydesk.mail;

import com.mantletechsolutions.replydesk.shared.AppProperties;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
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

    /**
     * smtps:// connects with TLS straight away (port 465); smtp:// upgrades with STARTTLS when the server offers it (port 587).
     * Read the way Node's URL parser (and so nodemailer) reads it: the host starts after the LAST "@", so a password
     * that contains a plain "@" still works. Percent-encoded characters are decoded.
     */
    static JavaMailSenderImpl sender(String url) {
        int colon = url.indexOf("://");
        if (colon < 0) throw new IllegalArgumentException("SMTP_URL must start with smtp:// or smtps://");
        String scheme = url.substring(0, colon).toLowerCase(java.util.Locale.ROOT);
        String rest = url.substring(colon + 3);
        int end = rest.length();
        for (char c : new char[] {'/', '?', '#'}) {
            int i = rest.indexOf(c, Math.max(0, rest.lastIndexOf('@')));
            if (i >= 0 && i < end) end = i;
        }
        String authority = rest.substring(0, end);
        int at = authority.lastIndexOf('@');
        String userInfo = at >= 0 ? authority.substring(0, at) : null;
        String hostPort = at >= 0 ? authority.substring(at + 1) : authority;
        String host = hostPort;
        int port = -1;
        int p = hostPort.lastIndexOf(':');
        if (p >= 0 && !hostPort.endsWith("]")) {
            host = hostPort.substring(0, p);
            port = Integer.parseInt(hostPort.substring(p + 1));
        }
        if (host.isEmpty()) throw new IllegalArgumentException("SMTP_URL has no mail server name");
        boolean ssl = scheme.equals("smtps");
        JavaMailSenderImpl s = new JavaMailSenderImpl();
        s.setHost(host);
        s.setPort(port > 0 ? port : ssl ? 465 : 587);
        s.setDefaultEncoding("UTF-8");
        Properties props = s.getJavaMailProperties();
        if (userInfo != null) {
            int c = userInfo.indexOf(':');
            s.setUsername(decode(c >= 0 ? userInfo.substring(0, c) : userInfo));
            if (c >= 0) s.setPassword(decode(userInfo.substring(c + 1)));
            props.put("mail.smtp.auth", "true");
        }
        if (ssl) {
            s.setProtocol("smtps");
            props.put("mail.smtps.auth", String.valueOf(userInfo != null));
            props.put("mail.smtps.ssl.checkserveridentity", "true");
        } else {
            props.put("mail.smtp.starttls.enable", "true");
        }
        for (String proto : new String[] {"smtp", "smtps"}) {
            props.put("mail." + proto + ".connectiontimeout", "20000");
            props.put("mail." + proto + ".timeout", "20000");
            props.put("mail." + proto + ".writetimeout", "20000");
        }
        return s;
    }

    /** Decodes %XX like decodeURIComponent; a "+" stays a "+". */
    private static String decode(String s) {
        return URLDecoder.decode(s.replace("+", "%2B"), StandardCharsets.UTF_8);
    }
}
