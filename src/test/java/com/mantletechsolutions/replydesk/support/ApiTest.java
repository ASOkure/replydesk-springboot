package com.mantletechsolutions.replydesk.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import com.mantletechsolutions.replydesk.shared.RateLimiter;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Base for HTTP-level tests: a real server on a random port, a real PostgreSQL, fake AI and email.
 * Mirrors the world() helper in the Node app's test/app.test.js.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"replydesk.base-url=http://x", "replydesk.secret=s", "replydesk.auth-limit=100",
                "replydesk.stripe.webhook-secret=wh"})
@Import({TestcontainersConfig.class, Fakes.class})
public abstract class ApiTest {
    protected static final JsonMapper JSON = JsonMapper.builder().build();
    protected static final long DAY = 86_400_000L;
    private static final HttpClient HTTP = HttpClient.newHttpClient();

    @LocalServerPort int port;
    @Autowired protected JdbcClient db;
    @Autowired protected Fakes.FakeAi ai;
    @Autowired protected Fakes.FakeMailer mailer;
    @Autowired RateLimiter limits;

    @BeforeEach
    void freshWorld() {
        db.sql("TRUNCATE businesses, users, sessions, documents, passages, questions, enquiries, messages, stripe_events, resets RESTART IDENTITY CASCADE").update();
        ai.reset();
        mailer.reset();
        limits.forgetAll();
    }

    /** Empties the database again, for tests that need two worlds one after the other. */
    protected void newWorld() { freshWorld(); }

    public record Res(int status, String cookie, JsonNode json) {}

    public record Opts(String cookie, String method, Map<String, String> headers) {
        public static Opts none() { return new Opts(null, null, Map.of()); }
        public static Opts cookie(String c) { return new Opts(c, null, Map.of()); }
        public Opts method(String m) { return new Opts(cookie, m, headers); }
        public Opts headers(Map<String, String> h) { return new Opts(cookie, method, h); }
    }

    protected Res call(String path) { return call(path, null, Opts.none()); }
    protected Res call(String path, Object body) { return call(path, body, Opts.none()); }

    protected Res call(String path, Object body, Opts o) { return callAsync(path, body, o).join(); }

    protected CompletableFuture<Res> callAsync(String path, Object body, Opts o) {
        String method = o.method() != null ? o.method() : body != null ? "POST" : "GET";
        String raw = body == null ? null : body instanceof String s ? s : JSON.writeValueAsString(body);
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .method(method, raw == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(raw));
        if (body != null || o.method() != null) b.header("content-type", "application/json");
        if (o.cookie() != null) b.header("cookie", o.cookie());
        o.headers().forEach(b::setHeader);
        return HTTP.sendAsync(b.build(), HttpResponse.BodyHandlers.ofString()).thenApply(r -> {
            String cookie = r.headers().firstValue("set-cookie").map(c -> c.split(";")[0]).orElse(null);
            JsonNode json;
            try { json = r.body().isEmpty() ? null : JSON.readTree(r.body()); } catch (RuntimeException e) { json = null; }
            return new Res(r.statusCode(), cookie, json);
        });
    }

    /** A signed-up owner of the sample letting agency. */
    public final class Owner {
        public final String cookie;
        public final JsonNode me;

        Owner(String cookie, JsonNode me) { this.cookie = cookie; this.me = me; }

        public String key() { return me.get("key").asString(); }
        public Res call(String path) { return ApiTest.this.call(path, null, Opts.cookie(cookie)); }
        public Res call(String path, Object body) { return ApiTest.this.call(path, body, Opts.cookie(cookie)); }
        public Res call(String path, Object body, String method) { return ApiTest.this.call(path, body, Opts.cookie(cookie).method(method)); }
        public CompletableFuture<Res> callAsync(String path, Object body) { return ApiTest.this.callAsync(path, body, Opts.cookie(cookie)); }
    }

    protected Owner owner(String email) {
        Res r = call("/api/signup", Map.of("email", email, "password", "longenough1", "business", Sample.NAME));
        assertThat(r.status()).as("signup").isEqualTo(201);
        Res me = call("/api/me", null, Opts.cookie(r.cookie()));
        assertThat(me.status()).as("me").isEqualTo(200);
        return new Owner(r.cookie(), me.json());
    }

    protected void fill(Owner o) {
        for (Sample.Doc d : Sample.DOCUMENTS)
            assertThat(o.call("/api/documents", Map.of("title", d.title(), "body", d.body())).status()).isEqualTo(201);
    }

    protected JsonNode enquire(Owner o) { return enquire(o, "Can I view the flat on Saturday? Also, do you allow dogs?"); }

    /** Sends a customer enquiry and waits for its draft, which is written in the background. */
    protected JsonNode enquire(Owner o, String message) {
        Res r = call("/api/public/" + o.key() + "/enquiry", Map.of("name", "Tom Reyes", "email", "tom@example.com", "message", message));
        assertThat(r.status()).as("enquiry").isEqualTo(201);
        for (int i = 0; i < 100; i++) {
            JsonNode list = o.call("/api/enquiries").json();
            if (list != null && list.isArray() && !list.isEmpty() && !list.get(0).path("draft").asString("").isEmpty()) return list.get(0);
            sleep(20);
        }
        throw new AssertionError("no draft");
    }

    /** What the AI service says: a Messages API reply whose text is this object as JSON. */
    protected static Fakes.AiHandler aiSays(Map<String, Object> out) {
        return (k, b) -> new com.mantletechsolutions.replydesk.answers.ClaudeTransport.Response(200,
                JSON.writeValueAsString(Map.of("content", java.util.List.of(Map.of("type", "text", "text", JSON.writeValueAsString(out))))));
    }

    protected static void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new UncheckedIOException(new IOException(e)); }
    }
}
