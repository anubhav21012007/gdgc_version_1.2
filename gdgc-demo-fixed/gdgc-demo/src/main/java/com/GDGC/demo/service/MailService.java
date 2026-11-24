package com.GDGC.demo.service;

import com.GDGC.demo.entity.Department;
import com.GDGC.demo.entity.EmailLog;
import com.GDGC.demo.entity.EmailSettings;
import com.GDGC.demo.entity.RecipientData;
import com.GDGC.demo.entity.User;
import com.GDGC.demo.enums.AccountStatus;
import com.GDGC.demo.repo.department_repo;
import com.GDGC.demo.repo.email_log_repo;
import com.GDGC.demo.repo.email_settings_repo;
import com.GDGC.demo.repo.userRepo;
import jakarta.annotation.PreDestroy;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Pattern;

/**
 * Sends email through the ONE official GDGC Gmail account (address + app password stored in MongoDB).
 *
 * Who may send:
 *   ADMIN                         -> everyone, any department, or hand-picked people
 *   HEAD / CO-HEAD                -> only people in their own department
 *   LEAD / ordinary member        -> nobody (no email access)
 */
@Service
public class MailService {
    @Autowired(required = false)
    private JavaMailSender defaultSender;   // only set when spring.mail.* is configured

    private static final Logger log = LoggerFactory.getLogger(MailService.class);
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final int MAX_RECIPIENTS = 450;   // a normal Gmail account allows ~500 a day

    /** templateId, subject (optional), fields, and who gets it: mode ALL | DEPARTMENT | SELECTED. */
    public record SendRequest(String templateId, String subject, Map<String, String> fields,
                              String mode, String departmentId, List<String> userIds) {
    }

    private final email_settings_repo settingsRepo;
    private final email_log_repo logRepo;
    private final userRepo users;
    private final department_repo departments;
    private final AccessService access;
    private final SecretBox secrets;
    private final EmailTemplateService templates;
    private final EmailService emailService;

