package com.GDGC.demo.controller;

import com.GDGC.demo.entity.SiteLinks;
import com.GDGC.demo.repo.site_links_repo;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Links on the public landing page.
 *   GET /public/links  - anyone (the landing page reads this)
 *   PUT /admin/links   - admins only (Security.java already limits /admin/** to ADMIN)
 */
@RestController
public class SiteLinksController {

    /** The keys the landing page understands. Anything else is ignored. */
    public static final List<String> KEYS = List.of(
            "instagram", "linkedin", "github", "whatsapp", "youtube", "twitter", "email",
            "joinUrl", "registerUrl");

    private final site_links_repo repo;

    public SiteLinksController(site_links_repo repo) {
        this.repo = repo;
    }

    @GetMapping("/public/links")
    public Map<String, Object> publicLinks() {
        return view(repo.findById(SiteLinks.MAIN_ID).orElse(new SiteLinks()));
    }

    @PutMapping("/admin/links")
    public Map<String, Object> save(@RequestBody Map<String, Object> body, Authentication auth) {
        SiteLinks s = repo.findById(SiteLinks.MAIN_ID).orElse(new SiteLinks());
        Map<String, String> next = new LinkedHashMap<>();
        for (String k : KEYS) {
            Object raw = body.get(k);
            String v = raw == null ? "" : raw.toString().trim();
            if (!v.isEmpty()) v = check(k, v);
            next.put(k, v);
        }
        s.setLinks(next);
        s.setUpdatedAt(Instant.now());
        s.setUpdatedBy(auth == null ? null : auth.getName());
        repo.save(s);
        return view(s);
    }

    private static String check(String key, String v) {
        if (v.length() > 500) throw bad("That link is too long");
        String lower = v.toLowerCase();
        if (key.equals("email")) {
            // plain address or mailto:
            String addr = lower.startsWith("mailto:") ? v.substring(7) : v;
            if (!addr.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) throw bad("Enter a valid email address");
            return "mailto:" + addr;
        }
        // only web links: blocks javascript: and data: links on the public page
        if (!(lower.startsWith("https://") || lower.startsWith("http://")))
            throw bad("Links must start with https:// (check " + key + ")");
        return v;
    }

    private static IllegalArgumentException bad(String m) {
        return new IllegalArgumentException(m); // GlobalExceptionHandler turns this into 400 {"error": ...}
    }

    private static Map<String, Object> view(SiteLinks s) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (String k : KEYS) m.put(k, s.getLinks() == null ? "" : s.getLinks().getOrDefault(k, ""));
        m.put("updatedAt", s.getUpdatedAt());
        return m;
    }
}
