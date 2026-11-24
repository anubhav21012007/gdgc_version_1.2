package com.example.gdgc.assistant.controller;

import com.GDGC.demo.service.AssistantFileService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

/**
 * REST API used by the dashboard assistant "Om".
 *
 *   GET    /api/assistant/files/{intents|knowledge}   any signed-in user (dashboard loads it at login; 404 = use built-in)
 *   PUT    /api/assistant/files/{intents|knowledge}   ADMIN only, body = XML
 *   DELETE /api/assistant/files/{intents|knowledge}   ADMIN only (go back to the built-in file)
 *
 * The admin check happens here on the server, so a normal user can never upload or reset
 * even by calling the URL directly. Roles that count as admin: gdgc.assistant.admin-roles
 * (default ADMIN; works with Spring Security's ROLE_ADMIN).
 * Also make sure /api/assistant/** requires authentication (see docs/SecurityConfig.example.java).
 */
@RestController
@RequestMapping("/api/assistant/files")
public class AssistantFilesController {

    private final AssistantFileService service;
    private final String[] adminRoles;

    public AssistantFilesController(AssistantFileService service,
                                    @Value("${gdgc.assistant.admin-roles:ADMIN}") String adminRoles) {
        this.service = service;
        this.adminRoles = adminRoles.split("\\s*,\\s*");
    }

    private boolean isAdmin(HttpServletRequest req) {
        for (String r : adminRoles) if (!r.isBlank() && req.isUserInRole(r.trim())) return true;
        return false;
    }

    private static String who(HttpServletRequest req) {
        Principal p = req.getUserPrincipal();
        return p == null ? "unknown" : p.getName();
    }

    @GetMapping(value = "/{name}", produces = "application/xml;charset=UTF-8")
    public ResponseEntity<String> get(@PathVariable String name) {
        return service.read(name)
                .map(x -> ResponseEntity.ok().body(x))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PutMapping(value = "/{name}", consumes = {"application/xml", "text/xml", "text/plain"})
    public ResponseEntity<String> put(@PathVariable String name, @RequestBody String xml, HttpServletRequest req) {
        if (!isAdmin(req)) return ResponseEntity.status(403).body("Only an admin can upload training files");
        String problem = service.save(name, xml, who(req));
        return problem == null ? ResponseEntity.ok().body("saved") : ResponseEntity.badRequest().body(problem);
    }

    @DeleteMapping("/{name}")
    public ResponseEntity<String> delete(@PathVariable String name, HttpServletRequest req) {
        if (!isAdmin(req)) return ResponseEntity.status(403).body("Only an admin can reset training files");
        return service.delete(name) ? ResponseEntity.ok().body("deleted") : ResponseEntity.notFound().build();
    }
}
