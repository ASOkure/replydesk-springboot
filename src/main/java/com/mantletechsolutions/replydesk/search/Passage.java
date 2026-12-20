package com.mantletechsolutions.replydesk.search;

/** A piece of a document: the document's title, the heading it sits under, and its text. */
public record Passage(String title, String heading, String text) {}
