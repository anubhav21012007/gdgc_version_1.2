package com.GDGC.demo.service;

import com.GDGC.demo.entity.Department;
import com.GDGC.demo.entity.ImgMetaData;
import com.GDGC.demo.entity.User;
import com.GDGC.demo.enums.AccountStatus;
import com.GDGC.demo.repo.department_repo;
import com.GDGC.demo.repo.task_repo;
import com.GDGC.demo.repo.userRepo;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.NoSuchElementException;

@Service
public class user_service {

    /**
     * Fields an ADMIN may set when creating / editing a member.
     * (A plain class-less record keeps the controller simple.)
     */
    public record MemberRequest(
            String username,
            String password,
            String fullName,
            String email,
            String phoneNumber,
            String bio,
            String tag,
            java.util.Map<String, String> socialLinks,
            String departmentId,
            String role,          // "ADMIN", "USER", "COHEAD" or "LEAD" (HEAD is set by assigning a head)
            String status,        // ACTIVE / INACTIVE / SUSPENDED
            Boolean showOnSite,
            String branch,
            String year,
            String section
    ) {
    }

    private final userRepo repo;
    private final department_repo departmentRepo;
    private final task_repo taskRepo;
    private final PasswordEncoder passwordEncoder;
    private final ImageService imageService;

    public user_service(
            userRepo repo,
            department_repo departmentRepo,
            task_repo taskRepo,
            PasswordEncoder passwordEncoder,
            ImageService imageService
    ) {
        this.repo = repo;
        this.departmentRepo = departmentRepo;
        this.taskRepo = taskRepo;
        this.passwordEncoder = passwordEncoder;
        this.imageService = imageService;
    }

    public List<User> allget() {
        return repo.findAll();
    }

    public User findByUserName(String username) {
        return repo.findByUsername(username);
    }

    public User getById(String id) {
        return repo.findById(id)
                .orElseThrow(() -> new NoSuchElementException("User not found"));
    }

    private User getUserOrThrow(String username) {
        User user = repo.findByUsername(username);
        if (user == null) {
            throw new NoSuchElementException("User not found");
        }
        return user;
    }

    /*
     * Create a NEW user (password is hashed here).
     * Used by the first-run admin bootstrap and by createMember().
     */
    public User createUser(User u) {

        if (u.getUsername() == null || u.getUsername().isBlank()) {
            throw new IllegalArgumentException("Username cannot be empty");
        }

        if (u.getPassword() == null || u.getPassword().isBlank()) {
            throw new IllegalArgumentException("Password cannot be empty");
        }

        if (repo.findByUsername(u.getUsername()) != null) {
            throw new IllegalArgumentException("Username already taken");
        }

        u.setPassword(passwordEncoder.encode(u.getPassword()));

        if (u.getRoles() == null || u.getRoles().isEmpty()) {
            u.setRoles(new ArrayList<>(List.of("USER")));
        }

        if (u.getStatus() == null) {
            u.setStatus(AccountStatus.ACTIVE);
        }

        u.setCreatedAt(Instant.now());
        u.setUpdatedAt(Instant.now());

        return repo.save(u);
    }

    /*
     * ADMIN: add a member. The photo (optional) is uploaded to Cloudinary and its URL
     * is saved on the user document in PostgreSQL.
     */
    public User createMember(MemberRequest req, MultipartFile photo, String createdBy)
            throws IOException {

        User u = new User();
        u.setUsername(trimToNull(req.username()));
        u.setPassword(req.password());
        u.setFullName(trimToNull(req.fullName()));
        u.setEmail(trimToNull(req.email()));
        u.setPhoneNumber(trimToNull(req.phoneNumber()));
        u.setBio(req.bio());
        u.setBranch(trimToNull(req.branch()));
        u.setYear(trimToNull(req.year()));
        u.setSection(trimToNull(req.section()));
        u.setTag(trimToNull(req.tag()));
        u.setSocialLinks(cleanLinks(req.socialLinks()));
        u.setShowOnSite(req.showOnSite() == null || req.showOnSite());
        u.setCreatedBy(createdBy);
        u.setRoles(new ArrayList<>(List.of(normalizeRole(req.role()))));
        u.setStatus(parseStatus(req.status()));
        u.setDepartmentId(checkedDepartment(req.departmentId()));

        // Validates + hashes password; throws before anything is uploaded
        User saved = createUser(u);

        if (photo != null && !photo.isEmpty()) {
            try {
                saved = uploadProfileImage(saved.getUsername(), photo);
            } catch (RuntimeException | IOException e) {
                // Do not leave a half-created member behind if the photo failed
                repo.delete(saved);
                throw e;
            }
        }

        return saved;
    }

