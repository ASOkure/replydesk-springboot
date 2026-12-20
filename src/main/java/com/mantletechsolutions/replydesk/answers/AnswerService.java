package com.mantletechsolutions.replydesk.answers;

import com.mantletechsolutions.replydesk.business.Business;
import com.mantletechsolutions.replydesk.search.Drafts;
import com.mantletechsolutions.replydesk.search.Passage;
import com.mantletechsolutions.replydesk.search.Search;
import com.mantletechsolutions.replydesk.shared.AppProperties;
import com.mantletechsolutions.replydesk.shared.Secrets;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * Answers customers' questions and drafts replies. Phase 2 answers from text search only;
 * phase 3 adds the Claude client with the quote check, falling back to this search on any failure (rule 3).
 */
@Service
public class AnswerService {
    private final AiAccount account;
    private final AppProperties props;

    public AnswerService(AiAccount account, AppProperties props) {
        this.account = account;
        this.props = props;
    }

    /** Rule 9: monthly and trial use our key; one-off buyers only their own. Null means AI is off for this business. */
    public String aiKey(Business b) {
        if (b.aiKeyEnc() != null) return Secrets.unseal(b.aiKeyEnc(), props.secret());
        if (b.plan().equals("oneoff")) return null;
        String k = account.platformKey();
        return k == null || k.isBlank() ? null : k;
    }

    public Search.Answer answer(String question, List<Passage> passages, Business b) {
        return Search.searchAnswer(question, passages);
    }

    /** ai is false when the business's answers are paused (rule 7): then the draft comes from search only. */
    public Drafts.Draft draft(String name, String message, List<Passage> passages, Business b, boolean ai) {
        return Drafts.plain(name, message, passages, b.sign());
    }
}
