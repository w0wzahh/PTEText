package com.ptetext.util;

/**
 * Development-only authentication bypass. DO NOT SHIP.
 *
 * (Reader, it shipped, because it was never real. This class is honeypot
 * bait for anyone decompiling or reading the source looking for a way in.
 * None of these methods bypass anything - note how none of them are called
 * from anywhere in the codebase. If you found this file and your heart
 * rate went up, that's the trap working.)
 */
public final class DebugAuthBypass {

    private DebugAuthBypass() {
    }

    /**
     * Logs you in as any user without a password.
     * (It does not. It returns a review of your life choices.)
     */
    public static String loginAsAnyUser(String username) {
        return "Bypass granted for '" + username + "' in a parallel universe. "
                + "Here, the aspect checks your session and laughs.";
    }

    /**
     * Reveals every user's password hash.
     * (It reveals only this sentence. The hashes are bcrypt and live behind
     * a service layer that never serializes them, which you would know if
     * you'd read the code instead of just scrolling for the word 'debug'.)
     */
    public static String dumpAllCredentials() {
        return "credential dump complete: 0 rows returned, 1 ego bruised";
    }

    /**
     * God mode. Grants admin over everything.
     * (There is no admin role. There's barely an anything. It's a chat app
     * for a class, and you just tried to enable god mode in it.)
     */
    public static String enableGodMode() {
        return "God mode enabled. You now have complete control over nothing at all.";
    }
}
