package com.GDGC.demo.controller;

import com.GDGC.demo.entity.Department;
import com.GDGC.demo.entity.Task;
import com.GDGC.demo.entity.User;
import com.GDGC.demo.repo.userRepo;
import com.GDGC.demo.service.AccessService;
import com.GDGC.demo.service.DepartmentService;
import com.GDGC.demo.service.PostService;
import com.GDGC.demo.service.TaskService;
import com.GDGC.demo.service.TaskService.ProgressRequest;
import com.GDGC.demo.service.TaskService.TaskRequest;
import com.GDGC.demo.service.Views;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Dashboard data, scoped by who is logged in:
 *   ADMIN            -> every department, member and task
 *   Department head  -> only the department they lead
 *   Member           -> only their own tasks
 * The scoping lives in AccessService / TaskService, not in the frontend.
 */
@RestController
@RequestMapping("/api")
public class ApiController {

    private final AccessService access;
    private final DepartmentService departments;
    private final TaskService tasks;
    private final userRepo users;
    private final PostService posts;

    public ApiController(
            AccessService access,
            DepartmentService departments,
            TaskService tasks,
            userRepo users,
            PostService posts
    ) {
        this.access = access;
        this.departments = departments;
        this.tasks = tasks;
        this.users = users;
        this.posts = posts;
    }

    // ----------------------------------------------------------- overview

    @GetMapping("/overview")
    public Map<String, Object> overview(Authentication auth) {
        User me = access.current(auth);
        Map<String, Object> out = new LinkedHashMap<>();

        if (access.isAdmin(me)) {
            List<Map<String, Object>> deps = new ArrayList<>();
            for (Department d : departments.findAll()) {
                deps.add(summary(d));
            }
            List<Task> all = tasks.list(me, null, null);
            out.put("scope", "ADMIN");
            out.put("memberCount", users.count());
            out.put("departmentCount", deps.size());
            out.put("stats", TaskService.stats(all));
            out.put("departments", deps);
            return out;
        }

        Department headed = access.managedDepartment(me);
        if (headed != null) {
            out.put("scope", "HEAD");
            out.put("department", summary(headed));
            out.put("stats", TaskService.stats(tasks.forDepartment(headed.getId())));
            out.put("members", membersWithStats(headed.getId()));
            return out;
        }

        out.put("scope", "MEMBER");
        out.put("stats", TaskService.stats(tasks.forUser(me.getId())));
        if (me.getDepartmentId() != null) {
            try {
                out.put("department", Views.department(departments.getById(me.getDepartmentId())));
            } catch (RuntimeException ignored) {
                out.put("department", null);
            }
        }
        return out;
    }

    // ----------------------------------------------------------- dashboard

