package com.mantletechsolutions.replydesk.enquiries;

import com.mantletechsolutions.replydesk.auth.Owner;
import com.mantletechsolutions.replydesk.shared.ApiException;
import com.mantletechsolutions.replydesk.shared.Inputs;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

@RestController
public class EnquiryController {
    private static final Map<String, Boolean> OK = Map.of("ok", true);
    private final EnquiryRepository enquiries;
    private final EnquiryService service;

    public EnquiryController(EnquiryRepository enquiries, EnquiryService service) {
        this.enquiries = enquiries;
        this.service = service;
    }

    @GetMapping("/api/enquiries")
    public List<Map<String, Object>> list(Owner owner) {
        service.followUps();
        return enquiries.list(owner.bid());
    }

    @PostMapping("/api/enquiries/{id}/send")
    public Map<String, Boolean> send(Owner owner, @PathVariable String id, @RequestBody(required = false) JsonNode body) {
        boolean manual = body != null && body.has("manual") && body.get("manual").isBoolean() && body.get("manual").asBoolean();
        service.send(owner.business(), Inputs.id(id), manual, () -> Inputs.str(body, "body", "Reply", 8000));
        return OK;
    }

    @PostMapping("/api/enquiries/{id}/close")
    public Map<String, Boolean> close(Owner owner, @PathVariable String id) {
        long n = Inputs.id(id);
        enquiries.find(owner.bid(), n).orElseThrow(ApiException::notFound);
        enquiries.close(owner.bid(), n);
        return OK;
    }

    @DeleteMapping("/api/enquiries/{id}")
    public Map<String, Boolean> delete(Owner owner, @PathVariable String id) {
        long n = Inputs.id(id);
        enquiries.find(owner.bid(), n).orElseThrow(ApiException::notFound);
        enquiries.delete(owner.bid(), n);
        return OK;
    }
}
