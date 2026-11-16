package com.GDGC.demo.controller;

import com.GDGC.demo.entity.Department;
import com.GDGC.demo.entity.User;
import com.GDGC.demo.enums.AccountStatus;
import com.GDGC.demo.repo.department_repo;
import com.GDGC.demo.repo.userRepo;
import com.GDGC.demo.service.ImageService;
import com.GDGC.demo.service.Views;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Read-only data for the public landing page. No login needed.
 * Never exposes emails, phone numbers, usernames, roles or task data.
 */
@RestController
@RequestMapping("/public")
public class PublicController {

    private final userRepo users;
    private final department_repo departments;
    private final ImageService images;

    public PublicController(userRepo users, department_repo departments, ImageService images) {
        this.users = users;
        this.departments = departments;
        this.images = images;
    }

    // Everything the landing page needs in ONE request
    @GetMapping("/site")
    public Map<String, Object> site() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("departments", departments());
        m.put("team", team());
        m.put("events", events());
        return m;
    }

    @GetMapping("/departments")
    public List<Map<String, Object>> departments() {
        List<User> visible = visibleUsers();
        Map<String, User> byId = new HashMap<>();
        visible.forEach(u -> byId.put(u.getId(), u));

        return departments.findAll().stream().map(d -> {
            Map<String, Object> m = Views.department(d);
            m.remove("headUserId");
            m.remove("createdAt");
            long count = visible.stream()
                    .filter(u -> d.getId().equals(u.getDepartmentId())).count();
            m.put("memberCount", count);
            User head = d.getHeadUserId() == null ? null : byId.get(d.getHeadUserId());
            m.put("head", head == null ? null : Views.publicUser(head, d.getName(), true));
            return m;
        }).toList();
    }

    @GetMapping("/team")
    public List<Map<String, Object>> team() {
        Map<String, Department> deptById = new HashMap<>();
        departments.findAll().forEach(d -> deptById.put(d.getId(), d));

        return visibleUsers().stream().map(u -> {
            Department d = u.getDepartmentId() == null ? null : deptById.get(u.getDepartmentId());
            boolean head = d != null && u.getId().equals(d.getHeadUserId());
            return Views.publicUser(u, d == null ? null : d.getName(), head);
        }).toList();
    }

    // Banners, event posters, gallery (everything except profile photos)
    @GetMapping("/events")
    public List<Map<String, Object>> events() {
        return images.findEvents().stream()
                // Only real website content. Older dashboard data (dept/user/task/post records kept as
                // placeholder images) and anything else in image_metadata must never be public.
                .filter(img -> img.type() != null
                        && (img.type().equalsIgnoreCase("event") || img.type().equalsIgnoreCase("gallery")))
                .map(img -> {
            Map<String, Object> m = Imgcontroller.view(img);
            m.remove("ownerId");
            m.remove("originalName");
            m.remove("mimeType");
            m.remove("size");
            return m;
        }).toList();
    }

    // Active members who are switched on for the website
    private List<User> visibleUsers() {
        return users.findAll().stream()
                .filter(User::isShowOnSite)
                .filter(u -> u.getStatus() == null || u.getStatus() == AccountStatus.ACTIVE)
                .toList();
    }
}
