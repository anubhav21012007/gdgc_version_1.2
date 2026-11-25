package com.GDGC.demo.service;

import com.GDGC.demo.entity.ImgMetaData;
import com.GDGC.demo.repo.ImageMetaData_repo;
import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.Set;

/**
 * Uploads images to Cloudinary and stores the returned URL (plus public id)
 * in the PostgreSQL collection "image_metadata".
 */
@Service
public class ImageService {

    // SVG is intentionally NOT allowed (it can carry scripts).
    private static final Set<String> ALLOWED_TYPES =
            Set.of("image/jpeg", "image/png", "image/webp", "image/gif");

    private static final long MAX_SIZE = 5L * 1024 * 1024; // 5 MB

    private final ImageMetaData_repo repo;
    private final Cloudinary cloudinary;

    public ImageService(
            ImageMetaData_repo repo,
            @Value("${cloudinary.cloud-name}") String cloudName,
            @Value("${cloudinary.api-key}") String apiKey,
            @Value("${cloudinary.api-secret}") String apiSecret) {

        this.repo = repo;

        this.cloudinary = new Cloudinary(
                ObjectUtils.asMap(
                        "cloud_name", cloudName,
                        "api_key", apiKey,
                        "api_secret", apiSecret,
                        "secure", true
                )
        );
    }

    // All image metadata
    public List<ImgMetaData> findall() {
        return repo.findAll();
    }

    // Everything except profile photos (used by the public landing page)
    public List<ImgMetaData> findEvents() {
        return repo.findByTypeNot("profile");
    }

    // Upload an image to Cloudinary and save its URL + metadata in PostgreSQL
    public ImgMetaData uploadImage(
            MultipartFile file,
            String ownerId,
            String type,
            String headline,
            String slogan,
            String addedBy,
            String startDate,
            String lastDate,
            String content
    ) throws IOException {
        return uploadImage(file, ownerId, type, headline, slogan, addedBy, startDate, lastDate, content, null, null);
    }

    public ImgMetaData uploadImage(
            MultipartFile file,
            String ownerId,
            String type,
            String headline,
            String slogan,
            String addedBy,
            String startDate,
            String lastDate,
            String content,
            String registrationType,
            Integer maxTeamSize
    ) throws IOException {

        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Please select an image.");
        }

        if (type == null || type.isBlank()) {
            throw new IllegalArgumentException("Type is required.");
        }

        if (file.getSize() > MAX_SIZE) {
            throw new IllegalArgumentException("Image is too large (max 5 MB).");
        }

        String mimeType = file.getContentType();

        if (mimeType == null || !ALLOWED_TYPES.contains(mimeType)) {
            throw new IllegalArgumentException(
                    "Only JPEG, PNG, WEBP or GIF images are allowed.");
        }

        Map<?, ?> result = cloudinary.uploader().upload(
                file.getBytes(),
                ObjectUtils.asMap(
                        "resource_type", "image",
                        "folder", "gdgc"
                )
        );

        String imageUrl = (String) result.get("secure_url");
        String publicId = (String) result.get("public_id");

        if (imageUrl == null || publicId == null) {
            throw new IllegalStateException(
                    "Cloudinary did not return the image URL or public ID."
            );
        }

        String regType = "event".equalsIgnoreCase(type)
                ? ("team".equalsIgnoreCase(registrationType) ? "team" : "individual")
                : null;
        Integer teamMax = "team".equals(regType)
                ? (maxTeamSize != null && maxTeamSize >= 2 && maxTeamSize <= 10 ? maxTeamSize : 4)
                : null;

        ImgMetaData metadata = new ImgMetaData(
                file.getOriginalFilename(),
                imageUrl,
                publicId,
                type,
                headline,
                slogan,
                addedBy,
                startDate,
                lastDate,
                content,
                mimeType,
                ownerId,
                file.getSize(),
                Instant.now(),
                regType,
                teamMax
        );

        try {
            return repo.save(metadata);
        } catch (RuntimeException e) {
            // Database failed: do not leave an orphan file in Cloudinary
            try {
                cloudinary.uploader().destroy(publicId,
                        ObjectUtils.asMap("resource_type", "image"));
            } catch (Exception ignored) {
                // best effort
            }
            throw e;
        }
    }

    // Delete Cloudinary asset and then PostgreSQL metadata (by id)
    public String deleteimg(String id) throws Exception {

        ImgMetaData image = getImagemetadata(id);

        String publicId = image.publicId();

        // Fallback for older records that only stored the URL
        if (publicId == null || publicId.isBlank()) {

            String storedValue = image.storedName();

            if (storedValue == null
                    || !storedValue.startsWith("https://res.cloudinary.com/")
                    || !storedValue.contains("/image/upload/")) {

                throw new IllegalArgumentException(
                        "No Cloudinary public ID or valid Cloudinary URL "
                                + "is stored for this record."
                );
            }

            publicId = storedValue.split("/image/upload/", 2)[1];
            publicId = publicId.replaceFirst("^v\\d+/", "");
            publicId = publicId.replaceFirst("\\.[^./]+$", "");
        }

        destroyInCloudinary(publicId);
        repo.delete(image);

        return "Image deleted successfully";
    }

    // Delete a Cloudinary asset by public ID, and its PostgreSQL metadata
    public void deleteByPublicId(String publicId) throws IOException {

        if (publicId == null || publicId.isBlank()) return;

        destroyInCloudinary(publicId);
        repo.findByPublicId(publicId).ifPresent(repo::delete);
    }

    // "ok" and "not found" both mean the asset is gone from Cloudinary
    private void destroyInCloudinary(String publicId) throws IOException {
        Map<?, ?> result = cloudinary.uploader().destroy(
                publicId,
                ObjectUtils.asMap("resource_type", "image")
        );

        String cloudResult = String.valueOf(result.get("result"));

        if (!"ok".equals(cloudResult) && !"not found".equals(cloudResult)) {
            throw new IllegalStateException(
                    "Cloudinary deletion failed: " + cloudResult
            );
        }
    }

    // Find metadata by id (a UUID string)
    public ImgMetaData getImagemetadata(String imageId) {

        if (!isValidId(imageId)) {
            throw new IllegalArgumentException("Invalid image ID.");
        }

        return repo.findById(imageId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Image not found.")
                );
    }

    // Get Cloudinary URL
    public String getImageUrl(String imageId) {
        return getImagemetadata(imageId).storedName();
    }

    /** Ids are UUID strings (36 chars). Anything else can never exist, so it is rejected early. */
    public static boolean isValidId(String id) {
        if (id == null || id.length() != 36) return false;
        try {
            UUID.fromString(id);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
