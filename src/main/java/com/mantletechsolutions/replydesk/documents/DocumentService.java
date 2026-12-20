package com.mantletechsolutions.replydesk.documents;

import com.mantletechsolutions.replydesk.search.Search;
import com.mantletechsolutions.replydesk.shared.ApiException;
import com.mantletechsolutions.replydesk.shared.BusinessId;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DocumentService {
    private final DocumentRepository docs;

    public DocumentService(DocumentRepository docs) { this.docs = docs; }

    /** Saves a document and re-splits it into passages in one transaction. id 0 means a new document. */
    @Transactional
    public long save(BusinessId b, long id, String title, String body) {
        if (id != 0) {
            if (!docs.update(b, id, title, body)) throw ApiException.notFound();
        } else {
            docs.lock(b);
            if (docs.count(b) >= 100) throw new ApiException(400, "You can keep up to 100 documents");
            id = docs.insert(b, title, body);
        }
        docs.replacePassages(b, id, Search.chunk(body));
        return id;
    }
}