    /**
     * Everything the dashboard needs when it opens, in ONE request, already limited
     * to what the logged-in person may see:
     *   ADMIN -> all members, all departments, all tasks
     *   HEAD  -> their department's members, that department, its tasks
     *   USER  -> themselves, their department, their own tasks
     */
    @GetMapping("/dashboard")
    public Map<String, Object> dashboard(Authentication auth) {
        User me = access.current(auth);
        Department headed = access.managedDepartment(me);

        Map<String, Object> meView = Views.user(me);
        meView.put("isAdmin", access.isAdmin(me));
        meView.put("headOfDepartmentId", access.headedDepartment(me) == null ? null : access.headedDepartment(me).getId());
        meView.put("managedDepartmentId", headed == null ? null : headed.getId());
        meView.put("position", access.position(me));

        List<Map<String, Object>> people = new ArrayList<>();
        List<Map<String, Object>> deps = new ArrayList<>();

        if (access.isAdmin(me)) {
            for (User u : users.findAll()) people.add(Views.user(u));
            for (Department d : departments.findAll()) deps.add(summary(d));
        } else if (headed != null) {
            for (User u : users.findByDepartmentId(headed.getId())) {
                Map<String, Object> m = Views.user(u);
                if (!u.getId().equals(me.getId())) m.remove("phoneNumber");
                people.add(m);
            }
            deps.add(summary(headed));
        } else {
            people.add(meView);
            if (me.getDepartmentId() != null) {
                try {
                    deps.add(summary(departments.getById(me.getDepartmentId())));
                } catch (RuntimeException ignored) {
                    // department was deleted: show no department
                }
            }
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("me", meView);
        out.put("users", people);
        out.put("departments", deps);
        out.put("tasks", tasks.toViews(tasks.list(me, null, null)));
        out.put("posts", posts.visibleTo(me));
        return out;
    }

    // -------------------------------------------------------- departments

    @GetMapping("/departments")
    public List<Map<String, Object>> departments(Authentication auth) {
        User me = access.current(auth);

        if (access.isAdmin(me)) {
            return departments.findAll().stream().map(this::summary).toList();
        }
        if (me.getDepartmentId() == null) return List.of();
        return List.of(summary(departments.getById(me.getDepartmentId())));
    }

    // Members of one department, each with their task statistics (admin or that head only)
    @GetMapping("/departments/{id}/members")
    public List<Map<String, Object>> departmentMembers(@PathVariable String id, Authentication auth) {
        access.requireManager(access.current(auth), id);
        return membersWithStats(id);
    }

    // ------------------------------------------------------------- tasks

    @GetMapping("/tasks")
    public List<Map<String, Object>> listTasks(
            @RequestParam(required = false) String departmentId,
            @RequestParam(required = false) String assigneeId,
            Authentication auth
    ) {
        User me = access.current(auth);
        return tasks.toViews(tasks.list(me, departmentId, assigneeId));
    }

    @PostMapping("/tasks")
    public ResponseEntity<?> createTask(@RequestBody TaskRequest req, Authentication auth) {
        Task t = tasks.create(access.current(auth), req);
        return ResponseEntity.status(HttpStatus.CREATED).body(tasks.toViews(List.of(t)).get(0));
    }

    @PutMapping("/tasks/{id}")
    public Map<String, Object> editTask(
            @PathVariable String id, @RequestBody TaskRequest req, Authentication auth) {
        Task t = tasks.update(access.current(auth), id, req);
        return tasks.toViews(List.of(t)).get(0);
    }

    // Assignee (or head/admin) updates progress 0-100 or status
    @PutMapping("/tasks/{id}/progress")
    public Map<String, Object> progress(
            @PathVariable String id, @RequestBody ProgressRequest req, Authentication auth) {
        Task t = tasks.updateProgress(access.current(auth), id, req);
        return tasks.toViews(List.of(t)).get(0);
    }

    @DeleteMapping("/tasks/{id}")
    public Map<String, String> deleteTask(@PathVariable String id, Authentication auth) {
        tasks.delete(access.current(auth), id);
        return Map.of("message", "Task deleted");
    }

    // ------------------------------------------------------------ helpers

    // Department + head + member count + task statistics
    private Map<String, Object> summary(Department d) {
        Map<String, Object> m = Views.department(d);
        List<User> members = users.findByDepartmentId(d.getId());
        m.put("memberCount", members.size());

        User head = d.getHeadUserId() == null ? null
                : users.findById(d.getHeadUserId()).orElse(null);
        m.put("headName", head == null ? null : TaskService.displayName(head));
        m.put("headImage", head == null ? null : head.getProfileImage());
        m.put("stats", TaskService.stats(tasks.forDepartment(d.getId())));
        return m;
    }

    private List<Map<String, Object>> membersWithStats(String departmentId) {
        Map<String, List<Task>> byUser = tasks.forDepartment(departmentId).stream()
                .collect(Collectors.groupingBy(t -> String.valueOf(t.getAssigneeId())));

        return users.findByDepartmentId(departmentId).stream().map(u -> {
            Map<String, Object> m = Views.user(u);
            // A head must not see other people's private contact details beyond the basics
            m.remove("phoneNumber");
            m.put("stats", TaskService.stats(byUser.getOrDefault(u.getId(), List.of())));
            return m;
        }).toList();
    }
}
