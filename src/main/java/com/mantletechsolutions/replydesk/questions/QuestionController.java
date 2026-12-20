package com.mantletechsolutions.replydesk.questions;

import com.mantletechsolutions.replydesk.auth.Owner;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Customers' questions, so the owner can see what was not answered. */
@RestController
public class QuestionController {
    private final QuestionRepository questions;

    public QuestionController(QuestionRepository questions) { this.questions = questions; }

    @GetMapping("/api/questions")
    public List<Map<String, Object>> list(Owner owner) { return questions.list(owner.bid()); }
}
