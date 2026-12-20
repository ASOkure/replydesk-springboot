package com.mantletechsolutions.replydesk.answers;

/**
 * Sends one request to the Claude Messages API. Kept behind an interface so tests can play
 * the AI service (good answers, invented quotes, outages) without the network.
 */
public interface ClaudeTransport {
    Response post(String apiKey, String jsonBody) throws Exception;

    record Response(int status, String body) {}
}
