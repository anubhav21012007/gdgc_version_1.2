package com.GDGC.demo.controller;

import com.GDGC.demo.entity.ImgMetaData;
import com.GDGC.demo.entity.User;
import com.GDGC.demo.service.ImageService;
import com.GDGC.demo.service.user_service;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Banners / event posters / gallery images.
 *   GET    /images            (ADMIN) list all metadata
 *   POST   /images/upload     (ADMIN) upload to Cloudinary, save URL in MongoDB
 *   GET    /images/{id}       (public) redirect to the Cloudinary URL
 *   GET    /images/{id}/metadata (ADMIN)
 *   DELETE /images/{id}       (ADMIN) delete from Cloudinary + MongoDB
 * Access rules are in Security.java.
 */
@RestController
@RequestMapping("/images")
public class Imgcontroller {

    private final ImageService imageService;
    private final user_service userService;

    public Imgcontroller(ImageService imageService, user_service userService) {
        this.imageService = imageService;
        this.userService = userService;
    }

    // Same JSON shape the landing page uses for events
    public static Map<String, Object> view(ImgMetaData img) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", img.id().toHexString());
        data.put("originalName", img.originalName());
        data.put("type", img.type());
        data.put("headline", img.headline());
        data.put("slogan", img.slogan());
        data.put("content", img.content());
        data.put("addedBy", img.addedby());
        data.put("startDate", img.Startdate());
        data.put("lastDate", img.lastdate());
        data.put("registrationType", img.registrationType() == null ? "individual" : img.registrationType());
        data.put("maxTeamSize", img.maxTeamSize());
        data.put("mimeType", img.mimeType());
        data.put("size", img.size());
        data.put("ownerId", img.ownerId());
        data.put("createdAt", img.createdAt());
        data.put("imageUrl", img.storedName());                    // direct Cloudinary URL
        data.put("url", "/images/" + img.id().toHexString());      // redirect URL
        return data;
    }

    // Get all image metadata
    @GetMapping
    public ResponseEntity<?> getAllImages() {
        List<Map<String, Object>> images = imageService.findall()
                .stream()
                .map(Imgcontroller::view)
                .toList();
        return ResponseEntity.ok(images);
    }

    // Upload an image (multipart/form-data)
    @PostMapping(value = "/upload", consumes = "multipart/form-data")
    public ResponseEntity<?> uploadImage(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "type", required = false) String type,
            @RequestParam(value = "content", required = false) String content,
            @RequestParam(value = "headline", required = false) String headline,
            @RequestParam(value = "slogan", required = false) String slogan,
            @RequestParam(value = "addedBy", required = false) String addedBy,
            @RequestParam(value = "startDate", required = false) String startDate,
            @RequestParam(value = "lastDate", required = false) String lastDate,
            @RequestParam(value = "registrationType", required = false) String registrationType,
            @RequestParam(value = "maxTeamSize", required = false) Integer maxTeamSize,
            Authentication auth
    ) throws IOException {

        User me = userService.findByUserName(auth.getName());

        ImgMetaData metadata = imageService.uploadImage(
                file,
                me == null ? null : me.getId(),
                type,
                headline,
                slogan,
                (addedBy == null || addedBy.isBlank()) ? auth.getName() : addedBy,
                startDate,
                lastDate,
                content,
                registrationType,
                maxTeamSize
        );

        Map<String, Object> response = view(metadata);
        response.put("message", "Image uploaded successfully");
        response.put("imageId", metadata.id().toHexString());

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // Get image metadata by ID
    @GetMapping("/{imageId}/metadata")
    public ResponseEntity<?> getImageMetadata(@PathVariable String imageId) {
        return ResponseEntity.ok(view(imageService.getImagemetadata(imageId)));
    }

    // Redirect to the actual Cloudinary image URL
    @GetMapping("/{imageId}")
    public ResponseEntity<?> getImage(@PathVariable String imageId) {
        String imageUrl = imageService.getImageUrl(imageId);

        return ResponseEntity.status(HttpStatus.FOUND)
                .header(HttpHeaders.LOCATION, imageUrl)
                .build();
    }

    // Delete the Cloudinary image and its MongoDB metadata
    @DeleteMapping("/{imageId}")
    public ResponseEntity<?> deleteImage(@PathVariable String imageId) throws Exception {
        String result = imageService.deleteimg(imageId);
        return ResponseEntity.ok(Map.of("message", result));
    }
}
