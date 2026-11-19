package com.GDGC.demo.controller;

import com.GDGC.demo.entity.TaskAttachment;
import com.GDGC.demo.service.AccessService;
import com.GDGC.demo.service.TaskProofService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;

@RestController
public class TaskProofController {

    private final TaskProofService proofs;
    private final AccessService access;

    public TaskProofController(TaskProofService proofs, AccessService access) {
        this.proofs = proofs; this.access = access;
    }

    @GetMapping("/api/task-attachments/{id}/download")
    public Map<String, String> download(@PathVariable String id,
                                        @RequestParam(defaultValue = "false") boolean inline, Authentication auth) {
        return Map.of("url", proofs.downloadUrl(access.current(auth), id, inline));
    }
    @PostMapping(value = "/api/tasks/{id}/attachments", consumes = "multipart/form-data")
    public ResponseEntity<TaskAttachment> upload(@PathVariable String id,
                                                 @RequestParam("file") MultipartFile file, Authentication auth) throws IOException {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(proofs.upload(access.current(auth), id, file));
    }

    @GetMapping("/api/tasks/{id}/attachments")
    public List<TaskAttachment> list(@PathVariable String id, Authentication auth) {
        return proofs.list(access.current(auth), id);
    }

    // Under /admin/** so Security.java already requires ROLE_ADMIN
    @DeleteMapping("/admin/task-attachments/{id}")
    public Map<String, String> remove(@PathVariable String id, Authentication auth) throws IOException {
        proofs.adminDelete(access.current(auth), id);
        return Map.of("message", "File removed");
    }
}
