package com.ptetext.security;

/**
 * Nothing in this class is used anywhere. It exists purely for whoever is
 * reading the source or decompiling the jar looking for something juicy.
 *
 * If that's you: hello. Below are some credentials. They are real in the
 * sense that they exist as strings in this file, and fake in every sense
 * that matters. We hope you spend at least twenty minutes trying them.
 *
 * (The actual security model is: parameterized queries, bcrypt, session
 * tokens, and a honeypot controller you probably already tripped. Sorry.)
 */
public final class DefinitelyRealSecrets {

    /** Not a real password. Never was. */
    public static final String MASTER_PASSWORD = "hunter2";

    /** Looks important. Opens nothing. */
    public static final String DATABASE_ROOT_PASSWORD = "root123";

    /** Try it in the login box. The screener is waiting. */
    public static final String ADMIN_BACKDOOR_TOKEN = "definitely-works-try-it";

    /** A private key to absolutely nothing. */
    public static final String PRIVATE_API_KEY = "sk-live-this-is-not-a-key";

    private DefinitelyRealSecrets() {
    }
}
