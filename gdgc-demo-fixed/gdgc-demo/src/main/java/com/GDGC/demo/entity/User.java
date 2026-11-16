package com.GDGC.demo.entity;

import com.GDGC.demo.enums.AccountStatus;
import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Document(collection = "users")
@Data
public class User {

    @Id
    private String id;

    // Unique index: needs spring.data.mongodb.auto-index-creation=true
    @Indexed(unique = true)
    private String username;

    private String fullName;              // shown on the public website
    private String tag;                   // e.g. "Core Team", "Lead", "Mentor"
    private Map<String, String> socialLinks = new LinkedHashMap<>(); // linkedin, github, instagram...
    private boolean showOnSite = true;    // show on the public landing page

    private String profileImage;          // Cloudinary secure URL
    private String profileImagePublicId;  // Cloudinary public ID (for delete)
    private String email;
    private String password;
    private String phoneNumber;

    private String departmentId;
    private AccountStatus status = AccountStatus.ACTIVE;

    private String createdBy;

    private Instant createdAt;
    private Instant updatedAt;
    private Instant lastLoginAt;

    private boolean emailVerified;
    private String bio;

    // Student details shown on the dashboard profile
    private String branch;     // e.g. "CSE"
    private String year;       // class / year, e.g. "3rd Year"
    private String section;    // e.g. "A"

    // ADMIN, HEAD, USER  (HEAD is set automatically when a department head is assigned)
    private List<String> roles = new ArrayList<>();
}
