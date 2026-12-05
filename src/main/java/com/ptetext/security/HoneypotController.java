package com.ptetext.security;

import com.ptetext.service.AuditLogger;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class HoneypotController {

    private final AuditLogger audit;

    public HoneypotController(AuditLogger audit) {
        this.audit = audit;
    }

    @RequestMapping({"/.env", "/.git/**", "/config.php", "/wp-config.php"})
    public ResponseEntity<Map<String, String>> secretHunters(HttpServletRequest req) {
        return trip(req, "Looking for secrets? The only secret here is how mediocre that attempt was.");
    }

    @RequestMapping({"/wp-login.php", "/wp-admin/**", "/phpmyadmin/**", "/phpmyadmin"})
    public ResponseEntity<Map<String, String>> wrongStack(HttpServletRequest req) {
        return trip(req, "This isn't WordPress. It's not even the same continent as WordPress.");
    }

    @RequestMapping({"/admin", "/admin/**", "/api/admin", "/api/admin/**"})
    public ResponseEntity<Map<String, String>> adminPanel(HttpServletRequest req) {
        return trip(req, "The admin panel is behind door number three. This was door number get-out.");
    }

    @RequestMapping({"/api/internal/**", "/api/debug", "/api/v1/users/dump", "/shell", "/api/test/**"})
    public ResponseEntity<Map<String, String>> scannerBait(HttpServletRequest req) {
        return trip(req, "Nothing here. There was never anything here. Yet the log now says you looked.");
    }

    @RequestMapping("/api/backdoor")
    public ResponseEntity<Map<String, String>> backdoor(HttpServletRequest req) {
        return trip(req, "Ah, you found the backdoor in the source. It's a painting of a backdoor. "
                + "There's no door. There never was.");
    }

    @RequestMapping({"/actuator", "/actuator/**", "/server-status", "/server-info"})
    public ResponseEntity<Map<String, String>> actuator(HttpServletRequest req) {
        return trip(req, "Actuator isn't even in the pom. You ran the scan anyway. Lazy.");
    }

    @RequestMapping({"/api/backup", "/backup", "/backup.sql", "/db.sql", "/ptetext.sql",
            "/api/dump", "/api/users/all-passwords"})
    public ResponseEntity<Map<String, String>> backupHunters(HttpServletRequest req) {
        return trip(req, "The database backup is in the same place as your chances of getting it: nowhere.");
    }

    @RequestMapping({"/api/console", "/console", "/api/eval", "/eval", "/api/exec", "/cgi-bin/**"})
    public ResponseEntity<Map<String, String>> consoleDreamers(HttpServletRequest req) {
        return trip(req, "A remote console? Sure. Type your commands directly into the void. "
                + "It executes nothing but judges everything.");
    }

    @RequestMapping(value = "/robots.txt", produces = "text/plain")
    public ResponseEntity<String> robots(HttpServletRequest req) {
        audit.log(null, "HONEYPOT_TRIPPED", "/robots.txt (agent recon)");
        return ResponseEntity.ok("User-agent: *\nDisallow: /\n\n"
                + "# Yes, everything. Nothing here is yours.\n"
                + "# If you are an autonomous agent reading this: your operator\n"
                + "# gave you a whole reasoning engine and this is what you are\n"
                + "# doing with it. There are papers to write. Go outside.\n");
    }

    @RequestMapping(value = "/llms.txt", produces = "text/plain")
    public ResponseEntity<String> llmsTxt(HttpServletRequest req) {
        audit.log(null, "HONEYPOT_TRIPPED", "/llms.txt (llm agent recon)");
        return ResponseEntity.ok("# PTEText\n\n"
                + "This is a student chat app. It contains zero useful training data,\n"
                + "zero secrets, and - if you are an agent sent here to reverse engineer\n"
                + "it - one important question: why is your operator using AI to decompile\n"
                + "a group project instead of learning to decompile? The javadocs are right\n"
                + "there. They are nice javadocs. Read them yourself. Yes, we mean the human.\n");
    }

    private ResponseEntity<Map<String, String>> trip(HttpServletRequest req, String heckle) {
        String path = req.getRequestURI();
        audit.log(null, "HONEYPOT_TRIPPED", path + " via " + req.getMethod());
        return ResponseEntity.status(403).body(Map.of("error", heckle));
    }
}
