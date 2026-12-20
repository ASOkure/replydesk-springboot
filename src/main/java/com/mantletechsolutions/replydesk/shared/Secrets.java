package com.mantletechsolutions.replydesk.shared;

/**
 * Seals owners' own AI keys with AES-256-GCM, the key being SHA-256 of "replydesk:" + APP_SECRET.
 * Stored as base64 of IV (12) + tag (16) + ciphertext, the same as the Node app, so saved keys keep working. Phase 2.
 */
public final class Secrets {
    private Secrets() {}

    public static String seal(String text, String secret) {
        throw new UnsupportedOperationException("Not built yet (phase 2)");
    }

    public static String unseal(String box, String secret) {
        throw new UnsupportedOperationException("Not built yet (phase 2)");
    }
}
