package com.GDGC.demo.service;

import com.GDGC.demo.entity.Department;
import com.GDGC.demo.entity.User;
import com.GDGC.demo.repo.department_repo;
import com.GDGC.demo.repo.userRepo;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

/**
 * One place for "who may see / change what".
 *  - ADMIN: everything.
 *  - Department head / Co-Head / Lead: only their own department (members, tasks, progress, email).
 *  - Member: only their own tasks.
 * The head is determined by Department.headUserId (the source of truth), not by a role string.
 */
@Service
public class AccessService {

    private final userRepo userRepo;
    private final department_repo departmentRepo;

    public AccessService(userRepo userRepo, department_repo departmentRepo) {
        this.userRepo = userRepo;
        this.departmentRepo = departmentRepo;
    }

    public User current(Authentication auth) {
        if (auth == null) throw new AccessDeniedException("Not logged in");
        User u = userRepo.findByUsername(auth.getName());
        if (u == null) throw new AccessDeniedException("Unknown user");
        return u;
    }

    public boolean isAdmin(User u) {
        return u.getRoles() != null && u.getRoles().contains("ADMIN");
    }

    /** The department this user leads, or null. */
    public Department headedDepartment(User u) {
        return departmentRepo.findByHeadUserId(u.getId()).orElse(null);
    }

    public boolean isCoHead(User u) {
        return u.getRoles() != null && u.getRoles().contains("COHEAD");
    }

    public boolean isLead(User u) {
        return u.getRoles() != null && u.getRoles().contains("LEAD");
    }

    /**
     * The department this person manages:
     *  - the Head manages the department they lead (Department.headUserId),
     *  - a Co-Head or a Lead manages the department they belong to (User.departmentId).
     * Ordinary members and admins without a department get null.
     */
    public Department managedDepartment(User u) {
        Department d = headedDepartment(u);
        if (d != null) return d;
        if ((isCoHead(u) || isLead(u)) && u.getDepartmentId() != null) {
            return departmentRepo.findById(u.getDepartmentId()).orElse(null);
        }
        return null;
    }

    /** ADMIN, HEAD, COHEAD, LEAD or MEMBER -- shown on the dashboard. */
    public String position(User u) {
        if (isAdmin(u)) return "ADMIN";
        if (headedDepartment(u) != null) return "HEAD";
        if (isCoHead(u)) return "COHEAD";
        if (isLead(u)) return "LEAD";
        return "MEMBER";
    }

    /** Head and Co-Head may assign / edit / delete tasks. A Lead can only watch tasks and progress. */
    public boolean canAssignTasks(User u, String departmentId) {
        if (departmentId == null) return false;
        if (isAdmin(u)) return true;
        return canManageDepartment(u, departmentId) && !"LEAD".equals(position(u));
    }

    public void requireAssigner(User u, String departmentId) {
        requireManager(u, departmentId);   // wrong department -> "no access to this department"
        if (!canAssignTasks(u, departmentId)) {
            throw new AccessDeniedException("Leads can view tasks and progress but cannot assign or change them");
        }
    }

    /** Email: admin, Head and Co-Head (of their own department). Leads and members cannot send email. */
    public boolean canSendEmail(User u) {
        if (isAdmin(u)) return true;
        String p = position(u);
        return ("HEAD".equals(p) || "COHEAD".equals(p)) && managedDepartment(u) != null;
    }

    /** Admin: any department. Head / Co-Head / Lead: their own department only. */
    public boolean canAddMembers(User u, String departmentId) {
        return canManageDepartment(u, departmentId);
    }

    public boolean canManageDepartment(User u, String departmentId) {
        if (departmentId == null) return false;
        if (isAdmin(u)) return true;
        Department d = managedDepartment(u);
        return d != null && d.getId().equals(departmentId);
    }

    public void requireManager(User u, String departmentId) {
        if (!canManageDepartment(u, departmentId)) {
            throw new AccessDeniedException("You do not have access to this department");
        }
    }
}
