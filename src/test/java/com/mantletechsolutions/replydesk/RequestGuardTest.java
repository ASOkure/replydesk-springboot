package com.mantletechsolutions.replydesk;

import static org.assertj.core.api.Assertions.assertThat;

import com.mantletechsolutions.replydesk.support.ApiTest;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RequestGuardTest extends ApiTest {

    @Test
    @DisplayName("logged-out and non-JSON requests are refused")
    void refused() {
        Owner o = owner("a@x.com");
        assertThat(call("/api/enquiries").status()).isEqualTo(401);
        assertThat(call("/api/settings", "a=b", Opts.cookie(o.cookie).headers(Map.of("content-type", "text/plain"))).status()).isEqualTo(415);
        assertThat(call("/api/login", Map.of("email", "a@x.com", "password", "wrong")).status()).isEqualTo(401);
    }
}
