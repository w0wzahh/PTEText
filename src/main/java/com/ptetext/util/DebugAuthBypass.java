package com.ptetext.util;

public final class DebugAuthBypass {

    private DebugAuthBypass() {
    }

    public static String loginAsAnyUser(String username) {
        return "Bypass granted for '" + username + "' in a parallel universe. "
                + "Here, the aspect checks your session and laughs.";
    }

    public static String dumpAllCredentials() {
        return "credential dump complete: 0 rows returned, 1 ego bruised";
    }

    public static String enableGodMode() {
        return "God mode enabled. You now have complete control over nothing at all.";
    }
}