    private final ExecutorService pool = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "gdgc-mail-sender");
        t.setDaemon(true);
        return t;
    });

    public MailService(email_settings_repo settingsRepo, email_log_repo logRepo, userRepo users,
                       department_repo departments, AccessService access, SecretBox secrets,
                       EmailTemplateService templates, EmailService emailService) {
        this.emailService = emailService;
        this.settingsRepo = settingsRepo;
        this.logRepo = logRepo;
        this.users = users;
        this.departments = departments;
        this.access = access;
        this.secrets = secrets;
        this.templates = templates;
    }

    @PreDestroy
    void stop() {
        pool.shutdown();
    }

    // ---------------------------------------------------------------- settings (admin)

    private EmailSettings settings() {
        return settingsRepo.findById(EmailSettings.MAIN_ID).orElse(null);
    }

    /** True when the admin saved a Gmail address + app password in the dashboard (stored in MongoDB). */
    private boolean dbConfigured(EmailSettings s) {
        return s != null && s.getAddress() != null && !s.getAddress().isBlank()
                && s.getEncryptedPassword() != null && !s.getEncryptedPassword().isBlank();
    }

    /** The saved dashboard login is used first; spring.mail.* in application.properties is only a fallback. */
    private boolean configured(EmailSettings s) {
        return dbConfigured(s) || emailService.isConfigured();
    }

    /** Never contains the password. */
    public Map<String, Object> settingsView() {
        EmailSettings s = settings();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("configured", configured(s));
        m.put("address", dbConfigured(s) ? s.getAddress() : emailService.isConfigured() ? emailService.address()
                : s == null ? null : s.getAddress());
        m.put("fromName", s == null ? null : s.getFromName());
        m.put("siteUrl", s == null ? null : s.getSiteUrl());
        m.put("hasPassword", s != null && s.getEncryptedPassword() != null && !s.getEncryptedPassword().isBlank());
        m.put("updatedAt", s == null ? null : s.getUpdatedAt());
        m.put("updatedBy", s == null ? null : s.getUpdatedBy());
        return m;
    }

    public Map<String, Object> saveSettings(User admin, String address, String fromName,
                                            String appPassword, String siteUrl) {
        EmailSettings s = settings();
        if (s == null) s = new EmailSettings();

        String addr = address == null ? "" : address.trim();
        if (!EMAIL.matcher(addr).matches()) throw new IllegalArgumentException("Enter a valid Gmail address");

        String site = siteUrl == null ? "" : siteUrl.trim();
        if (!site.isEmpty()) {
            String low = site.toLowerCase();
            if (!low.startsWith("http://") && !low.startsWith("https://")) {
                throw new IllegalArgumentException("Website address must start with http:// or https://");
            }
        }

        // Google shows the app password as 4 groups of 4 letters with spaces: remove them.
        String pw = appPassword == null ? "" : appPassword.replaceAll("\\s", "");
        if (!pw.isEmpty()) {
            s.setEncryptedPassword(secrets.encrypt(pw));
        } else if (s.getEncryptedPassword() == null || s.getEncryptedPassword().isBlank()) {
            throw new IllegalArgumentException("Enter the Gmail app password");
        }

        s.setId(EmailSettings.MAIN_ID);
        s.setAddress(addr);
        s.setFromName(fromName == null || fromName.isBlank() ? "GDGC" : fromName.trim());
        s.setSiteUrl(site.isEmpty() ? null : site);
        s.setUpdatedAt(Instant.now());
        s.setUpdatedBy(admin.getUsername());
        settingsRepo.save(s);
        return settingsView();
    }

    /** Sends a short plain message so the admin knows the address + app password really work. */
    public Map<String, Object> sendTest(String to) {
        EmailSettings s = requireConfigured();
        if (to == null || !EMAIL.matcher(to.trim()).matches()) {
            throw new IllegalArgumentException("Enter a valid email address to send the test to");
        }
        try {
            sendOne(s, to.trim(), "GDGC email test",
                    "<p>This is a test message from the GDGC dashboard. Your email setup works.</p>");
        } catch (MailAuthenticationException e) {
            throw new IllegalArgumentException("Gmail rejected the login. Check the address and the app password "
                    + "(it must be a Google App Password, with 2-step verification turned on).");
        } catch (Exception e) {
            log.warn("Test email failed: {}", e.toString());
            throw new IllegalArgumentException("Could not send the test email: " + shortError(e));
        }
        return Map.of("message", "Test email sent to " + to.trim());
    }

    // ---------------------------------------------------------------- status / templates / preview

    public Map<String, Object> status(User me) {
        EmailSettings s = settings();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("canSend", canSend(me));
        m.put("configured", configured(s));
        m.put("address", s == null ? null : s.getAddress());
        m.put("fromName", s == null ? null : s.getFromName());
        m.put("siteUrl", s == null ? null : s.getSiteUrl());
        return m;
    }

    public boolean canSend(User me) {
        return access.canSendEmail(me);
    }

    private void requireCanSend(User me) {
        if (!canSend(me)) {
            throw new AccessDeniedException("Only admins, heads and co-heads can send emails");
        }
    }

    public Map<String, Object> preview(User me, SendRequest req) {
        requireCanSend(me);
        EmailTemplateService.Template t = templates.get(req.templateId());
        templates.validate(t, req.fields());
        EmailSettings s = settings();
        String site = s == null || s.getSiteUrl() == null ? "" : s.getSiteUrl();
        // the preview is filled with the sender's own data, so they can see how {{name}}, {{department}} ... look
        Map<String, String> person = person(me, me, new java.util.HashMap<>());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("subject", templates.subjectFor(t, req.subject(), person, site, req.fields()));
        out.put("html", templates.render(t, req.fields(), person, site));
        return out;
    }

    // ---------------------------------------------------------------- sending

    public Map<String, Object> send(User me, SendRequest req) {
        requireCanSend(me);
        EmailSettings s = requireConfigured();
        EmailTemplateService.Template t = templates.get(req.templateId());
        templates.validate(t, req.fields());

        // ---- who gets it
        List<User> picked = new ArrayList<>();
        String audience;
        String deptId = null;
        String mode = req.mode() == null ? "" : req.mode().trim().toUpperCase();
        Department mine = access.managedDepartment(me);
        boolean admin = access.isAdmin(me);

        switch (mode) {
            case "ALL" -> {
                if (!admin) throw new AccessDeniedException("Only an admin can email everyone");
                picked.addAll(users.findAll());
                audience = "Everyone";
            }
            case "DEPARTMENT" -> {
                String id = req.departmentId();
                if (id == null || id.isBlank()) id = mine == null ? null : mine.getId();
                if (id == null) throw new IllegalArgumentException("Choose a department");
                access.requireManager(me, id);
                Department d = departments.findById(id)
                        .orElseThrow(() -> new IllegalArgumentException("Department not found"));
                picked.addAll(users.findByDepartmentId(id));
                audience = d.getName() + " department";
                deptId = id;
            }
            case "SELECTED" -> {
                if (req.userIds() == null || req.userIds().isEmpty()) {
                    throw new IllegalArgumentException("Choose at least one person");
                }
                for (String uid : new LinkedHashSet<>(req.userIds())) {
                    User u = users.findById(uid).orElseThrow(() -> new IllegalArgumentException("Person not found"));
                    if (!admin) access.requireManager(me, u.getDepartmentId());
                    picked.add(u);
                }
                audience = picked.size() + " selected " + (picked.size() == 1 ? "person" : "people");
                if (!admin && mine != null) deptId = mine.getId();
            }
            default -> throw new IllegalArgumentException("Mode must be ALL, DEPARTMENT or SELECTED");
        }

        // ---- drop people we cannot email
        List<User> targets = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        int skipped = 0;
        for (User u : picked) {
            String em = u.getEmail() == null ? "" : u.getEmail().trim();
            boolean active = u.getStatus() == null || u.getStatus() == AccountStatus.ACTIVE;
            if (!active || !EMAIL.matcher(em).matches() || !seen.add(em.toLowerCase())) {
                skipped++;
                continue;
            }
            targets.add(u);
        }
        if (targets.isEmpty()) {
            throw new IllegalArgumentException("Nobody in this group has an email address saved");
        }
        if (targets.size() > MAX_RECIPIENTS) {
            throw new IllegalArgumentException("Gmail allows about 500 emails a day. Send to " + MAX_RECIPIENTS
                    + " people or fewer at a time (you chose " + targets.size() + ").");
        }

        // ---- log row, then send in the background so the request returns quickly
        EmailLog row = new EmailLog();
        row.setSentById(me.getId());
        row.setSentByName(TaskService.displayName(me));
        row.setTemplateId(t.id());
        row.setSubject(templates.subjectFor(t, req.subject(), Map.of("name", "there"), s.getSiteUrl(), req.fields()));
        row.setAudience(audience);
        row.setDepartmentId(deptId);
        row.setTotal(targets.size());
        row.setSkipped(skipped);
        row.setStatus("RUNNING");
        row.setCreatedAt(Instant.now());
        row = logRepo.save(row);

        final EmailLog logRow = row;
        final String site = s.getSiteUrl() == null ? "" : s.getSiteUrl();
        final Map<String, String> fields = req.fields();
        final String subjectOverride = req.subject();
        pool.submit(() -> deliver(s, t, targets, fields, subjectOverride, site, logRow, me));
        return logView(row);
    }

    private void deliver(EmailSettings s, EmailTemplateService.Template t, List<User> targets,
                         Map<String, String> fields, String subjectOverride, String site, EmailLog row, User sender) {
        Map<String, String> deptNames = new java.util.HashMap<>();
        int sent = 0, failed = 0;
        List<String> errors = new ArrayList<>();
        try {
            for (int i = 0; i < targets.size(); i++) {
                User u = targets.get(i);
                try {
                    // every receiver gets their OWN {{name}}, {{department}}, {{role}} ... from the user table
                    Map<String, String> person = person(u, sender, deptNames);
                    sendOne(s, u.getEmail().trim(), templates.subjectFor(t, subjectOverride, person, site, fields),
                            templates.render(t, fields, person, site));
                    sent++;
                } catch (MailAuthenticationException e) {
                    // wrong address / app password: every other message would fail the same way
                    failed += targets.size() - i;
                    errors.add("Gmail rejected the login. Check the address and app password in Email settings.");
                    break;
                } catch (Exception e) {
                    failed++;
                    if (errors.size() < 10) errors.add(u.getEmail() + ": " + shortError(e));
                }
                try {
                    Thread.sleep(120);   // gentle pace, avoids Gmail rate limits
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    failed += targets.size() - i - 1;
                    errors.add("Sending was interrupted");
                    break;
                }
            }
        } catch (RuntimeException e) {
            log.warn("Email job crashed: {}", e.toString());
            errors.add("Unexpected error: " + shortError(e));
        } finally {
            row.setSent(sent);
            row.setFailed(failed);
            row.setErrors(errors);
            row.setStatus(sent == 0 ? "FAILED" : "DONE");
            row.setFinishedAt(Instant.now());
            logRepo.save(row);
        }
    }

    public List<Map<String, Object>> logs(User me) {
        requireCanSend(me);
        List<EmailLog> rows = access.isAdmin(me)
                ? logRepo.findTop50ByOrderByCreatedAtDesc()
                : logRepo.findTop50BySentByIdOrderByCreatedAtDesc(me.getId());
        List<Map<String, Object>> out = new ArrayList<>();
        for (EmailLog r : rows) out.add(logView(r));
        return out;
    }

    // ---------------------------------------------------------------- helpers

    private EmailSettings requireConfigured() {
        EmailSettings s = settings();
        if (!configured(s)) {
            throw new IllegalArgumentException("Email is not set up yet. Ask an admin to add the GDGC Gmail address "
                    + "and app password in Dashboard > Email > Email account.");
        }
        return s == null ? new EmailSettings() : s;   // s is null only when the fallback login is used
    }

    /**
     * One HTML email, sent by EmailService. Uses the Gmail address + app password the admin saved in the
     * dashboard (MongoDB); only if none is saved does it use spring.mail.* from application.properties.
     */
    private void sendOne(EmailSettings s, String to, String subject, String html) throws Exception {
        if (dbConfigured(s)) {
            emailService.sendHtmlEmail(sender(s), s.getAddress(), displayFrom(s), to, subject, html);
        } else {
            emailService.sendWithDefault(displayFrom(s), to, subject, html);
        }
    }

    private JavaMailSenderImpl sender(EmailSettings s) {
        JavaMailSenderImpl m = new JavaMailSenderImpl();
        m.setHost("smtp.gmail.com");
        m.setPort(587);
        m.setUsername(s.getAddress());
        m.setPassword(secrets.decrypt(s.getEncryptedPassword()));
        m.setDefaultEncoding(StandardCharsets.UTF_8.name());
        Properties p = m.getJavaMailProperties();
        p.put("mail.transport.protocol", "smtp");
        p.put("mail.smtp.auth", "true");
        p.put("mail.smtp.starttls.enable", "true");
        p.put("mail.smtp.starttls.required", "true");
        p.put("mail.smtp.connectiontimeout", "10000");
        p.put("mail.smtp.timeout", "20000");
        p.put("mail.smtp.writetimeout", "20000");
        return m;
    }

    private static String displayFrom(EmailSettings s) {
        return s.getFromName() == null || s.getFromName().isBlank() ? "GDGC" : s.getFromName();
    }

    /** The {{placeholder}} values for one receiver (see RecipientData). deptNames is a small cache. */
    private Map<String, String> person(User receiver, User sender, Map<String, String> deptNames) {
        String deptId = receiver.getDepartmentId();
        String dept = "";
        if (deptId != null && !deptId.isBlank()) {
            dept = deptNames.computeIfAbsent(deptId,
                    id -> departments.findById(id).map(Department::getName).orElse(""));
        }
        return RecipientData.of(receiver, dept, TaskService.displayName(sender));
    }

    private static String firstName(User u) {
        String n = u.getFullName() != null && !u.getFullName().isBlank() ? u.getFullName() : u.getUsername();
        n = n == null ? "there" : n.trim();
        int sp = n.indexOf(' ');
        return sp > 0 ? n.substring(0, sp) : n;
    }

    private static String shortError(Exception e) {
        String m = e.getMessage();
        if (m == null || m.isBlank()) m = e.getClass().getSimpleName();
        m = m.replace("\n", " ").replace("\r", " ");
        return m.length() > 160 ? m.substring(0, 160) + "..." : m;
    }

    private static Map<String, Object> logView(EmailLog r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("sentByName", r.getSentByName());
        m.put("templateId", r.getTemplateId());
        m.put("subject", r.getSubject());
        m.put("audience", r.getAudience());
        m.put("total", r.getTotal());
        m.put("sent", r.getSent());
        m.put("failed", r.getFailed());
        m.put("skipped", r.getSkipped());
        m.put("status", r.getStatus());
        m.put("errors", r.getErrors());
        m.put("createdAt", r.getCreatedAt());
        m.put("finishedAt", r.getFinishedAt());
        return m;
    }
    /** Sends one plain-text email with a PDF attached (used by certificates). */
    public void sendWithAttachment(User by, String to, String subject, String body,
                                   String fileName, byte[] pdf) throws Exception {
        requireCanSend(by);
        EmailSettings s = requireConfigured();
        if (to == null || !EMAIL.matcher(to.trim()).matches()) {
            throw new IllegalArgumentException("Invalid email address");
        }

        EmailLog row = new EmailLog();
        row.setSentById(by.getId());
        row.setSentByName(TaskService.displayName(by));
        row.setTemplateId("CERTIFICATE");
        row.setSubject(subject);
        row.setAudience(to.trim());
        row.setTotal(1);
        row.setSkipped(0);
        row.setStatus("RUNNING");
        row.setCreatedAt(Instant.now());

        try {
            JavaMailSender mailSender;
            String fromAddress;
            if (dbConfigured(s)) {
                mailSender = sender(s);
                fromAddress = s.getAddress();
            } else if (defaultSender != null && emailService.isConfigured()) {
                mailSender = defaultSender;
                fromAddress = emailService.address();
            } else {
                throw new IllegalArgumentException("Email is not set up yet.");
            }

            MimeMessage msg = mailSender.createMimeMessage();
            MimeMessageHelper h = new MimeMessageHelper(msg, true, StandardCharsets.UTF_8.name());
            h.setFrom(fromAddress, displayFrom(s));
            h.setTo(to.trim());
            h.setSubject(subject);
            h.setText(body, false);
            h.addAttachment(fileName, new ByteArrayResource(pdf), "application/pdf");
            mailSender.send(msg);

            row.setSent(1);
            row.setFailed(0);
            row.setStatus("DONE");
        } catch (Exception e) {
            row.setSent(0);
            row.setFailed(1);
            row.setErrors(List.of(shortError(e)));
            row.setStatus("FAILED");
            throw e;                       // CertificateController reports it per student
        } finally {
            row.setFinishedAt(Instant.now());
            logRepo.save(row);
        }
    }
}
