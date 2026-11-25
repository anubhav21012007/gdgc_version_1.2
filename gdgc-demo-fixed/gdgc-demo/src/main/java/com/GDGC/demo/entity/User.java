package com.GDGC.demo.entity;

import com.GDGC.demo.enums.AccountStatus;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Data;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Entity
@Table(name = "users", uniqueConstraints = @UniqueConstraint(name = "users_username_uq", columnNames = "username"))
@Data
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", length = 36)
    private String id;

    @Column(name = "username", nullable = false)
    private String username;

    @Column(name = "full_name")
    private String fullName;              // shown on the public website

    @Column(name = "tag")
    private String tag;                   // e.g. "Core Team", "Lead", "Mentor"

    // linkedin, github, instagram... (own table user_social_links)
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "user_social_links", joinColumns = @JoinColumn(name = "user_id"))
    @MapKeyColumn(name = "platform")
    @Column(name = "url", columnDefinition = "text")
    private Map<String, String> socialLinks = new LinkedHashMap<>();

    @Column(name = "show_on_site", nullable = false)
    private boolean showOnSite = true;    // show on the public landing page

    @Column(name = "profile_image", columnDefinition = "text")
    private String profileImage;          // Cloudinary secure URL

    @Column(name = "profile_image_public_id", columnDefinition = "text")
    private String profileImagePublicId;  // Cloudinary public ID (for delete)

    @Column(name = "email")
    private String email;

    @Column(name = "password")
    private String password;

    @Column(name = "phone_number")
    private String phoneNumber;

    @Column(name = "department_id", length = 36)
    private String departmentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 20)
    private AccountStatus status = AccountStatus.ACTIVE;

    @Column(name = "created_by")
    private String createdBy;

    @Column(name = "created_at")
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;

    @Column(name = "last_login_at")
    private Instant lastLoginAt;

    @Column(name = "email_verified", nullable = false)
    private boolean emailVerified;

    @Column(name = "bio", columnDefinition = "text")
    private String bio;

    // Student details shown on the dashboard profile
    @Column(name = "branch")
    private String branch;     // e.g. "CSE"

    @Column(name = "study_year")
    private String year;       // class / year, e.g. "3rd Year"

    @Column(name = "section")
    private String section;    // e.g. "A"

    // ADMIN, HEAD, USER, COHEAD, LEAD  (HEAD is set automatically when a department head is assigned)
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "user_roles", joinColumns = @JoinColumn(name = "user_id"))
    @OrderColumn(name = "position")
    @Column(name = "role")
    private List<String> roles = new ArrayList<>();
}
