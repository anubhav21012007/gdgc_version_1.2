//package com.GDGC.demo.controller;
//
//import com.GDGC.demo.service.AccessService;
//import com.GDGC.demo.service.RegistrationService;
//import jakarta.servlet.http.HttpServletRequest;
//import org.springframework.http.HttpHeaders;
//import org.springframework.http.MediaType;
//import org.springframework.http.ResponseEntity;
//import org.springframework.security.core.Authentication;
//import org.springframework.web.bind.annotation.*;
//
//import java.nio.charset.StandardCharsets;
//import java.util.List;
//import java.util.Map;
//
///**
// *   POST   /public/events/{id}/register   anyone (the form on the website)
// *   GET    /api/registrations             Admin / Head / Co-Head / Lead
// *   GET    /api/registrations/export      same, as a CSV file
// *   DELETE /api/registrations/{id}        Admin only
// */
//@RestController
//public class RegistrationController {
//
//    private final RegistrationService service;
//    private final AccessService access;
//
//    public RegistrationController(RegistrationService service, AccessService access) {
//        this.service = service;
//        this.access = access;
//    }
//
//    @PostMapping("/public/events/{id}/register")
//    public Map<String, Object> register(@PathVariable String id, @RequestBody Map<String, String> body, HttpServletRequest req) {
//        String fwd = req.getHeader("X-Forwarded-For");
//        String ip = (fwd != null && !fwd.isBlank()) ? fwd.split(",")[0].trim() : req.getRemoteAddr();
//        return service.register(id, body, ip);
//    }
//
//    @GetMapping("/api/registrations")
//    public List<Map<String, Object>> list(@RequestParam(required = false) String eventId, Authentication auth) {
//        return service.list(access.current(auth), eventId);
//    }
//
//    @GetMapping("/api/registrations/events")
//    public List<Map<String, Object>> events(Authentication auth) {
//        return service.events(access.current(auth));
//    }
//
//    @GetMapping("/api/registrations/export")
//    public ResponseEntity<byte[]> export(@RequestParam(required = false) String eventId, Authentication auth) {
//        String csv = service.csv(access.current(auth), eventId);
//        return ResponseEntity.ok()
//                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"event-registrations.csv\"")
//                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
//                .body(csv.getBytes(StandardCharsets.UTF_8));
//    }
//
//    @DeleteMapping("/api/registrations/{id}")
//    public Map<String, Object> delete(@PathVariable String id, Authentication auth) {
//        service.delete(access.current(auth), id);
//        return Map.of("ok", true);
//    }
//}

package com.GDGC.demo.controller;

import com.GDGC.demo.service.AccessService;
import com.GDGC.demo.service.RegistrationService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 *   POST   /public/events/{id}/register   anyone (the form on the landing page)
 *                                          works for both individual and team —
 *                                          the service reads registrationType from the event.
 *   GET    /api/registrations             Admin / Head / Co-Head / Lead
 *   GET    /api/registrations/events      same — event list with registration counts
 *   GET    /api/registrations/export      same — downloads a CSV file
 *   DELETE /api/registrations/{id}        Admin only
 */
@RestController
public class RegistrationController {

    private final RegistrationService service;
    private final AccessService access;

    public RegistrationController(RegistrationService service, AccessService access) {
        this.service = service;
        this.access  = access;
    }

    // ------------------------------------------------------------------ public sign-up

    @PostMapping("/public/events/{id}/register")
    public Map<String, Object> register(
            @PathVariable String id,
            @RequestBody Map<String, String> body,
            HttpServletRequest req) {

        String fwd = req.getHeader("X-Forwarded-For");
        String ip  = (fwd != null && !fwd.isBlank())
                ? fwd.split(",")[0].trim()
                : req.getRemoteAddr();
        return service.register(id, body, ip);
    }

    // ------------------------------------------------------------------ dashboard

    @GetMapping("/api/registrations")
    public List<Map<String, Object>> list(
            @RequestParam(required = false) String eventId,
            Authentication auth) {
        return service.list(access.current(auth), eventId);
    }

    @GetMapping("/api/registrations/events")
    public List<Map<String, Object>> events(Authentication auth) {
        return service.events(access.current(auth));
    }

    @GetMapping("/api/registrations/export")
    public ResponseEntity<byte[]> export(
            @RequestParam(required = false) String eventId,
            Authentication auth) {
        String csv = service.csv(access.current(auth), eventId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"event-registrations.csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csv.getBytes(StandardCharsets.UTF_8));
    }

    @DeleteMapping("/api/registrations/{id}")
    public Map<String, Object> delete(@PathVariable String id, Authentication auth) {
        service.delete(access.current(auth), id);
        return Map.of("ok", true);
    }
}