package com.mantletechsolutions.replydesk;

import static org.assertj.core.api.Assertions.assertThat;

import com.mantletechsolutions.replydesk.support.ApiTest;
import java.io.ByteArrayOutputStream;
import java.util.Base64;
import java.util.Map;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DocumentsTest extends ApiTest {

    private static String pdf(String... pages) throws Exception {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            for (String text : pages) {
                PDPage page = new PDPage();
                doc.addPage(page);
                try (PDPageContentStream s = new PDPageContentStream(doc, page)) {
                    if (!text.isEmpty()) {
                        s.beginText();
                        s.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                        s.newLineAtOffset(72, 700);
                        s.showText(text);
                        s.endText();
                    }
                }
            }
            doc.save(out);
            return Base64.getEncoder().encodeToString(out.toByteArray());
        }
    }

    @Test
    @DisplayName("a PDF is read into text and answers questions")
    void pdfImport() throws Exception {
        Owner o = owner("a@x.com");
        var r = o.call("/api/documents", Map.of("title", "Garden", "pdf", pdf("The garden is shared with the flat upstairs.", "Bins go out on Tuesday.")));
        assertThat(r.status()).isEqualTo(201);
        assertThat(o.call("/api/documents/" + r.json().get("id").asLong()).json().get("body").asString()).contains("garden is shared").contains("Bins go out");
        assertThat(call("/api/public/" + o.key() + "/ask", Map.of("question", "When do bins go out?")).json().get("answered").asBoolean()).isTrue();
    }

    @Test
    @DisplayName("a broken or empty PDF is refused with a clear message")
    void badPdf() throws Exception {
        Owner o = owner("a@x.com");
        assertThat(o.call("/api/documents", Map.of("title", "x", "pdf", "bm90IGEgcGRm")).json().get("error").asString()).isEqualTo("That PDF could not be read");
        assertThat(o.call("/api/documents", Map.of("title", "x", "pdf", pdf(""))).json().get("error").asString()).contains("no text");
    }

    @Test
    @DisplayName("editing a document replaces its passages")
    void edit() {
        Owner o = owner("a@x.com");
        long id = o.call("/api/documents", Map.of("title", "Hours", "body", "We open at 9am.")).json().get("id").asLong();
        o.call("/api/documents", Map.of("id", id, "title", "Hours", "body", "We open at 10am on Sundays."));
        assertThat(db.sql("SELECT text FROM passages").query(String.class).list()).containsExactly("We open at 10am on Sundays.");
        assertThat(o.call("/api/documents").json().size()).isEqualTo(1);
    }
}
