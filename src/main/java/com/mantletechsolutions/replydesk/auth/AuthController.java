package com.mantletechsolutions.replydesk.auth;

import com.mantletechsolutions.replydesk.business.BusinessRepository;
import com.mantletechsolutions.replydesk.mail.Mailer;
import com.mantletechsolutions.replydesk.shared.ApiException;
import com.mantletechsolutions.replydesk.shared.AppProperties;
import com.mantletechsolutions.replydesk.shared.BusinessId;
import com.mantletechsolutions.replydesk.shared.Inputs;
import com.mantletechsolutions.replydesk.shared.RateLimiter;
import com.mantletechsolutions.replydesk.shared.Tokens;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

/** Sign up, log in, log out and password reset. */
@RestController
public class AuthController {
    private static final Logger log = LoggerFactory.getLogger(AuthController.class);
    private static final Map<String, Boolean> OK = Map.of("ok", true);
    private static final String DUMMY = Passwords.hash("x"); // keeps a wrong email as slow as a wrong password

    private final AuthRepository auth;
    private final BusinessRepository businesses;
    private final Sessions sessions;
    private final RateLimiter limits;
    private final Mailer mailer;
    private final ExecutorService background;
    private final AppProperties props;

    public AuthController(AuthRepository auth, BusinessRepository businesses, Sessions sessions, RateLimiter limits, Mailer mailer,
                          ExecutorService background, AppProperties props) {
        this.auth = auth;
        this.businesses = businesses;
        this.sessions = sessions;
        this.limits = limits;
        this.mailer = mailer;
        this.background = background;
        this.props = props;
    }

    @PostMapping("/api/signup")
    @Transactional
    public ResponseEntity<?> signup(@RequestBody(required = false) JsonNode body, HttpServletRequest req, HttpServletResponse res) {
        limits.auth(req);
        String email = Inputs.mail(body, "email"), pw = Inputs.str(body, "password", "Password", 200, 10),
                name = Inputs.oneLine(Inputs.str(body, "business", "Business name", 100));
        if (auth.emailTaken(email)) throw new ApiException(409, "That email already has an account");
        BusinessId b = businesses.create(Tokens.token(12), name, email, Instant.now().plus(Duration.ofDays(14)));
        sessions.start(res, auth.createUser(b, email, Passwords.hash(pw)));
        return ResponseEntity.status(201).body(OK);
    }

    @PostMapping("/api/login")
    public Map<String, Boolean> login(@RequestBody(required = false) JsonNode body, HttpServletRequest req, HttpServletResponse res) {
        limits.auth(req);
        String email = Inputs.raw(body, "email"), pw = Inputs.raw(body, "password");
        var u = auth.userByEmail(email == null ? "" : com.mantletechsolutions.replydesk.search.JsText.trim(email).toLowerCase(Locale.ROOT));
        boolean ok = Passwords.check(pw == null ? "" : pw, u.map(AuthRepository.User::password).orElse(DUMMY));
        if (!ok || u.isEmpty()) throw new ApiException(401, "Wrong email or password");
        sessions.start(res, u.get().id());
        return OK;
    }

    @PostMapping("/api/logout")
    public Map<String, Boolean> logout(Owner owner, HttpServletResponse res) {
        sessions.end(res, owner);
        return OK;
    }

    /** The same answer whether or not the account exists. */
    @PostMapping("/api/password/forgot")
    public Map<String, Boolean> forgot(@RequestBody(required = false) JsonNode body, HttpServletRequest req) {
        limits.auth(req);
        if (!mailer.enabled()) throw new ApiException(409, "Email is not set up yet. Ask us to reset your password.");
        auth.userByEmail(Inputs.mail(body, "email")).ifPresent(u -> {
            String t = Tokens.token(32);
            auth.createReset(Tokens.sha(t), u.id(), Instant.now().plus(Duration.ofHours(1)));
            // not waited for, so a slow mail server cannot reveal which addresses have accounts
            background.submit(() -> {
                try {
                    mailer.send(new Mailer.Mail(u.email(), null, "ReplyDesk", "Reset your ReplyDesk password",
                            "Someone asked to reset the password for this ReplyDesk account.\n\nTo choose a new password, open this link within 1 hour:\n"
                                    + props.baseUrl() + "/app#reset=" + t + "\n\nIf this wasn't you, ignore this email. Your password stays the same."));
                } catch (Exception e) {
                    log.error("reset email failed: {}", e.getMessage());
                }
            });
        });
        return OK;
    }

    /** One use, one hour. Logs out every other session. */
    @PostMapping("/api/password/reset")
    @Transactional
    public Map<String, Boolean> reset(@RequestBody(required = false) JsonNode body, HttpServletRequest req, HttpServletResponse res) {
        limits.auth(req);
        String pw = Inputs.str(body, "password", "Password", 200, 10), token = Inputs.raw(body, "token");
        long userId = auth.useReset(Tokens.sha(token == null ? "" : token))
                .orElseThrow(() -> new ApiException(400, "This reset link has expired or was already used. Please ask for a new one."));
        auth.setPassword(userId, Passwords.hash(pw));
        auth.deleteSessions(userId);
        auth.deleteResets(userId);
        sessions.start(res, userId);
        return OK;
    }
}
