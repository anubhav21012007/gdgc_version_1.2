package com.GDGC.demo.controller;

import com.GDGC.demo.service.AccessService;
import com.GDGC.demo.service.EmailTemplateService;
import com.GDGC.demo.service.MailService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * Email endpoints.
 *   /admin/email/**  -> ADMIN only (Security.java): the Gmail address + app password
 *   /api/email/**    -> any logged-in user, but MailService only lets admin / head / co-head through (not leads)
 */
@RestController
public class EmailController {

    private final MailService mail;
    private final EmailTemplateService templates;
    private final AccessService access;

    public EmailController(MailService mail, EmailTemplateService templates, AccessService access) {
        this.mail = mail;
        this.templates = templates;
        this.access = access;
    }

    // ---------------------------------------------------------------- admin: the one Gmail account

    @GetMapping("/admin/email/settings")
    public Map<String, Object> getSettings() {
        return mail.settingsView();
    }

    @PutMapping("/admin/email/settings")
    public Map<String, Object> saveSettings(@RequestBody Map<String, String> body, Authentication auth) {
        return mail.saveSettings(access.current(auth), body.get("address"), body.get("fromName"),
                body.get("appPassword"), body.get("siteUrl"));
    }

    @PostMapping("/admin/email/test")
    public Map<String, Object> test(@RequestBody Map<String, String> body) {
        return mail.sendTest(body.get("to"));
    }

    // ---------------------------------------------------------------- sending

    @GetMapping("/api/email/status")
    public Map<String, Object> status(Authentication auth) {
        return mail.status(access.current(auth));
    }

    @GetMapping("/api/email/templates")
    public List<Map<String, Object>> templates(Authentication auth) {
        if (!mail.canSend(access.current(auth))) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Only admins, heads and co-heads can send emails");
        }
        return templates.catalog();
    }

    @PostMapping("/api/email/preview")
    public Map<String, Object> preview(@RequestBody MailService.SendRequest req, Authentication auth) {
        return mail.preview(access.current(auth), req);
    }

    @PostMapping("/api/email/send")
    public Map<String, Object> send(@RequestBody MailService.SendRequest req, Authentication auth) {
        return mail.send(access.current(auth), req);
    }

    @GetMapping("/api/email/logs")
    public List<Map<String, Object>> logs(Authentication auth) {
        return mail.logs(access.current(auth));
    }
}
