package com.mantletechsolutions.replydesk.billing;

import com.mantletechsolutions.replydesk.business.Business;
import com.mantletechsolutions.replydesk.shared.AppProperties;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Stripe Checkout and the billing portal, with the same parameters the Node app sends. */
@Component
public class StripeClient {
    private static final String API = "https://api.stripe.com/v1/";
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(20)).build();
    private final JsonMapper json = JsonMapper.builder().build();
    private final AppProperties props;

    public StripeClient(AppProperties props) { this.props = props; }

    public boolean enabled() {
        String k = props.stripe() == null ? null : props.stripe().secretKey();
        return k != null && !k.isBlank();
    }

    private JsonNode post(String path, Map<String, String> params) throws Exception {
        String body = params.entrySet().stream()
                .map(e -> URLEncoder.encode(e.getKey(), StandardCharsets.UTF_8) + "=" + URLEncoder.encode(e.getValue(), StandardCharsets.UTF_8))
                .collect(Collectors.joining("&"));
        HttpResponse<String> r = http.send(HttpRequest.newBuilder(URI.create(API + path)).timeout(Duration.ofSeconds(20))
                .header("Authorization", "Bearer " + props.stripe().secretKey())
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
        JsonNode j = json.readTree(r.body());
        if (r.statusCode() / 100 != 2) throw new IllegalStateException(j.path("error").path("message").asString("Stripe error"));
        return j;
    }

    /** A Checkout page for the monthly plan (subscription) or the one-off plan (payment). */
    public String checkout(Business b, String plan, String email) throws Exception {
        Map<String, String> p = new LinkedHashMap<>();
        p.put("mode", plan.equals("monthly") ? "subscription" : "payment");
        p.put("line_items[0][price]", plan.equals("monthly") ? props.stripe().priceMonthly() : props.stripe().priceOneoff());
        p.put("line_items[0][quantity]", "1");
        p.put("client_reference_id", String.valueOf(b.id()));
        p.put("metadata[plan]", plan);
        p.put("success_url", props.baseUrl() + "/app#billing");
        p.put("cancel_url", props.baseUrl() + "/app#billing");
        if (b.stripeCustomer() != null) p.put("customer", b.stripeCustomer());
        else {
            p.put("customer_email", email);
            if (plan.equals("oneoff")) p.put("customer_creation", "always");
        }
        return post("checkout/sessions", p).path("url").asString();
    }

    /** Stripe's page where an owner changes card, sees invoices or cancels. */
    public String portal(Business b) throws Exception {
        return post("billing_portal/sessions", Map.of("customer", b.stripeCustomer(), "return_url", props.baseUrl() + "/app#billing"))
                .path("url").asString();
    }
}
