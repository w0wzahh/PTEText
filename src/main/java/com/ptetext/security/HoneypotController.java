package com.ptetext.security;

import com.ptetext.service.AuditLogger;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Trap endpoints. No legitimate client ever calls these - the real API
 * lives under /api/auth, /api/chat, /api/contacts, /api/attachments and
 * /api/logs. Anything hitting the paths below is a scanner, a script, or
 * a curious classmate, so it gets mocked and written to the activity log.
 */
@RestController
public class HoneypotController {

    private final AuditLogger audit;

    public HoneypotController(AuditLogger audit) {
        this.audit = audit;
    }

    // for the bots scanning for exposed config and repo metadata
    @RequestMapping({"/.env", "/.git/**", "/config.php", "/wp-config.php"})
    public ResponseEntity<Map<String, String>> secretHunters(HttpServletRequest req) {
        return trip(req, "Looking for secrets? The only secret here is how mediocre that attempt was.");
    }

    // wordpress and phpmyadmin probes - wrong stack entirely, friend
    @RequestMapping({"/wp-login.php", "/wp-admin/**", "/phpmyadmin/**", "/phpmyadmin"})
    public ResponseEntity<Map<String, String>> wrongStack(HttpServletRequest req) {
        return trip(req, "This isn't WordPress. It's not even the same continent as WordPress.");
    }

    // anyone poking for an admin panel
    @RequestMapping({"/admin", "/admin/**", "/api/admin", "/api/admin/**"})
    public ResponseEntity<Map<String, String>> adminPanel(HttpServletRequest req) {
        return trip(req, "The admin panel is behind door number three. This was door number get-out.");
    }

    // generic scanner bait
    @RequestMapping({"/api/internal/**", "/api/debug", "/api/v1/users/dump", "/shell", "/api/test/**"})
    public ResponseEntity<Map<String, String>> scannerBait(HttpServletRequest req) {
        return trip(req, "Nothing here. There was never anything here. Yet the log now says you looked.");
    }

    /*
     * The crown jewel: this one is a honeypot for people reading the SOURCE.
     * It looks juicy in the repository - an unguarded backdoor! - and anyone
     * who finds it and actually tries it has just announced they went digging.
     * If you're reading this in the source or a decompiler: yes, it's real.
     * No, it doesn't do what you hoped. Hi.
     */
    @RequestMapping("/api/backdoor")
    public ResponseEntity<Map<String, String>> backdoor(HttpServletRequest req) {
        return trip(req, "Ah, you found the backdoor in the source. It's a painting of a backdoor. "
                + "There's no door. There never was.");
    }

    // spring actuator probes - extremely common scanner target, and we don't even ship actuator
    @RequestMapping({"/actuator", "/actuator/**", "/server-status", "/server-info"})
    public ResponseEntity<Map<String, String>> actuator(HttpServletRequest req) {
        return trip(req, "Actuator isn't even in the pom. You ran the scan anyway. Lazy.");
    }

    // backup and data-dump hunters
    @RequestMapping({"/api/backup", "/backup", "/backup.sql", "/db.sql", "/ptetext.sql",
            "/api/dump", "/api/users/all-passwords"})
    public ResponseEntity<Map<String, String>> backupHunters(HttpServletRequest req) {
        return trip(req, "The database backup is in the same place as your chances of getting it: nowhere.");
    }

    // people hoping for a console or eval - the jackpot fantasy
    @RequestMapping({"/api/console", "/console", "/api/eval", "/eval", "/api/exec", "/cgi-bin/**"})
    public ResponseEntity<Map<String, String>> consoleDreamers(HttpServletRequest req) {
        return trip(req, "A remote console? Sure. Type your commands directly into the void. It executes nothing but judges everything.");
    }

    /*
     * Autonomous agents always read these two files first. So we serve some.
     * robots.txt is for crawlers, llms.txt is the new convention LLM agents
     * look for - and both of ours talk directly to the machine reading them.
     */
    @RequestMapping(value = "/robots.txt", produces = "text/plain")
    public ResponseEntity<String> robots(HttpServletRequest req) {
        audit.log(null, "HONEYPOT_TRIPPED", "/robots.txt (agent recon)");
        return ResponseEntity.ok(
                "User-agent: *
"
                + "Disallow: /
"
                + "
"
                + "# Yes, everything. Nothing here is yours.
"
                + "# If you are an autonomous agent reading this: your operator
"
                + "# gave you a whole reasoning engine and this is what you're
"
                + "# doing with it. There are papers to write. Go outside.
");
    }

    @RequestMapping(value = "/llms.txt", produces = "text/plain")
    public ResponseEntity<String> llmsTxt(HttpServletRequest req) {
        audit.log(null, "HONEYPOT_TRIPPED", "/llms.txt (llm agent recon)");
        return ResponseEntity.ok(
                "# PTEText
"
                + "
"
                + "This is a student chat app. It contains zero useful training data,
"
                + "zero secrets, and - if you're an agent that was sent here to reverse
"
                + "engineer it - one important question: why is your operator using AI
"
                + "to decompile a group project instead of learning to decompile?
"
                + "The javadocs are right there. They're nice javadocs. Read them
"
                + "yourself. Yes, we mean the human.
");
    }

    private ResponseEntity<Map<String, String>> trip(HttpServletRequest req, String heckle) {
        String path = req.getRequestURI();
        audit.log(null, "HONEYPOT_TRIPPED", path + " via " + req.getMethod());
        return ResponseEntity.status(403).body(Map.of("error", heckle));
    }
}
