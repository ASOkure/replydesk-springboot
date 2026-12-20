package com.mantletechsolutions.replydesk.pages;

import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** The pages and the widget script, at the same addresses as the Node app. Other files come from /static. */
@RestController
public class PagesController {
    private static final MediaType HTML = MediaType.parseMediaType("text/html;charset=UTF-8");
    private static final MediaType JS = MediaType.parseMediaType("text/javascript;charset=UTF-8");

    private static ResponseEntity<Resource> file(String name, MediaType type) {
        return ResponseEntity.ok().contentType(type).body(new ClassPathResource("static/" + name));
    }

    @GetMapping("/")
    public ResponseEntity<Void> home() { return ResponseEntity.status(302).header("Location", "/app").build(); }

    @GetMapping("/app")
    public ResponseEntity<Resource> app() { return file("app.html", HTML); }

    /** The customer chat page, which may be shown in a frame on the business's own site. */
    @GetMapping("/chat/{key}")
    public ResponseEntity<Resource> chat(@PathVariable String key) { return file("chat.html", HTML); }

    /** Loaded by customers' websites, so other sites may fetch it. */
    @GetMapping("/widget.js")
    public ResponseEntity<Resource> widget() {
        return ResponseEntity.ok().contentType(JS).header("Cross-Origin-Resource-Policy", "cross-origin").body(new ClassPathResource("static/widget.js"));
    }
}
