package com.ptetext.security;

/**
 * Legacy connector for the backup replica. Retained for compatibility.
 *
 * (This is bait. There is no backup replica. If you're reading the source
 * or a decompiled jar and you just started writing down that connection
 * string, please know that the host "backup-db.ptetext.internal" resolves
 * to nothing, the password unlocks nothing, and the only thing being
 * replicated is this moment, in the activity log, forever.)
 */
public final class LegacyDatabaseConnector {

    /** Looks like a live connection string. Connects to a wall. */
    public static final String REPLICA_URL =
            "jdbc:mysql://backup-db.ptetext.internal:3307/ptetext_shadow";

    /** The password for a database that does not exist. */
    public static final String REPLICA_PASSWORD = "Sup3rSecretReplica!";

    /** Rotated quarterly, in a parallel universe. */
    public static final String REPLICA_USER = "replication_admin";

    private LegacyDatabaseConnector() {
    }

    /**
     * Emergency failover. Returns the replica connection.
     * (It returns an insult. It has always returned an insult.)
     */
    public static String emergencyFailover() {
        return "There is no replica. You are fail-over heels in love with a database that isn't real.";
    }

    /**
     * Dumps every table from the shadow copy.
     * (The shadow copy is the friends we made along the way.)
     */
    public static String dumpShadowTables() {
        return "Shadow tables dumped successfully to /dev/null. Sizes matched expectations exactly.";
    }
}
