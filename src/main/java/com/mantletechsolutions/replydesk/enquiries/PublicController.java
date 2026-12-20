package com.mantletechsolutions.replydesk.enquiries;

import com.mantletechsolutions.replydesk.answers.AnswerService;
import com.mantletechsolutions.replydesk.business.Business;
import com.mantletechsolutions.replydesk.business.BusinessRepository;
import com.mantletechsolutions.replydesk.documents.DocumentRepository;
import com.mantletechsolutions.replydesk.questions.QuestionRepository;
import com.mantletechsolutions.replydesk.search.Search;
import com.mantletechsolutions.replydesk.shared.ApiException;
import com.mantletechsolutions.replydesk.shared.Inputs;
import com.mantletechsolutions.replydesk.shared.RateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

/** The customer's side: the chat page and widget call these with the business's public key. */
@RestController
public class PublicController {
    private final BusinessRepository businesses;
    private final DocumentRepository documents;
    private final QuestionRepository questions;
    private final AnswerService answers;
    private final EnquiryService enquiries;
    private final RateLimiter limits;

    public PublicController(BusinessRepository businesses, DocumentRepository documents, QuestionRepository questions, AnswerService answers,
                            EnquiryService enquiries, RateLimiter limits) {
        this.businesses = businesses;
        this.documents = documents;
        this.questions = questions;
        this.answers = answers;
        this.enquiries = enquiries;
        this.limits = limits;
    }

    private Business byKey(String key) { return businesses.byPublicKey(key).orElseThrow(ApiException::notFound); }

    @GetMapping("/api/public/{key}")
    public Map<String, Object> info(@PathVariable String key) {
        Business b = byKey(key);
        return Map.of("name", b.name(), "answers", b.active());
    }

    @PostMapping("/api/public/{key}/ask")
    public Map<String, Object> ask(@PathVariable String key, @RequestBody(required = false) JsonNode body, HttpServletRequest req) {
        limits.ask(req);
        Business b = byKey(key);
        String q = Inputs.str(body, "question", "Question", 500);
        Search.Answer a = b.active() && questions.lastMonth(b.bid()) < b.limit()
                ? answers.answer(q, documents.passages(b.bid()), b) : Search.Answer.NONE;
        questions.insert(b.bid(), q, a.answer(), a.answered(), a.sources());
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("answered", a.answered());
        m.put("answer", a.answer());
        m.put("sources", a.sources());
        return m;
    }

    @PostMapping("/api/public/{key}/enquiry")
    public ResponseEntity<Map<String, Boolean>> enquiry(@PathVariable String key, @RequestBody(required = false) JsonNode body, HttpServletRequest req) {
        limits.enquiry(req);
        Business b = byKey(key);
        String name = Inputs.oneLine(Inputs.str(body, "name", "Name", 100)), email = Inputs.mail(body, "email"),
                message = Inputs.str(body, "message", "Message", 4000);
        enquiries.receive(b, name, email, message);
        return ResponseEntity.status(201).body(Map.of("ok", true));
    }
}
