package com.GDGC.demo.controller;

import com.GDGC.demo.entity.Department;
import com.GDGC.demo.entity.User;
import com.GDGC.demo.service.AccessService;
import com.GDGC.demo.service.DepartmentService;
import com.GDGC.demo.service.Views;
import com.GDGC.demo.service.user_service;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.util.Map;

/**
 * "Me" endpoints. The dashboard calls GET /user/me right after login:
 * a 200 means the username/password were correct.
 */
@RestController
@RequestMapping("/user/me")
public class UserProfileController {

    private final user_service userService;
    private final AccessService access;
    private final DepartmentService departments;

    public UserProfileController(
            user_service userService,
            AccessService access,
            DepartmentService departments
    ) {
        this.userService = userService;
        this.access = access;
        this.departments = departments;
    }

    // View my details (password is never returned)
    @GetMapping
    public ResponseEntity<?> me(Authentication auth) {
        return ResponseEntity.ok(profile(access.current(auth)));
    }

    // Update my details (also used to change password)
    @PutMapping
    public ResponseEntity<?> update(@RequestBody User req, Authentication auth) {
        User u = userService.updateDetails(auth.getName(), req);
        return ResponseEntity.ok(profile(u));
    }

    // Delete my account (also removes the Cloudinary image)
    @DeleteMapping
    public ResponseEntity<?> deleteAccount(Authentication auth) throws IOException {
        userService.deleteAccount(auth.getName());
        return ResponseEntity.ok(Map.of("message", "Account deleted"));
    }

    private Map<String, Object> profile(User u) {
        Map<String, Object> m = Views.user(u);

        // Which department do I belong to, and do I lead it?
        Department mine = u.getDepartmentId() == null ? null : departments.findAll().stream()
                .filter(d -> d.getId().equals(u.getDepartmentId()))
                .findFirst().orElse(null);
        Department headed = access.headedDepartment(u);

        m.put("departmentName", mine == null ? null : mine.getName());
        m.put("headOfDepartmentId", headed == null ? null : headed.getId());
        m.put("isAdmin", access.isAdmin(u));
        m.put("position", access.position(u));
        return m;
    }
}
