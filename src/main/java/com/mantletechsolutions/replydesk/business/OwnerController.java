package com.mantletechsolutions.replydesk.business;

import com.mantletechsolutions.replydesk.answers.AnswerService;
import com.mantletechsolutions.replydesk.auth.Owner;
import com.mantletechsolutions.replydesk.mail.Mailer;
import com.mantletechsolutions.replydesk.questions.QuestionRepository;
import com.mantletechsolutions.replydesk.shared.ApiException;
import com.mantletechsolutions.replydesk.shared.AppProperties;
import com.mantletechsolutions.replydesk.shared.Inputs;
import com.mantletechsolutions.replydesk.shared.Secrets;
import com.mantletechsolutions.replydesk.search.JsText;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

/** The owner's account and settings. */
@RestController
public class OwnerController {
    private final BusinessRepository businesses;
    private final QuestionRepository questions;
    private final AnswerService answers;
    private final Mailer mailer;
    private final AppProperties props;

    public OwnerController(BusinessRepository businesses, QuestionRepository questions, AnswerService answers, Mailer mailer, AppProperties props) {
        this.businesses = businesses;
        this.questions = questions;
        this.answers = answers;
        this.mailer = mailer;
        this.props = props;
    }

    @GetMapping("/api/me")
    public Map<String, Object> me(Owner owner) {
        Business b = owner.business();
        String stripeKey = props.stripe() == null ? null : props.stripe().secretKey();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("email", owner.email());
        m.put("name", b.name());
        m.put("key", b.publicKey());
        m.put("replyEmail", b.replyEmail());
        m.put("signature", b.signature());
        m.put("followupDays", b.followupDays());
        m.put("hasAiKey", b.aiKeyEnc() != null);
        m.put("aiOn", answers.aiKey(b) != null);
        m.put("plan", b.plan());
        m.put("active", b.active());
        m.put("trialEnds", b.trialEnds().toEpochMilli());
        m.put("canEmail", mailer.enabled());
        m.put("canPay", stripeKey != null && !stripeKey.isBlank());
        m.put("hasCustomer", b.stripeCustomer() != null);
        m.put("used", questions.lastMonth(b.bid()));
        m.put("limit", b.limit());
        m.put("baseUrl", props.baseUrl());
        return m;
    }

    @PostMapping("/api/settings")
    public Map<String, Boolean> settings(Owner owner, @RequestBody(required = false) JsonNode body) {
        double days = Inputs.number(body, "followupDays");
        if (Double.isNaN(days) || days != Math.rint(days) || days < 1 || days > 30) throw new ApiException(400, "Follow-up must be 1 to 30 days");
        String name = Inputs.oneLine(Inputs.str(body, "name", "Business name", 100));
        String replyEmail = Inputs.mail(body, "replyEmail");
        String signature = body != null && body.has("signature") && Inputs.truthy(body, "signature")
                ? JsText.prefix(body.get("signature").isString() ? body.get("signature").asString() : body.get("signature").toString(), 500) : "";
        businesses.updateSettings(owner.bid(), name, replyEmail, signature, (int) days);
        if (Inputs.truthy(body, "aiKey")) businesses.setAiKey(owner.bid(), Secrets.seal(Inputs.str(body, "aiKey", "AI key", 300), props.secret()));
        if (Inputs.truthy(body, "removeAiKey")) businesses.setAiKey(owner.bid(), null);
        return Map.of("ok", true);
    }

}
