package com.mantletechsolutions.replydesk.answers;

/**
 * One request to Claude, returning the reply's text. Kept behind an interface so tests can play
 * the AI service (good answers, invented quotes, outages) without the network.
 * Any failure (error status, timeout, network) is thrown, and the caller falls back to search (rule 3).
 */
public interface ClaudeTransport {
    String complete(String apiKey, String model, String system, String user, long maxTokens) throws Exception;
}
