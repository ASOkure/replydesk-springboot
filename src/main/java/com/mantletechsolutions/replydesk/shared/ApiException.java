package com.mantletechsolutions.replydesk.shared;

/** An error whose message is safe to show the user, sent back as {"error": message} with this status. */
public class ApiException extends RuntimeException {
    private final int status;

    public ApiException(int status, String message) {
        super(message, null, false, false);
        this.status = status;
    }

    public int status() { return status; }

    public static ApiException notFound() { return new ApiException(404, "Not found"); }
}
