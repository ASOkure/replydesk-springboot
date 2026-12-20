package com.mantletechsolutions.replydesk.shared;

/**
 * The logged-in owner's business. Rule 1: every owner query is limited to one business,
 * so every public method of an {@link OwnerScoped} repository takes one of these.
 * Controllers get it only from the session, never from the request.
 */
public record BusinessId(long value) {}
