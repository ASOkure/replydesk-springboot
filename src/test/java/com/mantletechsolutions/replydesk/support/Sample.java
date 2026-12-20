package com.mantletechsolutions.replydesk.support;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The made-up letting agency from the Node app's scripts/sample.js, copied to sample.json. */
public final class Sample {
    public record Doc(String title, String body) {}

    public static final String NAME;
    public static final List<Doc> DOCUMENTS;

    static {
        try (InputStream in = Sample.class.getResourceAsStream("/sample.json")) {
            JsonNode root = JsonMapper.builder().build().readTree(in);
            NAME = root.get("name").asString();
            List<Doc> docs = new ArrayList<>();
            for (JsonNode d : root.get("documents")) docs.add(new Doc(d.get("title").asString(), d.get("body").asString()));
            DOCUMENTS = List.copyOf(docs);
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private Sample() {}
}
