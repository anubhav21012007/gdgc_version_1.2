package com.GDGC.demo.service;

import com.GDGC.demo.entity.Department;
import com.GDGC.demo.entity.Task;
import com.GDGC.demo.entity.User;
import com.GDGC.demo.enums.TaskStatus;
import com.GDGC.demo.repo.task_repo;
import com.GDGC.demo.repo.userRepo;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class TaskService {

    public record TaskRequest(String title, String description, String assigneeId, String dueDate) {
    }

    public record ProgressRequest(String status, Integer progress) {
    }

    private final task_repo repo;
    private final userRepo userRepo;
    private final AccessService access;

    public TaskService(task_repo repo, userRepo userRepo, AccessService access) {
        this.repo = repo;
        this.userRepo = userRepo;
        this.access = access;
    }

    public void markDone(String taskId) {
        Task t = repo.findById(taskId)
                .orElseThrow(() -> new NoSuchElementException("Task not found"));
        t.setProgress(100);
        t.setStatus(TaskStatus.DONE);
        repo.save(t);
    }

    // ------------------------------------------------------------- create

    public Task create(User actor, TaskRequest req) {
        if (req.title() == null || req.title().isBlank()) {
            throw new IllegalArgumentException("Task title is required");
        }
        if (req.assigneeId() == null || req.assigneeId().isBlank()) {
            throw new IllegalArgumentException("Choose a member to assign the task to");
        }

        User assignee = userRepo.findById(req.assigneeId())
                .orElseThrow(() -> new IllegalArgumentException("Assignee not found"));

        if (assignee.getDepartmentId() == null) {
            throw new IllegalArgumentException(
                    "This member is not in a department yet. Add them to one first.");
        }

        // Admin: any department. Head: only members of the department they lead.
        access.requireAssigner(actor, assignee.getDepartmentId());

        Task t = new Task();
        t.setTitle(req.title().trim());
        t.setDescription(req.description());
        t.setAssigneeId(assignee.getId());
        t.setDepartmentId(assignee.getDepartmentId());
        t.setAssignedById(actor.getId());
        t.setDueDate(parseDate(req.dueDate()));
        t.setStatus(TaskStatus.TODO);
        t.setProgress(0);
        t.setCreatedAt(Instant.now());
        t.setUpdatedAt(Instant.now());
        return repo.save(t);
    }

    // --------------------------------------------------------------- read

    public Task get(User actor, String id) {
        Task t = repo.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Task not found"));
        if (!canSee(actor, t)) throw new AccessDeniedException("You cannot see this task");
        return t;
    }

    /** Tasks the actor is allowed to see, optionally filtered. */
    public List<Task> list(User actor, String departmentId, String assigneeId) {
        List<Task> tasks;

        if (access.isAdmin(actor)) {
            if (assigneeId != null && !assigneeId.isBlank()) {
                tasks = repo.findByAssigneeId(assigneeId);
            } else if (departmentId != null && !departmentId.isBlank()) {
                tasks = repo.findByDepartmentId(departmentId);
            } else {
                tasks = repo.findAll();
            }
        } else {
            Department headed = access.managedDepartment(actor);
            if (headed != null) {
                tasks = repo.findByDepartmentId(headed.getId());
                if (assigneeId != null && !assigneeId.isBlank()) {
                    tasks = tasks.stream()
                            .filter(t -> assigneeId.equals(t.getAssigneeId()))
                            .collect(Collectors.toList());
                }
            } else {
                tasks = repo.findByAssigneeId(actor.getId());
            }
        }

        List<Task> sorted = new ArrayList<>(tasks);
        sorted.sort(Comparator.comparing(
                Task::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())));
        return sorted;
    }

    public List<Task> forDepartment(String departmentId) {
        return repo.findByDepartmentId(departmentId);
    }

    public List<Task> forUser(String userId) {
        return repo.findByAssigneeId(userId);
    }

    // ------------------------------------------------------------- update

    /** Title / description / due date: admin or the department head only. */
    public Task update(User actor, String id, TaskRequest req) {
        Task t = repo.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Task not found"));
        access.requireAssigner(actor, t.getDepartmentId());

        // Re-assign to another member (admin: any department, head: only their own)
        if (req.assigneeId() != null && !req.assigneeId().isBlank()
                && !req.assigneeId().equals(t.getAssigneeId())) {
            User assignee = userRepo.findById(req.assigneeId())
                    .orElseThrow(() -> new IllegalArgumentException("Assignee not found"));
            if (assignee.getDepartmentId() == null) {
                throw new IllegalArgumentException(
                        "This member is not in a department yet. Add them to one first.");
            }
            access.requireAssigner(actor, assignee.getDepartmentId());
            t.setAssigneeId(assignee.getId());
            t.setDepartmentId(assignee.getDepartmentId());
        }

        if (req.title() != null) {
            if (req.title().isBlank()) throw new IllegalArgumentException("Title cannot be empty");
            t.setTitle(req.title().trim());
        }
        if (req.description() != null) t.setDescription(req.description());
        if (req.dueDate() != null) t.setDueDate(parseDate(req.dueDate()));
        t.setUpdatedAt(Instant.now());
        return repo.save(t);
    }

    /** Progress / status: the assignee, the department head, or an admin. */
    public Task updateProgress(User actor, String id, ProgressRequest req) {
        Task t = repo.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Task not found"));

        boolean isAssignee = actor.getId().equals(t.getAssigneeId());
        if (!isAssignee && !access.canAssignTasks(actor, t.getDepartmentId())) {
            throw new AccessDeniedException("You cannot update this task");
        }

        if (req.progress() != null) {
            int p = req.progress();
            if (p < 0 || p > 100) throw new IllegalArgumentException("Progress must be 0-100");
            t.setProgress(p);
            t.setStatus(p == 0 ? TaskStatus.TODO : p == 100 ? TaskStatus.DONE : TaskStatus.IN_PROGRESS);
        } else if (req.status() != null) {
            TaskStatus s;
            try {
                s = TaskStatus.valueOf(req.status().trim().toUpperCase());
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("Status must be TODO, IN_PROGRESS or DONE");
            }
            t.setStatus(s);
            if (s == TaskStatus.TODO) t.setProgress(0);
            else if (s == TaskStatus.DONE) t.setProgress(100);
            else if (t.getProgress() == 0 || t.getProgress() == 100) t.setProgress(50);
        } else {
            throw new IllegalArgumentException("Send a progress value or a status");
        }

        t.setCompletedAt(t.getStatus() == TaskStatus.DONE ? Instant.now() : null);
        t.setUpdatedAt(Instant.now());
        return repo.save(t);
    }

    public void delete(User actor, String id) {
        Task t = repo.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Task not found"));
        access.requireAssigner(actor, t.getDepartmentId());
        repo.delete(t);
    }

    // -------------------------------------------------------------- views

    /** Tasks as JSON-friendly maps, with assignee names filled in (one DB lookup). */
    public List<Map<String, Object>> toViews(List<Task> tasks) {
        Set<String> ids = tasks.stream()
                .map(Task::getAssigneeId)
                .filter(x -> x != null)
                .collect(Collectors.toSet());

        Map<String, User> byId = new HashMap<>();
        userRepo.findAllById(ids).forEach(u -> byId.put(u.getId(), u));

        List<Map<String, Object>> out = new ArrayList<>();
        for (Task t : tasks) {
            User a = byId.get(t.getAssigneeId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", t.getId());
            m.put("title", t.getTitle());
            m.put("description", t.getDescription());
            m.put("assigneeId", t.getAssigneeId());
            m.put("assigneeName", a == null ? "(deleted user)" : displayName(a));
            m.put("assigneeImage", a == null ? null : a.getProfileImage());
            m.put("departmentId", t.getDepartmentId());
            m.put("status", t.getStatus());
            m.put("progress", t.getProgress());
            m.put("dueDate", t.getDueDate());
            m.put("overdue", isOverdue(t));
            m.put("createdAt", t.getCreatedAt());
            m.put("updatedAt", t.getUpdatedAt());
            m.put("completedAt", t.getCompletedAt());
            out.add(m);
        }
        return out;
    }

    /** total / todo / inProgress / done / overdue / completionRate / avgProgress */
    public static Map<String, Object> stats(List<Task> tasks) {
        int total = tasks.size();
        int todo = 0, inProgress = 0, done = 0, overdue = 0, sum = 0;
        for (Task t : tasks) {
            if (t.getStatus() == TaskStatus.DONE) done++;
            else if (t.getStatus() == TaskStatus.IN_PROGRESS) inProgress++;
            else todo++;
            if (isOverdue(t)) overdue++;
            sum += t.getProgress();
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("total", total);
        m.put("todo", todo);
        m.put("inProgress", inProgress);
        m.put("done", done);
        m.put("overdue", overdue);
        m.put("completionRate", total == 0 ? 0 : Math.round(done * 100f / total));
        m.put("avgProgress", total == 0 ? 0 : Math.round(sum / (float) total));
        return m;
    }

    public static boolean isOverdue(Task t) {
        return t.getDueDate() != null
                && t.getStatus() != TaskStatus.DONE
                && t.getDueDate().isBefore(LocalDate.now());
    }

    // ------------------------------------------------------------ helpers

    private boolean canSee(User actor, Task t) {
        return actor.getId().equals(t.getAssigneeId())
                || access.canManageDepartment(actor, t.getDepartmentId());
    }

    public static String displayName(User u) {
        return (u.getFullName() != null && !u.getFullName().isBlank())
                ? u.getFullName() : u.getUsername();
    }

    private static LocalDate parseDate(String s) {
        if (s == null || s.isBlank()) return null;
        try {
            return LocalDate.parse(s.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Due date must look like 2026-12-31");
        }
    }
}
