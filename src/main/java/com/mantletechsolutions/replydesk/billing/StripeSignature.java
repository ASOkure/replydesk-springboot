package com.mantletechsolutions.replydesk.billing;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** Checks the Stripe-Signature header: t=timestamp,v1=hex HMAC-SHA256 of "t.body", at most 5 minutes old. */
public final class StripeSignature {
    private StripeSignature() {}

    public static boolean verify(String raw, String header, String secret, long nowMillis) {
        if (header == null || secret == null || secret.isBlank()) return false;
        String t = null;
        for (String part : header.split(",")) {
            String[] kv = part.split("=", 2);
            if (kv[0].equals("t") && kv.length > 1 && t == null) t = kv[1];
        }
        if (t == null) return false;
        double ts;
        try { ts = Double.parseDouble(t); } catch (NumberFormatException e) { return false; }
        if (!(Math.abs(nowMillis / 1000.0 - ts) <= 300)) return false;
        byte[] want = hmac(secret, t + "." + raw);
        for (String part : header.split(",")) {
            String[] kv = part.split("=", 2);
            if (!kv[0].equals("v1")) continue;
            try {
                byte[] got = HexFormat.of().parseHex(kv.length > 1 ? kv[1] : "");
                if (got.length == want.length && MessageDigest.isEqual(got, want)) return true;
            } catch (IllegalArgumentException ignored) {
                // not hex: try the next signature
            }
        }
        return false;
    }

    static byte[] hmac(String secret, String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
