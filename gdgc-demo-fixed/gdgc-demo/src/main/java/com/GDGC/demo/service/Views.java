package com.GDGC.demo.service;

import com.GDGC.demo.entity.Department;
import com.GDGC.demo.entity.User;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * JSON shapes. LinkedHashMap is used because it allows null values.
 * The password is never included.
 */
public final class Views {

    private Views() {
    }

    /** For the dashboard (admin / head / the user themselves). */
    public static Map<String, Object> user(User u) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", u.getId());
        m.put("username", u.getUsername());
        m.put("fullName", u.getFullName());
        m.put("displayName", TaskService.displayName(u));
        m.put("tag", u.getTag());
        m.put("email", u.getEmail());
        m.put("phoneNumber", u.getPhoneNumber());
        m.put("bio", u.getBio());
        m.put("branch", u.getBranch());
        m.put("year", u.getYear());
        m.put("section", u.getSection());
        m.put("socialLinks", u.getSocialLinks());
        m.put("showOnSite", u.isShowOnSite());
        m.put("departmentId", u.getDepartmentId());
        m.put("profileImage", u.getProfileImage());
        m.put("status", u.getStatus());
        m.put("roles", u.getRoles());
        m.put("createdAt", u.getCreatedAt());
        m.put("updatedAt", u.getUpdatedAt());
        return m;
    }

    /** For the public landing page: no email, phone, username, status or roles. */
    public static Map<String, Object> publicUser(User u, String departmentName, boolean head) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", u.getId());
        m.put("name", TaskService.displayName(u));
        m.put("tag", u.getTag());
        m.put("bio", u.getBio());
        m.put("image", u.getProfileImage());
        m.put("socialLinks", u.getSocialLinks());
        m.put("departmentId", u.getDepartmentId());
        m.put("department", departmentName);
        m.put("isHead", head);
        return m;
    }

    public static Map<String, Object> department(Department d) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", d.getId());
        m.put("name", d.getName());
        m.put("description", d.getDescription());
        m.put("headUserId", d.getHeadUserId());
        m.put("createdAt", d.getCreatedAt());
        return m;
    }
}
