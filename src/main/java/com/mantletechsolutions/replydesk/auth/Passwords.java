package com.mantletechsolutions.replydesk.auth;

import com.mantletechsolutions.replydesk.shared.Tokens;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import org.bouncycastle.crypto.generators.SCrypt;

/** scrypt hashes stored as "saltHex:hashHex" (N=16384, r=8, p=1, 64 bytes), the same as the Node app. */
public final class Passwords {
    private Passwords() {}

    private static byte[] scrypt(String password, byte[] salt) {
        return SCrypt.generate(password.getBytes(StandardCharsets.UTF_8), salt, 16384, 8, 1, 64);
    }

    public static String hash(String password) {
        byte[] salt = Tokens.random(16);
        HexFormat hex = HexFormat.of();
        return hex.formatHex(salt) + ":" + hex.formatHex(scrypt(password, salt));
    }

    public static boolean check(String password, String stored) {
        String[] parts = stored.split(":", 2);
        if (parts.length != 2) return false;
        try {
            HexFormat hex = HexFormat.of();
            return MessageDigest.isEqual(scrypt(password, hex.parseHex(parts[0])), hex.parseHex(parts[1]));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
