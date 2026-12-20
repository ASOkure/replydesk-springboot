package com.mantletechsolutions.replydesk.auth;

import com.mantletechsolutions.replydesk.business.Business;
import com.mantletechsolutions.replydesk.shared.BusinessId;

/** The logged-in owner, from the session cookie. The only place owner controllers get a BusinessId from. */
public record Owner(long userId, String email, String tokenHash, Business business) {
    public BusinessId bid() { return business.bid(); }
}
