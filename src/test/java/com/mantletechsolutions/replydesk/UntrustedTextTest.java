package com.mantletechsolutions.replydesk;

import static org.assertj.core.api.Assertions.assertThat;

import com.mantletechsolutions.replydesk.support.ApiTest;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Rule 10: customer and document text is untrusted, so it comes back as JSON text, and every page carries the CSP header. */
class UntrustedTextTest extends ApiTest {
    static final String CSP = "default-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data:; base-uri 'none'; form-action 'self'";
    @LocalServerPort int serverPort;

    @Test
    @DisplayName("a <script> in a document or an enquiry comes back as plain text")
    void scriptComesBackAsText() {
        Owner o = owner("a@x.com");
        String evil = "<script>alert(1)</script><img src=x onerror=alert(2)>";
        long id = o.call("/api/documents", Map.of("title", evil, "body", "# " + evil + "\n" + evil)).json().get("id").asLong();
        assertThat(o.call("/api/documents/" + id).json().get("title").asString()).isEqualTo(evil);

        call("/api/public/" + o.key() + "/enquiry", Map.of("name", evil, "email", "tom@example.com", "message", evil));
        var e = o.call("/api/enquiries").json().get(0);
        assertThat(e.get("message").asString()).isEqualTo(evil);
    }

    @Test
    @DisplayName("pages and API answers carry the security headers")
    void securityHeaders() throws Exception {
        HttpClient http = HttpClient.newHttpClient();
        for (String path : new String[] {"/app", "/api/me"}) {
            HttpResponse<String> r = http.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + serverPort + path)).build(),
                    HttpResponse.BodyHandlers.ofString());
            assertThat(r.headers().firstValue("content-security-policy")).as(path).hasValue(CSP);
            assertThat(r.headers().firstValue("x-content-type-options")).as(path).hasValue("nosniff");
            assertThat(r.headers().firstValue("x-frame-options")).as(path).hasValue("DENY");
        }
    }
}
