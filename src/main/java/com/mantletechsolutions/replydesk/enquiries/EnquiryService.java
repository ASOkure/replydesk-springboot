package com.mantletechsolutions.replydesk.enquiries;

import com.mantletechsolutions.replydesk.answers.AnswerService;
import com.mantletechsolutions.replydesk.business.Business;
import com.mantletechsolutions.replydesk.business.BusinessRepository;
import com.mantletechsolutions.replydesk.documents.DocumentRepository;
import com.mantletechsolutions.replydesk.mail.Mailer;
import com.mantletechsolutions.replydesk.search.Drafts;
import com.mantletechsolutions.replydesk.shared.ApiException;
import com.mantletechsolutions.replydesk.shared.AppProperties;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ExecutorService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/** Enquiries from customers, the owner's replies, and follow-ups. Rules 4, 5 and 6 live here. */
@Service
public class EnquiryService {
    private static final Logger log = LoggerFactory.getLogger(EnquiryService.class);

    private final EnquiryRepository enquiries;
    private final FollowUpRepository followUps;
    private final BusinessRepository businesses;
    private final DocumentRepository documents;
    private final AnswerService answers;
    private final Mailer mailer;
    private final ExecutorService background;
    private final AppProperties props;

    public EnquiryService(EnquiryRepository enquiries, FollowUpRepository followUps, BusinessRepository businesses, DocumentRepository documents,
                          AnswerService answers, Mailer mailer, ExecutorService background, AppProperties props) {
        this.enquiries = enquiries;
        this.followUps = followUps;
        this.businesses = businesses;
        this.documents = documents;
        this.answers = answers;
        this.mailer = mailer;
        this.background = background;
        this.props = props;
    }

    /** Rule 4: saved first, so a slow or broken AI service can never lose a customer. The draft is written afterwards. */
    public void receive(Business b, String name, String email, String message) {
        long id = enquiries.insert(b.bid(), name, email, message);
        notice(new Mailer.Mail(b.replyEmail(), email, "ReplyDesk", "New enquiry from " + name,
                message + "\n\nA draft reply is waiting for you: " + props.baseUrl() + "/app"));
        background.submit(() -> {
            try {
                Drafts.Draft d = answers.draft(name, message, documents.passages(b.bid()), b, b.active());
                enquiries.setDraft(b.bid(), id, d.draft(), d.note());
            } catch (Exception e) {
                log.error("draft failed: {}", e.getMessage());
            }
        });
    }

    /** A notice to the owner. Never waited for, and a failure is only logged. */
    private void notice(Mailer.Mail mail) {
        if (!mailer.enabled()) return;
        background.submit(() -> {
            try {
                mailer.send(mail);
            } catch (Exception e) {
                log.error("notice failed: {}", e.getMessage());
            }
        });
    }

    /** Rule 5: a sent reply that stays open becomes a follow-up draft for the owner to approve. Runs every 10 minutes. */
    @Scheduled(fixedDelay = 600_000, initialDelay = 60_000)
    public void followUps() {
        for (FollowUpRepository.Due e : followUps.due()) {
            Business b = businesses.get(e.business());
            if (followUps.toFollowUp(e.id(), Drafts.followUp(e.name(), b.sign())))
                notice(new Mailer.Mail(b.replyEmail(), b.replyEmail(), "ReplyDesk", "Follow-up ready for " + e.name(),
                        "Check it and send, or close it if they already replied: " + props.baseUrl() + "/app"));
        }
    }

    /** Sends the owner's reply, or records that they sent it themselves (manual). At most two follow-ups after the first reply. */
    public void send(Business b, long id, boolean manual, java.util.function.Supplier<String> validBody) {
        EnquiryRepository.Enquiry e = enquiries.find(b.bid(), id).orElseThrow(ApiException::notFound);
        String body = validBody.get();
        if (!e.status().equals("new") && !e.status().equals("followup")) throw new ApiException(409, "This one has already been sent or closed");
        if (!manual && !mailer.enabled()) throw new ApiException(409, "Email is not set up yet. Copy the reply, send it yourself, then mark it as sent.");
        if (!enquiries.claim(b.bid(), id, e.status())) throw new ApiException(409, "Already sent");
        if (!manual) {
            try {
                mailer.send(new Mailer.Mail(e.email(), b.replyEmail(), b.name(), "Your enquiry to " + b.name(), body));
            } catch (Exception err) {
                enquiries.restore(b.bid(), id, e.status(), body);
                log.error("email failed: {}", err.getMessage());
                throw new ApiException(502, "The email did not go out. Your reply is saved, so you can try again.");
            }
        }
        enquiries.addMessage(b.bid(), id, body, manual ? "marked as sent" : "email");
        int n = e.followups() + (e.status().equals("followup") ? 1 : 0);
        enquiries.sent(b.bid(), id, n, n < 2 ? Instant.now().plus(Duration.ofDays(b.followupDays())) : null);
    }
}
