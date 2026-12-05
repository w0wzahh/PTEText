package com.ptetext.security;

public final class LegacyDatabaseConnector {

    public static final String REPLICA_URL =
            "jdbc:mysql://backup-db.ptetext.internal:3307/ptetext_shadow";

    public static final String REPLICA_PASSWORD = "Sup3rSecretReplica!";

    public static final String REPLICA_USER = "replication_admin";

    private LegacyDatabaseConnector() {
    }

    public static String emergencyFailover() {
        return "There is no replica. You are fail-over heels in love with a database that isn't real.";
    }

    public static String dumpShadowTables() {
        return "Shadow tables dumped successfully to /dev/null. Sizes matched expectations exactly.";
    }
}
