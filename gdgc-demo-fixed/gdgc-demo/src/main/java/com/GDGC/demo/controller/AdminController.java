package com.GDGC.demo.controller;

import com.GDGC.demo.entity.Department;
import com.GDGC.demo.entity.User;
import com.GDGC.demo.service.DepartmentService;
import com.GDGC.demo.service.Views;
import com.GDGC.demo.service.user_service;
import com.GDGC.demo.service.user_service.MemberRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * ADMIN only (see Security.java: /admin/** needs ROLE_ADMIN).
 * Members, social links / tags, departments and department heads.
 */
@RestController
@RequestMapping("/admin")
public class AdminController {

    public record DepartmentRequest(String name, String description) {
    }

    public record UserIdRequest(String userId) {
    }

    private final user_service users;
    private final DepartmentService departments;
    private final ObjectMapper mapper;

    public AdminController(user_service users, DepartmentService departments, ObjectMapper mapper) {
        this.users = users;
        this.departments = departments;
        this.mapper = mapper;
    }

    // ------------------------------------------------------------ members

    @GetMapping("/members")
    public List<Map<String, Object>> members() {
        return users.allget().stream().map(Views::user).toList();
    }

    /**
     * Add a member. multipart/form-data:
     *   data = JSON string of MemberRequest (username, password, fullName, email, tag, socialLinks, departmentId...)
     *   file = optional photo -> uploaded to Cloudinary, URL saved on the user in PostgreSQL
     */
    @PostMapping(value = "/members", consumes = "multipart/form-data")
    public ResponseEntity<?> addMember(
            @RequestParam("data") String data,
            @RequestParam(value = "file", required = false) MultipartFile file,
            Authentication auth
    ) throws IOException {

        MemberRequest req = parse(data);
        User created = users.createMember(req, file, auth.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(Views.user(created));
    }

    @PutMapping("/members/{id}")
    public Map<String, Object> updateMember(@PathVariable String id, @RequestBody MemberRequest req) {
        return Views.user(users.adminUpdate(id, req));
    }

    // Upload / replace the photo of any member
    @PostMapping(value = "/members/{id}/photo", consumes = "multipart/form-data")
    public Map<String, Object> memberPhoto(
            @PathVariable String id,
            @RequestParam("file") MultipartFile file
    ) throws IOException {
        return Views.user(users.uploadProfileImageById(id, file));
    }

    @DeleteMapping("/members/{id}")
    public Map<String, String> deleteMember(@PathVariable String id, Authentication auth)
            throws IOException {
        users.deleteMember(id, auth.getName());
        return Map.of("message", "Member deleted");
    }

    // -------------------------------------------------------- departments

    @PostMapping("/departments")
    public ResponseEntity<?> createDepartment(@RequestBody DepartmentRequest req) {
        Department d = departments.create(req.name(), req.description());
        return ResponseEntity.status(HttpStatus.CREATED).body(Views.department(d));
    }

    @PutMapping("/departments/{id}")
    public Map<String, Object> updateDepartment(
            @PathVariable String id, @RequestBody DepartmentRequest req) {
        return Views.department(departments.update(id, req.name(), req.description()));
    }

    @DeleteMapping("/departments/{id}")
    public Map<String, String> deleteDepartment(@PathVariable String id) {
        departments.delete(id);
        return Map.of("message", "Department deleted");
    }

    // Assign the head of a department
    @PutMapping("/departments/{id}/head")
    public Map<String, Object> assignHead(@PathVariable String id, @RequestBody UserIdRequest req) {
        return Views.department(departments.assignHead(id, req.userId()));
    }

    @DeleteMapping("/departments/{id}/head")
    public Map<String, Object> removeHead(@PathVariable String id) {
        return Views.department(departments.removeHead(id));
    }

    // Put a member into a department
    @PostMapping("/departments/{id}/members")
    public Map<String, Object> addToDepartment(@PathVariable String id, @RequestBody UserIdRequest req) {
        return Views.user(departments.assignMember(id, req.userId()));
    }

    @DeleteMapping("/departments/{id}/members/{userId}")
    public Map<String, Object> removeFromDepartment(
            @PathVariable String id, @PathVariable String userId) {
        return Views.user(departments.removeMember(id, userId));
    }

    // ------------------------------------------------------------ helpers

    private MemberRequest parse(String json) {
        try {
            return mapper.readValue(json, MemberRequest.class);
        } catch (JacksonException e) {
            throw new IllegalArgumentException("The 'data' field is not valid JSON");
        }
    }
}
