package com.ptetext.security;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;

/**
 * Spots SQL-injection-shaped input and refuses it loudly.
 *
 * Everything in this app already goes through parameterized JPA queries and
 * stored procedures, so nothing here was ever actually injectable - the worst
 * a payload could do was sit in a varchar looking silly. This class exists so
 * that when someone pastes ' OR '1'='1 into the login box they at least get
 * heckled for it, and the attempt lands in the activity log.
 *
 * Patterns are anchored on the characters an injection needs to break out of
 * a string literal (quotes, parens, comment markers), so normal chat like
 * "it's nice" or "how do I drop in?" sails through.
 */
public final class SqlScreener {

    private static final List<Pattern> PATTERNS = List.of(
            // quote or backtick followed by boolean logic - the universal breakout
            Pattern.compile("('|\"|`)\\s*(or|and)\\s", Pattern.CASE_INSENSITIVE),
            // numeric tautology: or 1=1, and 2=2
            Pattern.compile("\\b(or|and)\\s+\\d+\\s*=\\s*\\d+", Pattern.CASE_INSENSITIVE),
            // quoted tautology: '1'='1
            Pattern.compile("'\\d+'\\s*=\\s*'\\d+'", Pattern.CASE_INSENSITIVE),
            // union-based extraction
            Pattern.compile("union\\s+(all\\s+)?select", Pattern.CASE_INSENSITIVE),
            // quote escaping into a keyword: ' drop / ') delete
            Pattern.compile("('|\"|`)\\)?\\s*;?\\s*(drop|select|insert|update|delete|alter|truncate)\\s",
                    Pattern.CASE_INSENSITIVE),
            // quote followed by a comment marker: '--  '#  '/*
            Pattern.compile("('|\"|`)\\s*(--|#|/\\*)", Pattern.CASE_INSENSITIVE),
            // stacked query terminator mid-input
            Pattern.compile(";\\s*(drop|delete|update|insert|alter|truncate)\\s", Pattern.CASE_INSENSITIVE),
            // sql server nasties
            Pattern.compile("xp_cmdshell|sp_executesql", Pattern.CASE_INSENSITIVE),
            // time-based blind: sleep(5) / benchmark(
            Pattern.compile("\\b(sleep|benchmark)\\s*\\(", Pattern.CASE_INSENSITIVE),
            // error-based extraction
            Pattern.compile("\\b(extractvalue|updatexml)\\s*\\(", Pattern.CASE_INSENSITIVE),
            // schema enumeration and file exfiltration
            Pattern.compile("information_schema", Pattern.CASE_INSENSITIVE),
            Pattern.compile("into\\s+(out|dump)file", Pattern.CASE_INSENSITIVE),
            // hex-encoded concat trick: concat(0x...)
            Pattern.compile("concat\\s*\\(\\s*0x", Pattern.CASE_INSENSITIVE)
    );

    private static final List<String> CLAPBACKS = List.of(
            "Oh boohoo. Try again, and maybe be more creative next time.",
            "' OR '1'='1? That's literally the first result on Google. Be serious.",
            "DROP TABLE? In MY database? Bold of you.",
            "UNION SELECT is so 2005. Come back with something original.",
            "Nice try. Every query here is parameterized, so your payload is just a really weird string now.",
            "That attempt just got written to the activity log. With a timestamp. Hi.",
            "0/10. Even the seed data is disappointed in you.",
            "sqlmap won't save you either, save yourself the runtime.",
            "The tables remain undropped. The shame is eternal.",
            "You: ' OR 1=1 --. Me: a prepared statement. This was never going to work.",
            "Somewhere, a security lecturer just felt a disturbance.",
            "This is a class project. The only thing you're exfiltrating is my dignity.",
            "Even if that worked, the grand prize is a chat history that says 'test' forty times.",
            "Your payload has been forwarded to the course instructor for grading. It fails.",
            "Parameterized queries were invented before you were born. Welcome to the party.",
            "I asked the prepared statement about your input. It prepared a statement: 'no'.",
            "You have a better chance of guessing the Wi-Fi password of the building.",
            "Attempt logged. I hope it was your best one, because it's the one people will read.",
            "The database is behind three stored procedures and a transaction manager. You brought a quote character.",
            "If it's any consolation, that was syntactically valid SQL. In a database you'll never touch.",
            "Ah yes, the ancient art of typing SQL into a textbox. The elders speak of it fondly.",
            "Error 418: I'm a teapot, and even I know that payload was weak.",
            "Keep going, the activity log has room for your whole portfolio.",
            "The audacity is genuinely impressive. The skill, less so.",
            "You know what, yes. The password is 'password'. It's not, but you've earned a participation trophy.",
            "My grandmother types SQL faster than that, and she's been dead for years.",
            "Congratulations, you are now the star of tomorrow's demo. The class thanks you for the content.",
            "That payload is older than most of the team that built this.",
            "Somewhere out there is a CVE with your name on it. This is not that day.",
            "You've been outsmarted by a group project with a deadline. Sit with that.",
            "Interesting technique: typing crimes into the box and hoping. Bold strategy.",
            "The stored procedure you're fighting has been reviewed by four students and a tired TA. It remains undefeated.",
            "Have you considered a career in literally anything else? We believe in you.",
            "The payload is noted. The payload is framed. The payload is hung on the wall of the activity log.",
            "You attack like a cucumber sandwich tastes.",
            "Breaking news: local input discovers prepared statements, immediately gives up.",
            "We tested this against actual attacks. Yours is filed under 'other'.",
            "Not today. Not tomorrow. Not even in the exam retake.",
            "The demo is tomorrow and you are now part of it. Thanks for volunteering.",
            "Even our honeypots have honeypots. You are three layers deep in a joke."
    );

    private SqlScreener() {
    }

    /** True if the input looks like an injection attempt rather than human text. */
    public static boolean isSuspicious(String input) {
        if (input == null || input.length() < 3) {
            return false;
        }
        for (Pattern p : PATTERNS) {
            if (p.matcher(input).find()) {
                return true;
            }
        }
        return false;
    }

    /**
     * Throws IllegalArgumentException with a heckle if the input is
     * injection-shaped. Returns quietly otherwise.
     */
    public static void check(String input) {
        if (isSuspicious(input)) {
            throw new IllegalArgumentException(pickClapback());
        }
    }

    public static String pickClapback() {
        return CLAPBACKS.get(ThreadLocalRandom.current().nextInt(CLAPBACKS.size()));
    }
}
