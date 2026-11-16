package com.GDGC.demo.service;

import com.GDGC.demo.entity.Department;
import com.GDGC.demo.entity.Post;
import com.GDGC.demo.entity.User;
import com.GDGC.demo.repo.department_repo;
import com.GDGC.demo.repo.post_repo;
import com.GDGC.demo.repo.userRepo;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

/**
 * Department posts.
 *   create: admin (any department) or Head / Co-Head / Lead (their own department)
 *   read:   admin (all) or anyone in that department
 *   delete: admin, the author, or the department Head
 */
@Service
public class PostService {

    private final post_repo posts;
    private final department_repo departments;
    private final userRepo users;
    private final AccessService access;

    public PostService(post_repo posts, department_repo departments, userRepo users, AccessService access) {
        this.posts = posts;
        this.departments = departments;
        this.users = users;
        this.access = access;
    }

    public Map<String, Object> create(User actor, String departmentId, String title, String body) {
        String dept = departmentId;
        if (dept == null || dept.isBlank()) {
            Department mine = access.managedDepartment(actor);
            dept = mine == null ? null : mine.getId();
        }
        if (dept == null) {
            if (!access.isAdmin(actor)) {
                throw new AccessDeniedException("Only admins, heads, co-heads and leads can post");
            }
            throw new IllegalArgumentException("Choose a department");
        }
        if (!departments.existsById(dept)) throw new IllegalArgumentException("Department not found");
        // admin: any department. Head / Co-Head / Lead: their own.
        access.requireManager(actor, dept);

        if (title == null || title.isBlank()) throw new IllegalArgumentException("Post title is required");
        if (body == null || body.isBlank()) throw new IllegalArgumentException("Post message is required");

        Post p = new Post();
        p.setDepartmentId(dept);
        p.setTitle(title.trim());
        p.setBody(body.trim());
        p.setAuthorId(actor.getId());
        p.setCreatedAt(Instant.now());
        return view(posts.save(p));
    }

    public void delete(User actor, String id) {
        Post p = posts.findById(id).orElseThrow(() -> new NoSuchElementException("Post not found"));
        boolean ok = access.isAdmin(actor)
                || actor.getId().equals(p.getAuthorId())
                || ("HEAD".equals(access.position(actor)) && access.canManageDepartment(actor, p.getDepartmentId()));
        if (!ok) throw new AccessDeniedException("You cannot delete this post");
        posts.delete(p);
    }

    /** Posts this person may read. */
    public List<Map<String, Object>> visibleTo(User me) {
        List<Post> list;
        if (access.isAdmin(me)) {
            list = posts.findAll();
        } else {
            Department d = access.managedDepartment(me);
            String dept = d != null ? d.getId() : me.getDepartmentId();
            list = dept == null ? new ArrayList<>() : posts.findByDepartmentId(dept);
        }
        List<Post> sorted = new ArrayList<>(list);
        sorted.sort(Comparator.comparing(Post::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())));
        List<Map<String, Object>> out = new ArrayList<>();
        for (Post p : sorted) out.add(view(p));
        return out;
    }

    private Map<String, Object> view(Post p) {
        Map<String, Object> m = new LinkedHashMap<>();
        User a = p.getAuthorId() == null ? null : users.findById(p.getAuthorId()).orElse(null);
        m.put("id", p.getId());
        m.put("departmentId", p.getDepartmentId());
        m.put("title", p.getTitle());
        m.put("body", p.getBody());
        m.put("authorId", p.getAuthorId());
        m.put("authorName", a == null ? "(deleted user)" : TaskService.displayName(a));
        m.put("createdAt", p.getCreatedAt());
        return m;
    }
}
