package com.mantletechsolutions.replydesk.retention;

import com.mantletechsolutions.replydesk.shared.Db;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/** Deletes what the privacy notice says we don't keep. Runs at start-up and then hourly. */
@Service
public class RetentionService {
    private static final Logger log = LoggerFactory.getLogger(RetentionService.class);
    public static final int QUESTIONS_DAYS = 365;
    public static final int UNPAID_TRIAL_DAYS = 90;

    private final JdbcClient db;

    public RetentionService(JdbcClient db) { this.db = db; }

    public Purged purge() {
        int q = db.sql("DELETE FROM questions WHERE created < ?").param(Db.daysAgo(QUESTIONS_DAYS)).update();
        // a trial that ended long ago and was never paid for: the whole account goes (cascades to users, documents, enquiries)
        int b = db.sql("DELETE FROM businesses WHERE plan = 'trial' AND stripe_customer IS NULL AND trial_ends < ?")
                .param(Db.daysAgo(UNPAID_TRIAL_DAYS)).update();
        db.sql("DELETE FROM sessions WHERE expires < ?").param(Db.now()).update();
        db.sql("DELETE FROM resets WHERE expires < ?").param(Db.now()).update();
        return new Purged(q, b);
    }

    @Scheduled(initialDelay = 5_000, fixedDelay = 3_600_000)
    void hourly() {
        Purged p = purge();
        if (p.questions() > 0 || p.accounts() > 0) log.info("Deleted {} old questions and {} expired trial accounts", p.questions(), p.accounts());
    }

    public record Purged(int questions, int accounts) {}
}
