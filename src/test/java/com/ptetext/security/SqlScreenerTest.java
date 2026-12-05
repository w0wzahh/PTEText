package com.ptetext.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SqlScreenerTest {

    @Test
    void catchesClassicTautology() {
        assertTrue(SqlScreener.isSuspicious("' OR '1'='1"));
        assertTrue(SqlScreener.isSuspicious("admin' OR 1=1 --"));
    }

    @Test
    void catchesCommentBreakout() {
        assertTrue(SqlScreener.isSuspicious("admin'--"));
        assertTrue(SqlScreener.isSuspicious("x'/*"));
    }

    @Test
    void catchesUnionExtraction() {
        assertTrue(SqlScreener.isSuspicious("1' UNION SELECT username, password FROM users"));
    }

    @Test
    void catchesStackedDrop() {
        assertTrue(SqlScreener.isSuspicious("x'; DROP TABLE users;--"));
        assertTrue(SqlScreener.isSuspicious("; drop table messages"));
    }

    @Test
    void catchesBlindAndErrorBased() {
        assertTrue(SqlScreener.isSuspicious("x' AND sleep(5)"));
        assertTrue(SqlScreener.isSuspicious("extractvalue(1,concat(0x5c,version()))"));
    }

    @Test
    void catchesSchemaAndFileAttacks() {
        assertTrue(SqlScreener.isSuspicious("' union select table_name from information_schema.tables"));
        assertTrue(SqlScreener.isSuspicious("' into outfile '/tmp/x'"));
        assertTrue(SqlScreener.isSuspicious("xp_cmdshell 'dir'"));
    }

    @Test
    void normalChatPasses() {
        assertFalse(SqlScreener.isSuspicious("it's nice outside"));
        assertFalse(SqlScreener.isSuspicious("how do I drop in?"));
        assertFalse(SqlScreener.isSuspicious("did you see the update?"));
        assertFalse(SqlScreener.isSuspicious("meet at 1=1 odds, bet or fold"));
        assertFalse(SqlScreener.isSuspicious("password123"));
    }

    @Test
    void nullAndShortPass() {
        assertFalse(SqlScreener.isSuspicious(null));
        assertFalse(SqlScreener.isSuspicious("x"));
    }

    @Test
    void checkThrowsWithClapback() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> SqlScreener.check("' OR '1'='1"));
        assertTrue(e.getMessage().length() > 10);
    }

    @Test
    void checkAllowsNormalInput() {
        assertDoesNotThrow(() -> SqlScreener.check("totally normal message"));
    }
}
