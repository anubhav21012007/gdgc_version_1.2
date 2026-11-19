package com.GDGC.demo.controller;

import com.GDGC.demo.entity.User;
import com.GDGC.demo.service.AccessService;
import com.GDGC.demo.service.MailService;
import com.GDGC.demo.service.RegistrationService;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Certificates for event registrations (dashboard: Registrations -> event -> Certificates).
 *
 *   POST /api/certificates/pdf    { eventId, items:[{registrationId, image}] }  -> one PDF, one page per item
 *   POST /api/certificates/email  { eventId, subject?, items:[{registrationId, image}] }
 *                                 -> emails each student their own PDF
 *
 * The browser only sends registration IDs and the finished certificate picture.
 * Name, email and event title are read from the registrations on the server, so nobody
 * types them, and nobody can email a person who is not in a registration the caller may see
 * (RegistrationService.list already limits that by role).
 * Emailing needs the same permission as /api/email/send (MailService.canSend).
 * Errors are thrown as exceptions, GlobalExceptionHandler turns them into {"error": "..."}.
 */
@RestController
@RequestMapping("/api/certificates")
public class CertificateController {

    public record Item(String registrationId, String image) {}

    public record CertRequest(String eventId, String subject, List<Item> items) {}

    private static final int MAX_ITEMS = 40;
    private static final int MAX_IMAGE_BYTES = 8 * 1024 * 1024;

    private final RegistrationService registrations;
    private final AccessService access;
    private final MailService mail;

    public CertificateController(RegistrationService registrations, AccessService access, MailService mail) {
        this.registrations = registrations;
        this.access = access;
        this.mail = mail;
    }

    @PostMapping("/pdf")
    public ResponseEntity<byte[]> pdf(@RequestBody CertRequest req, Authentication auth) throws IOException {
        User me = access.current(auth);
        Map<String, Map<String, Object>> allowed = allowedRegistrations(me, req);

        List<byte[]> images = new ArrayList<>();
        for (Item it : req.items()) {
            requireAllowed(allowed, it);
            images.add(decode(it.image()));
        }
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"certificates.pdf\"")
                .body(buildPdf(images));
    }

    @PostMapping("/email")
    public Map<String, Object> email(@RequestBody CertRequest req, Authentication auth) throws IOException {
        User me = access.current(auth);
        if (!mail.canSend(me)) {
            throw new AccessDeniedException("Only admins, heads and co-heads can send emails");
        }
        Map<String, Map<String, Object>> allowed = allowedRegistrations(me, req);

        int sent = 0;
        List<String> skipped = new ArrayList<>();                 // no email address on the registration
        List<Map<String, String>> failed = new ArrayList<>();

        for (Item it : req.items()) {
            Map<String, Object> reg = requireAllowed(allowed, it);
            String name = text(reg.get("fullName"), "Student");
            String to = text(reg.get("email"), "");
            if (to.isBlank()) { skipped.add(name); continue; }
            String event = text(reg.get("eventTitle"), "our event");
            try {
                String subject = (req.subject() == null || req.subject().isBlank())
                        ? "Your certificate - " + event : clean(req.subject());
                String body = "Hi " + name + ",\n\nCongratulations! Your certificate for " + event
                        + " is attached to this email.\n\nRegards,\nGDGC";
                String file = "Certificate-" + name.replaceAll("[^\\w]+", "_") + ".pdf";
                // >>> add this one method to MailService (see the note in the chat) <<<
                mail.sendWithAttachment(me, to, subject, body, file, buildPdf(List.of(decode(it.image()))));
                sent++;
            } catch (Exception e) {
                failed.add(Map.of("name", name, "error", String.valueOf(e.getMessage())));
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("sent", sent);
        out.put("skipped", skipped);
        out.put("failed", failed);
        return out;
    }

    // ------------------------------------------------------------ helpers

    /** The registrations of this event that the logged-in person is allowed to see, by id. */
    private Map<String, Map<String, Object>> allowedRegistrations(User me, CertRequest req) {
        if (req == null || req.eventId() == null || req.eventId().isBlank())
            throw new IllegalArgumentException("eventId is required");
        if (req.items() == null || req.items().isEmpty())
            throw new IllegalArgumentException("Select at least one student");
        if (req.items().size() > MAX_ITEMS)
            throw new IllegalArgumentException("Too many certificates in one request (max " + MAX_ITEMS + ")");

        Map<String, Map<String, Object>> byId = new HashMap<>();
        for (Map<String, Object> r : registrations.list(me, req.eventId())) {
            byId.put(String.valueOf(r.get("id")), r);
        }
        return byId;
    }

    private static Map<String, Object> requireAllowed(Map<String, Map<String, Object>> allowed, Item it) {
        Map<String, Object> reg = it == null ? null : allowed.get(it.registrationId());
        if (reg == null) throw new AccessDeniedException("That registration is not available to you");
        return reg;
    }

    /** One A4-landscape page per image, built with Apache PDFBox. */
    private static byte[] buildPdf(List<byte[]> images) throws IOException {
        PDRectangle landscape = new PDRectangle(PDRectangle.A4.getHeight(), PDRectangle.A4.getWidth());
        try (PDDocument doc = new PDDocument()) {
            for (byte[] bytes : images) {
                PDPage page = new PDPage(landscape);
                doc.addPage(page);
                PDImageXObject img = PDImageXObject.createFromByteArray(doc, bytes, "certificate");
                try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                    cs.drawImage(img, 0, 0, landscape.getWidth(), landscape.getHeight());
                }
            }
            doc.getDocumentInformation().setTitle("GDGC Certificate");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.save(out);
            return out.toByteArray();
        }
    }

    private static byte[] decode(String b64) {
        if (b64 == null || b64.isBlank()) throw new IllegalArgumentException("Empty certificate image");
        int comma = b64.indexOf(',');
        if (b64.startsWith("data:") && comma > 0) b64 = b64.substring(comma + 1);
        byte[] bytes;
        try {
            bytes = Base64.getMimeDecoder().decode(b64);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Certificate image is not valid base64");
        }
        if (bytes.length > MAX_IMAGE_BYTES) throw new IllegalArgumentException("Certificate image is too large");
        return bytes;
    }

    private static String text(Object o, String fallback) {
        String s = o == null ? "" : clean(o.toString());
        return s.isEmpty() ? fallback : s;
    }

    /** Removes line breaks (blocks mail header injection) and caps the length. */
    private static String clean(String s) {
        s = s.replaceAll("[\\r\\n]+", " ").trim();
        return s.length() > 150 ? s.substring(0, 150) : s;
    }
}
