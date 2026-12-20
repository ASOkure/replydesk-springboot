package com.mantletechsolutions.replydesk.shared;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Settings from application.yml and the environment. Mirrors the Node app's src/config.js. */
@ConfigurationProperties("replydesk")
public record AppProperties(String baseUrl, String secret, int authLimit, Ai ai, Stripe stripe, Mail mail) {
    public record Ai(String key, String model) {}
    public record Stripe(String secretKey, String webhookSecret, String priceMonthly, String priceOneoff) {}
    public record Mail(String smtpUrl, String from) {}
}
