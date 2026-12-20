package com.mantletechsolutions.replydesk.shared;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Seals owners' own AI keys with AES-256-GCM, the key being SHA-256 of "replydesk:" + APP_SECRET.
 * Stored as base64 of IV (12) + tag (16) + ciphertext, the same as the Node app, so saved keys keep working.
 * Java's cipher works with ciphertext + tag, so the bytes are reordered on the way in and out.
 */
public final class Secrets {
    private Secrets() {}

    private static SecretKeySpec key(String secret) {
        return new SecretKeySpec(Tokens.sha256(("replydesk:" + secret).getBytes(StandardCharsets.UTF_8)), "AES");
    }

    public static String seal(String text, String secret) {
        try {
            byte[] iv = Tokens.random(12);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, key(secret), new GCMParameterSpec(128, iv));
            byte[] out = c.doFinal(text.getBytes(StandardCharsets.UTF_8)); // ciphertext + tag
            int n = out.length - 16;
            return Base64.getEncoder().encodeToString(ByteBuffer.allocate(12 + out.length)
                    .put(iv).put(out, n, 16).put(out, 0, n).array());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    public static String unseal(String box, String secret) {
        try {
            byte[] b = Base64.getDecoder().decode(box);
            byte[] ctTag = ByteBuffer.allocate(b.length - 12).put(b, 28, b.length - 28).put(b, 12, 16).array();
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, key(secret), new GCMParameterSpec(128, b, 0, 12));
            return new String(c.doFinal(ctTag), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Could not open a sealed value", e);
        }
    }
}