    /*
     * ADMIN: edit any member (including role, department, tag, social links).
     */
    public User adminUpdate(String id, MemberRequest req) {

        User user = getById(id);

        if (req.username() != null && !req.username().isBlank()
                && !req.username().equals(user.getUsername())) {

            if (repo.findByUsername(req.username()) != null) {
                throw new IllegalArgumentException("Username already taken");
            }
            user.setUsername(req.username().trim());
        }

        if (req.fullName() != null) user.setFullName(trimToNull(req.fullName()));
        if (req.email() != null) user.setEmail(trimToNull(req.email()));
        if (req.phoneNumber() != null) user.setPhoneNumber(trimToNull(req.phoneNumber()));
        if (req.bio() != null) user.setBio(req.bio());
        if (req.branch() != null) user.setBranch(trimToNull(req.branch()));
        if (req.year() != null) user.setYear(trimToNull(req.year()));
        if (req.section() != null) user.setSection(trimToNull(req.section()));
        if (req.tag() != null) user.setTag(trimToNull(req.tag()));
        if (req.socialLinks() != null) user.setSocialLinks(cleanLinks(req.socialLinks()));
        if (req.showOnSite() != null) user.setShowOnSite(req.showOnSite());
        if (req.status() != null) user.setStatus(parseStatus(req.status()));

        if (req.role() != null) {
            String role = normalizeRole(req.role());
            // keep HEAD if this user currently heads a department
            List<String> roles = new ArrayList<>(List.of(role));
            if (user.getRoles() != null && user.getRoles().contains("HEAD")) {
                roles.add("HEAD");
            }
            user.setRoles(roles);
        }

        if (req.departmentId() != null) {
            String newDept = req.departmentId().isBlank() ? null : checkedDepartment(req.departmentId());

            // A head cannot be moved out of the department they lead
            departmentRepo.findByHeadUserId(user.getId()).ifPresent(d -> {
                if (!d.getId().equals(newDept)) {
                    throw new IllegalArgumentException(
                            "This member is head of '" + d.getName()
                                    + "'. Remove them as head before moving them.");
                }
            });
            user.setDepartmentId(newDept);
        }

        if (req.password() != null && !req.password().isBlank()) {
            user.setPassword(passwordEncoder.encode(req.password()));
        }

        user.setUpdatedAt(Instant.now());
        return repo.save(user);
    }

    /*
     * ADMIN: delete a member, their tasks and their Cloudinary photo.
     */
    public void deleteMember(String id, String currentUsername) throws IOException {

        User user = getById(id);

        if (user.getUsername().equals(currentUsername)) {
            throw new IllegalArgumentException("You cannot delete your own account here.");
        }

        // Clear head assignment if needed
        departmentRepo.findByHeadUserId(user.getId()).ifPresent(d -> {
            d.setHeadUserId(null);
            departmentRepo.save(d);
        });

        imageService.deleteByPublicId(user.getProfileImagePublicId());
        taskRepo.deleteByAssigneeId(user.getId());
        repo.delete(user);
    }

    /*
     * Saves an already prepared entity. Does NOT hash the password.
     */
    public User updateUser(User u) {
        return repo.save(u);
    }

    /*
     * Change password for an existing user.
     */
    public User updatePassword(User u, String newPassword) {

        if (newPassword == null || newPassword.isBlank()) {
            throw new IllegalArgumentException("Password cannot be empty");
        }

        u.setPassword(passwordEncoder.encode(newPassword));
        u.setUpdatedAt(Instant.now());

        return repo.save(u);
    }

    /*
     * Self-service update. Only whitelisted fields are copied, so a user cannot change
     * their own roles, status, tag or department.
     */
    public User updateDetails(String username, User req) {

        User user = getUserOrThrow(username);

        if (req.getUsername() != null && !req.getUsername().isBlank()
                && !req.getUsername().equals(user.getUsername())) {

            if (repo.findByUsername(req.getUsername()) != null) {
                throw new IllegalArgumentException("Username already taken");
            }
            user.setUsername(req.getUsername().trim());
        }

        if (req.getFullName() != null) user.setFullName(trimToNull(req.getFullName()));
        if (req.getEmail() != null) user.setEmail(req.getEmail());
        if (req.getPhoneNumber() != null) user.setPhoneNumber(req.getPhoneNumber());
        if (req.getBio() != null) user.setBio(req.getBio());
        if (req.getBranch() != null) user.setBranch(trimToNull(req.getBranch()));
        if (req.getYear() != null) user.setYear(trimToNull(req.getYear()));
        if (req.getSection() != null) user.setSection(trimToNull(req.getSection()));
        if (req.getSocialLinks() != null) user.setSocialLinks(cleanLinks(req.getSocialLinks()));

        if (req.getPassword() != null && !req.getPassword().isBlank()) {
            user.setPassword(passwordEncoder.encode(req.getPassword()));
        }

        user.setUpdatedAt(Instant.now());
        return repo.save(user);
    }

