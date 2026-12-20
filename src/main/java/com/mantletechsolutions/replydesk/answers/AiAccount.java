package com.mantletechsolutions.replydesk.answers;

/** Our own AI key and model. Rule 9: monthly and trial use this key; one-off buyers never do. */
public interface AiAccount {
    /** Our key, or null when AI is off. */
    String platformKey();

    String model();
}
