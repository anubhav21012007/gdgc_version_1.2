package com.GDGC.demo.controller;

import com.GDGC.demo.service.MeetingException;
import com.GDGC.demo.service.MeetingRequest;
import com.GDGC.demo.service.MeetingService;
import com.example.gdgc.meetings.dto.ConclusionRequest;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * REST API of the dashboard "Meetings" page. Errors come back as {"error": "..."}, which is what the dashboard shows.
 *
 *   GET    /api/meetings                    any signed-in user
 *   POST   /api/meetings                    creator roles (default ADMIN, HEAD, COHEAD, CO_HEAD, LEAD)
 *   PUT    /api/meetings/{id}               the person who scheduled it, or an admin
 *   PUT    /api/meetings/{id}/conclusion    ONLY the person who scheduled it, and only after the meeting started
 *   DELETE /api/meetings/{id}               the person who scheduled it, or an admin
 *
 * Add these to your security config: authenticated() for /api/meetings/**.
 */
@RestController
@RequestMapping("/api/meetings")
public class MeetingController {

    private final MeetingService service;
    private final List<String> creatorRoles;
    private final List<String> adminRoles;

    public MeetingController(MeetingService service,
                             @Value("${gdgc.meetings.creator-roles:ADMIN,HEAD,COHEAD,CO_HEAD,LEAD}") String creatorRoles,
                             @Value("${gdgc.meetings.admin-roles:ADMIN}") String adminRoles) {
        this.service = service;
        this.creatorRoles = split(creatorRoles);
        this.adminRoles = split(adminRoles);
    }

    @GetMapping
    public ResponseEntity<?> list(HttpServletRequest req) {
        String user = user(req);
        if (user == null) return error(401, "Sign in first");
        return ResponseEntity.ok().body(service.list(user, hasAny(req, adminRoles)));
    }

    @PostMapping
    public ResponseEntity<?> create(@RequestBody MeetingRequest body, HttpServletRequest req) {
        String user = user(req);
        if (user == null) return error(401, "Sign in first");
        if (!hasAny(req, creatorRoles)) return error(403, "Your role cannot schedule meetings");
        return run(() -> service.create(body, user));
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> update(@PathVariable String id, @RequestBody MeetingRequest body, HttpServletRequest req) {
        String user = user(req);
        if (user == null) return error(401, "Sign in first");
        return run(() -> service.update(id, body, user, hasAny(req, adminRoles)));
    }

    @PutMapping("/{id}/conclusion")
    public ResponseEntity<?> conclude(@PathVariable String id, @RequestBody ConclusionRequest body, HttpServletRequest req) {
        String user = user(req);
        if (user == null) return error(401, "Sign in first");
        return run(() -> service.conclude(id, body == null ? null : body.conclusion(), user));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> delete(@PathVariable String id, HttpServletRequest req) {
        String user = user(req);
        if (user == null) return error(401, "Sign in first");
        return run(() -> { service.delete(id, user, hasAny(req, adminRoles)); return Map.of("deleted", true); });
    }

    // ---------- helpers ----------
    private static ResponseEntity<?> run(Supplier<Object> action) {
        try {
            return ResponseEntity.ok().body(action.get());
        } catch (MeetingException e) {
            return error(e.getStatus(), e.getMessage());
        }
    }

    private static ResponseEntity<?> error(int status, String message) {
        return ResponseEntity.status(status).body(Map.of("error", message));
    }

    private static String user(HttpServletRequest req) {
        return req.getUserPrincipal() == null ? null : req.getUserPrincipal().getName();
    }

    private static boolean hasAny(HttpServletRequest req, List<String> roles) {
        for (String r : roles) if (req.isUserInRole(r)) return true;
        return false;
    }

    private static List<String> split(String s) {
        return Arrays.stream(s.split("\\s*,\\s*")).filter(x -> !x.isBlank()).toList();
    }
}
