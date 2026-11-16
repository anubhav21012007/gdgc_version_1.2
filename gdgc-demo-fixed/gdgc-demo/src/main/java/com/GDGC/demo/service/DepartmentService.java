package com.GDGC.demo.service;

import com.GDGC.demo.entity.Department;
import com.GDGC.demo.entity.User;
import com.GDGC.demo.repo.department_repo;
import com.GDGC.demo.repo.task_repo;
import com.GDGC.demo.repo.userRepo;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

@Service
public class DepartmentService {

    private final department_repo repo;
    private final userRepo userRepo;
    private final task_repo taskRepo;
    private final com.GDGC.demo.repo.post_repo postRepo;

    public DepartmentService(department_repo repo, userRepo userRepo, task_repo taskRepo,
                             com.GDGC.demo.repo.post_repo postRepo) {
        this.postRepo = postRepo;
        this.repo = repo;
        this.userRepo = userRepo;
        this.taskRepo = taskRepo;
    }

    public List<Department> findAll() {
        return repo.findAll();
    }

    public Department getById(String id) {
        return repo.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Department not found"));
    }

    public Department create(String name, String description) {
        String n = clean(name);
        if (n == null) throw new IllegalArgumentException("Department name is required");
        if (repo.findByNameIgnoreCase(n).isPresent()) {
            throw new IllegalArgumentException("A department with this name already exists");
        }
        Department d = new Department();
        d.setName(n);
        d.setDescription(clean(description));
        d.setCreatedAt(Instant.now());
        return repo.save(d);
    }

    public Department update(String id, String name, String description) {
        Department d = getById(id);
        if (name != null) {
            String n = clean(name);
            if (n == null) throw new IllegalArgumentException("Department name cannot be empty");
            repo.findByNameIgnoreCase(n).ifPresent(other -> {
                if (!other.getId().equals(id)) {
                    throw new IllegalArgumentException("A department with this name already exists");
                }
            });
            d.setName(n);
        }
        if (description != null) d.setDescription(clean(description));
        return repo.save(d);
    }

    /*
     * Deleting a department: members become "unassigned", its tasks are removed,
     * and the head loses the HEAD role.
     */
    public void delete(String id) {
        Department d = getById(id);

        if (d.getHeadUserId() != null) {
            removeHeadRole(d.getHeadUserId());
        }

        for (User u : userRepo.findByDepartmentId(id)) {
            u.setDepartmentId(null);
            userRepo.save(u);
        }

        taskRepo.deleteByDepartmentId(id);
        postRepo.deleteByDepartmentId(id);
        repo.delete(d);
    }

    /*
     * Make a user the head of a department. The user is moved into that department,
     * gets the HEAD role, and the previous head loses it.
     */
    public Department assignHead(String departmentId, String userId) {
        Department d = getById(departmentId);
        User newHead = userRepo.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        // One person can lead only one department
        repo.findByHeadUserId(userId).ifPresent(other -> {
            if (!other.getId().equals(departmentId)) {
                throw new IllegalArgumentException(
                        "This member already heads '" + other.getName() + "'.");
            }
        });

        String previous = d.getHeadUserId();
        if (previous != null && !previous.equals(userId)) {
            removeHeadRole(previous);
        }

        List<String> roles = new ArrayList<>(
                newHead.getRoles() == null ? List.of() : newHead.getRoles());
        if (!roles.contains("HEAD")) roles.add("HEAD");
        if (!roles.contains("USER") && !roles.contains("ADMIN")) roles.add("USER");
        newHead.setRoles(roles);
        newHead.setDepartmentId(departmentId);
        newHead.setUpdatedAt(Instant.now());
        userRepo.save(newHead);

        d.setHeadUserId(userId);
        return repo.save(d);
    }

    public Department removeHead(String departmentId) {
        Department d = getById(departmentId);
        if (d.getHeadUserId() != null) {
            removeHeadRole(d.getHeadUserId());
            d.setHeadUserId(null);
            repo.save(d);
        }
        return d;
    }

    // Admin: put a member into a department (or pass null to unassign)
    public User assignMember(String departmentId, String userId) {
        getById(departmentId);
        User u = userRepo.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        repo.findByHeadUserId(userId).ifPresent(other -> {
            if (!other.getId().equals(departmentId)) {
                throw new IllegalArgumentException(
                        "This member is head of '" + other.getName()
                                + "'. Remove them as head first.");
            }
        });

        u.setDepartmentId(departmentId);
        u.setUpdatedAt(Instant.now());
        return userRepo.save(u);
    }

    public User removeMember(String departmentId, String userId) {
        User u = userRepo.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        if (!departmentId.equals(u.getDepartmentId())) {
            throw new IllegalArgumentException("Member is not in this department");
        }

        Department d = getById(departmentId);
        if (userId.equals(d.getHeadUserId())) {
            throw new IllegalArgumentException("Remove the head role first.");
        }

        u.setDepartmentId(null);
        u.setUpdatedAt(Instant.now());
        return userRepo.save(u);
    }

    private void removeHeadRole(String userId) {
        userRepo.findById(userId).ifPresent(u -> {
            List<String> roles = new ArrayList<>(
                    u.getRoles() == null ? List.of() : u.getRoles());
            roles.remove("HEAD");
            if (roles.isEmpty()) roles.add("USER");
            u.setRoles(roles);
            u.setUpdatedAt(Instant.now());
            userRepo.save(u);
        });
    }

    private static String clean(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }
}
