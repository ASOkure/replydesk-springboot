package com.mantletechsolutions.replydesk.mail;

/** Sends email. When it is not set up, replies can only be marked as sent by hand. */
public interface Mailer {
    boolean enabled();

    void send(Mail mail) throws Exception;

    record Mail(String to, String replyTo, String fromName, String subject, String text) {}
}
