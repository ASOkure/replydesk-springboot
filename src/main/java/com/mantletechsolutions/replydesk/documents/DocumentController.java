package com.mantletechsolutions.replydesk.documents;

import com.mantletechsolutions.replydesk.auth.Owner;
import com.mantletechsolutions.replydesk.search.JsText;
import com.mantletechsolutions.replydesk.shared.ApiException;
import com.mantletechsolutions.replydesk.shared.Inputs;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

/** The owner's documents: what answers and drafts are written from. */
@RestController
public class DocumentController {
    private final DocumentRepository docs;
    private final DocumentService service;

    public DocumentController(DocumentRepository docs, DocumentService service) {
        this.docs = docs;
        this.service = service;
    }

    @GetMapping("/api/documents")
    public List<Map<String, Object>> list(Owner owner) { return docs.list(owner.bid()); }

    @GetMapping("/api/documents/{id}")
    public Map<String, Object> get(Owner owner, @PathVariable String id) {
        return docs.get(owner.bid(), Inputs.id(id)).orElseThrow(ApiException::notFound);
    }

    /** Text, or a PDF sent as base64. With an id it replaces that document. */
    @PostMapping("/api/documents")
    public ResponseEntity<Map<String, Long>> save(Owner owner, @RequestBody(required = false) JsonNode body) {
        String title = Inputs.str(body, "title", "Title", 150);
        String text = Inputs.raw(body, "body");
        if (Inputs.truthy(body, "pdf")) {
            JsonNode pdf = body.get("pdf");
            try {
                text = PdfText.extract(Base64.getMimeDecoder().decode(pdf.isString() ? pdf.asString() : pdf.toString()));
            } catch (Exception e) {
                throw new ApiException(400, "That PDF could not be read");
            }
            if (JsText.trim(text).isEmpty()) throw new ApiException(400, "That PDF has no text in it. It may be a scan.");
        }
        text = Inputs.str(text, "Text", 400_000, 1);
        double raw = Inputs.number(body, "id");
        long id = Double.isNaN(raw) || raw <= 0 ? 0 : (long) raw;
        if (!Double.isNaN(raw) && raw > 0 && raw != Math.rint(raw)) throw ApiException.notFound();
        return ResponseEntity.status(201).body(Map.of("id", service.save(owner.bid(), id, title, text)));
    }

    @DeleteMapping("/api/documents/{id}")
    public Map<String, Boolean> delete(Owner owner, @PathVariable String id) {
        if (!docs.delete(owner.bid(), Inputs.id(id))) throw ApiException.notFound();
        return Map.of("ok", true);
    }
}
