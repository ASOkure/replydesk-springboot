package com.mantletechsolutions.replydesk.auth;

import com.mantletechsolutions.replydesk.business.BusinessRepository;
import com.mantletechsolutions.replydesk.shared.ApiException;
import com.mantletechsolutions.replydesk.shared.AppProperties;
import com.mantletechsolutions.replydesk.shared.BusinessId;
import com.mantletechsolutions.replydesk.shared.Tokens;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** The "rd" login cookie: a random token whose SHA-256 is in the sessions table, valid 14 days. */
@Configuration
public class Sessions implements WebMvcConfigurer, HandlerMethodArgumentResolver {
    static final String COOKIE = "rd";
    static final Duration LIFE = Duration.ofDays(14);
    private static final Pattern TOKEN = Pattern.compile("[\\w-]+");

    private final AuthRepository auth;
    private final BusinessRepository businesses;
    private final boolean secure;

    public Sessions(AuthRepository auth, BusinessRepository businesses, AppProperties props) {
        this.auth = auth;
        this.businesses = businesses;
        this.secure = props.baseUrl().startsWith("https");
    }

    /** Starts a session and sets its cookie. */
    public void start(HttpServletResponse res, long userId) {
        String t = Tokens.token(32);
        auth.createSession(Tokens.sha(t), userId, Instant.now().plus(LIFE));
        res.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from(COOKIE, t).httpOnly(true).sameSite("Lax").secure(secure)
                .maxAge(LIFE).path("/").build().toString());
    }

    public void end(HttpServletResponse res, Owner owner) {
        auth.deleteSession(owner.tokenHash());
        res.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from(COOKIE, "").httpOnly(true).sameSite("Lax").secure(secure)
                .maxAge(0).path("/").build().toString());
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) { resolvers.add(this); }

    @Override
    public boolean supportsParameter(MethodParameter p) { return p.getParameterType() == Owner.class; }

    /** Any controller method with an Owner parameter needs a logged-in owner, or answers 401. */
    @Override
    public Owner resolveArgument(MethodParameter p, ModelAndViewContainer mav, NativeWebRequest web, WebDataBinderFactory f) {
        HttpServletRequest req = web.getNativeRequest(HttpServletRequest.class);
        String token = null;
        if (req != null && req.getCookies() != null)
            for (Cookie c : req.getCookies()) if (c.getName().equals(COOKIE) && TOKEN.matcher(c.getValue()).matches()) token = c.getValue();
        if (token == null) throw new ApiException(401, "Please log in");
        var u = auth.sessionUser(Tokens.sha(token)).orElseThrow(() -> new ApiException(401, "Please log in"));
        return new Owner(u.userId(), u.email(), u.tokenHash(), businesses.get(new BusinessId(u.businessId())));
    }
}
