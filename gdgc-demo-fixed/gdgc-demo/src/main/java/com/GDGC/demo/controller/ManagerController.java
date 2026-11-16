package com.GDGC.demo.controller;

import com.GDGC.demo.entity.Department;
import com.GDGC.demo.entity.User;
import com.GDGC.demo.service.AccessService;
import com.GDGC.demo.service.Views;
import com.GDGC.demo.service.user_service;
import com.GDGC.demo.service.user_service.MemberRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.Map;

/**
 * A Head, Co-Head or Lead adds an ordinary member to THEIR OWN department.
 * (Admins keep using POST /admin/members, which can also set role and department.)
 * The new person is always a plain member in the caller's department, whatever the request says.
 */
@RestController
public class ManagerController {

    private final user_service users;
    private final AccessService access;

    public ManagerController(user_service users, AccessService access) {
        this.users = users;
        this.access = access;
    }

    @PostMapping("/api/members")
    public ResponseEntity<?> addToMyDepartment(@RequestBody Map<String, String> body, Authentication auth)
            throws IOException {
        User me = access.current(auth);
        Department mine = access.managedDepartment(me);
        if (mine == null || !access.canAddMembers(me, mine.getId())) {
            throw new AccessDeniedException("You can only add members to the department you belong to as head, co-head or lead");
        }
        MemberRequest req = new MemberRequest(
                body.get("username"), body.get("password"), body.get("fullName"), body.get("email"),
                body.get("phoneNumber"), body.get("bio"), null, null,
                mine.getId(),      // always their own department
                "USER",            // always an ordinary member
                "ACTIVE", Boolean.TRUE,
                body.get("branch"), body.get("year"), body.get("section"));
        User created = users.createMember(req, null, me.getUsername());
        return ResponseEntity.status(HttpStatus.CREATED).body(Views.user(created));
    }
}
