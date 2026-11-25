package com.GDGC.demo.controller;

import com.GDGC.demo.entity.User;
import com.GDGC.demo.service.user_service;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Map;

@RestController
@RequestMapping("/user/profile-image")
public class ProfileImageController {

    private final user_service userService;

    public ProfileImageController(user_service userService) {
        this.userService = userService;
    }

    // Upload (or replace) my profile image: Cloudinary -> URL saved on my user in PostgreSQL
    @PostMapping(consumes = "multipart/form-data")
    public ResponseEntity<?> upload(
            @RequestParam("file") MultipartFile file,
            Authentication auth
    ) throws IOException {
        User u = userService.uploadProfileImage(auth.getName(), file);
        return ResponseEntity.ok(Map.of(
                "message", "Profile image saved",
                "profileImage", u.getProfileImage()
        ));
    }

    // Replace my profile image (uploads new, deletes old)
    @PutMapping(consumes = "multipart/form-data")
    public ResponseEntity<?> replace(
            @RequestParam("file") MultipartFile file,
            Authentication auth
    ) throws IOException {
        return upload(file, auth);
    }

    // Get my profile image URL as JSON
    @GetMapping
    public ResponseEntity<?> get(Authentication auth) {
        User u = userService.findByUserName(auth.getName());
        if (u == null || u.getProfileImage() == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", "No profile image"));
        }
        return ResponseEntity.ok(Map.of("profileImage", u.getProfileImage()));
    }

    // Open the image itself (redirects to Cloudinary)
    @GetMapping("/view")
    public ResponseEntity<?> view(Authentication auth) {
        User u = userService.findByUserName(auth.getName());
        if (u == null || u.getProfileImage() == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.status(HttpStatus.FOUND)
                .header(HttpHeaders.LOCATION, u.getProfileImage())
                .build();
    }

    // Delete my profile image
    @DeleteMapping
    public ResponseEntity<?> delete(Authentication auth) throws IOException {
        userService.deleteProfileImage(auth.getName());
        return ResponseEntity.ok(Map.of("message", "Profile image deleted"));
    }
}