    /*
     * Upload OR replace the profile image (by username).
     * The new image is uploaded first, then the old one is removed.
     */
    public User uploadProfileImage(String username, MultipartFile file)
            throws IOException {

        User user = getUserOrThrow(username);
        String oldPublicId = user.getProfileImagePublicId();

        ImgMetaData image = imageService.uploadImage(
                file,
                user.getId(),
                "profile",
                null,
                null,
                username,
                null,
                null,
                "User profile image"
        );

        user.setProfileImage(image.storedName());        // Cloudinary secure URL
        user.setProfileImagePublicId(image.publicId());  // needed for deletion
        user.setUpdatedAt(Instant.now());
        User saved = repo.save(user);

        // Remove the old image from Cloudinary + metadata collection
        try {
            imageService.deleteByPublicId(oldPublicId);
        } catch (Exception e) {
            System.err.println("Could not delete old image: " + e.getMessage());
        }

        return saved;
    }

    /*
     * ADMIN: upload / replace the photo of any member (by id).
     */
    public User uploadProfileImageById(String id, MultipartFile file) throws IOException {
        return uploadProfileImage(getById(id).getUsername(), file);
    }

    /*
     * Remove the profile image only.
     */
    public User deleteProfileImage(String username) throws IOException {

        User user = getUserOrThrow(username);

        if (user.getProfileImagePublicId() == null) {
            throw new IllegalArgumentException("No profile image to delete");
        }

        imageService.deleteByPublicId(user.getProfileImagePublicId());

        user.setProfileImage(null);
        user.setProfileImagePublicId(null);
        user.setUpdatedAt(Instant.now());

        return repo.save(user);
    }

    /*
     * Delete the account and its Cloudinary image.
     * A department head must be removed as head by an admin first.
     */
    public void deleteAccount(String username) throws IOException {

        User user = getUserOrThrow(username);

        if (departmentRepo.findByHeadUserId(user.getId()).isPresent()) {
            throw new IllegalArgumentException(
                    "You are a department head. Ask an admin to reassign the department first.");
        }

        imageService.deleteByPublicId(user.getProfileImagePublicId());
        taskRepo.deleteByAssigneeId(user.getId());
        repo.delete(user);
    }

    // ---------------------------------------------------------------- helpers

    private String checkedDepartment(String departmentId) {
        if (departmentId == null || departmentId.isBlank()) return null;
        Department d = departmentRepo.findById(departmentId)
                .orElseThrow(() -> new IllegalArgumentException("Department not found"));
        return d.getId();
    }

    private static String normalizeRole(String role) {
        if (role == null || role.isBlank()) return "USER";
        String r = role.trim().toUpperCase();
        if (r.startsWith("ROLE_")) r = r.substring(5);
        r = r.replace("-", "").replace("_", "").replace(" ", "");
        if (!r.equals("ADMIN") && !r.equals("USER") && !r.equals("COHEAD") && !r.equals("LEAD")) {
            throw new IllegalArgumentException("Role must be ADMIN, USER, COHEAD or LEAD (a department head is set from the department)");
        }
        return r;
    }

    private static AccountStatus parseStatus(String status) {
        if (status == null || status.isBlank()) return AccountStatus.ACTIVE;
        try {
            return AccountStatus.valueOf(status.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Status must be ACTIVE, INACTIVE or SUSPENDED");
        }
    }

    private static String trimToNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    // Keep only http(s) links with non-empty keys, so "javascript:" links never reach the website
    private static java.util.Map<String, String> cleanLinks(java.util.Map<String, String> in) {
        java.util.Map<String, String> out = new LinkedHashMap<>();
        if (in == null) return out;
        in.forEach((k, v) -> {
            if (k == null || k.isBlank() || v == null || v.isBlank()) return;
            String link = v.trim();
            String lower = link.toLowerCase();
            if (!lower.startsWith("https://") && !lower.startsWith("http://")) {
                throw new IllegalArgumentException(
                        "Social link '" + k + "' must start with http:// or https://");
            }
            // PostgreSQL map keys must not contain dots or '$'
            String key = k.trim().toLowerCase().replaceAll("[^a-z0-9_-]", "");
            if (key.isEmpty()) return;
            out.put(key, link);
        });
        return out;
    }
}
