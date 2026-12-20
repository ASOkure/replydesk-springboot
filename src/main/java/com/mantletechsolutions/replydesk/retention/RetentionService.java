package com.mantletechsolutions.replydesk.retention;

import org.springframework.stereotype.Service;

/** Deletes what the privacy notice says we don't keep. Phase 2 ports src/retention.js. */
@Service
public class RetentionService {
    public static final int QUESTIONS_DAYS = 365;
    public static final int UNPAID_TRIAL_DAYS = 90;

    public Purged purge() {
        throw new UnsupportedOperationException("Not built yet (phase 2)");
    }

    public record Purged(int questions, int accounts) {}
}
