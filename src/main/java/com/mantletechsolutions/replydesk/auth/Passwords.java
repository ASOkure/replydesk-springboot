package com.mantletechsolutions.replydesk.auth;

/** scrypt hashes stored as "saltHex:hashHex" (N=16384, r=8, p=1, 64 bytes), the same as the Node app. Phase 2. */
public final class Passwords {
    private Passwords() {}

    public static String hash(String password) {
        throw new UnsupportedOperationException("Not built yet (phase 2)");
    }

    public static boolean check(String password, String stored) {
        throw new UnsupportedOperationException("Not built yet (phase 2)");
    }
}
