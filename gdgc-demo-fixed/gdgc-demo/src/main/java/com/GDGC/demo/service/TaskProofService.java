package com.GDGC.demo.service;

import com.GDGC.demo.entity.Task;
import com.GDGC.demo.entity.TaskAttachment;
import com.GDGC.demo.entity.User;
import com.GDGC.demo.repo.TaskAttachmentRepo;
import com.GDGC.demo.repo.task_repo;
import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.*;

@Service
public class TaskProofService {

    private static final long MAX_BYTES = 50L * 1024 * 1024;
    private static final Set<String> ALLOWED_EXT = Set.of(
            "jpg","jpeg","png","gif","webp","pdf","mp4","mov","webm",
            "doc","docx","ppt","pptx","xls","xlsx","txt","zip");
    private final TaskAttachmentRepo repo;
    private final task_repo taskRepo;
    private final TaskService tasks;
    private final AccessService access;
    private final Cloudinary cloudinary;

    public TaskProofService(TaskAttachmentRepo repo, TaskService tasks,
                            AccessService access, Cloudinary cloudinary,task_repo taskRepo,
                            TaskAttachmentRepo proofRepo) {
        this.repo = repo; this.tasks = tasks; this.access = access; this.cloudinary = cloudinary;
        this.taskRepo = taskRepo;
    }
    public String downloadUrl(User me, String id, boolean inline) {
        TaskAttachment a = repo.findById(id)
                .orElseThrow(() -> new NoSuchElementException("File not found"));
        list(me, a.getTaskId());   // throws if this person may not see the task

        String name = a.getFileName() == null ? "" : a.getFileName();
        String ext = name.contains(".") ? name.substring(name.lastIndexOf('.') + 1).toLowerCase() : "";
        String format = "raw".equals(a.getResourceType()) ? "" : ext;

        try {
            return cloudinary.privateDownload(a.getPublicId(), format, ObjectUtils.asMap(
                    "resource_type", a.getResourceType(),
                    "type", "upload",                    // <-- add this line
                    "attachment", !inline,
                    "expires_at", System.currentTimeMillis() / 1000 + 300));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public TaskAttachment upload(User me, String taskId, MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) throw new IllegalArgumentException("Choose a file");
        if (file.getSize() > MAX_BYTES) throw new IllegalArgumentException("File too large (max 50 MB)");

        String name = Optional.ofNullable(file.getOriginalFilename()).orElse("file").replaceAll("[\\r\\n]+", " ");
        String ext = name.contains(".") ? name.substring(name.lastIndexOf('.') + 1).toLowerCase() : "";
        if (!ALLOWED_EXT.contains(ext)) throw new IllegalArgumentException("File type ." + ext + " is not allowed");

        Task task = tasks.list(me, null, null).stream()
                .filter(t -> t.getId().equals(taskId)).findFirst()
                .orElseThrow(() -> new NoSuchElementException("Task not found"));

        boolean assignee = me.getId().equals(task.getAssigneeId());
        if (!assignee && !access.isAdmin(me) && access.managedDepartment(me) == null)
            throw new AccessDeniedException("Only the assignee can upload proof for this task");

        Map<?, ?> res = cloudinary.uploader().upload(file.getBytes(), ObjectUtils.asMap(
                "resource_type", "auto", "folder", "gdgc/task-proof"));

        TaskAttachment a = new TaskAttachment();
        a.setTaskId(taskId);
        a.setUploaderId(me.getId());
        a.setFileName(name);
        a.setMimeType(file.getContentType());
        a.setSize(file.getSize());
        a.setUrl((String) res.get("secure_url"));
        a.setPublicId((String) res.get("public_id"));
        a.setResourceType((String) res.get("resource_type"));
        a = repo.save(a);

        tasks.markDone(taskId);            // automatic completion
        return a;
    }

    public List<TaskAttachment> list(User me, String taskId) {
        boolean visible = tasks.list(me, null, null).stream().anyMatch(t -> t.getId().equals(taskId));
        if (!visible) throw new AccessDeniedException("Task not available to you");
        return repo.findByTaskId(taskId);
    }

    public boolean hasProof(String taskId) { return repo.existsByTaskId(taskId); }

    /** Admin only; the route is under /admin/**, this check is a second lock. */
    public void adminDelete(User me, String id) throws IOException {
        if (!access.isAdmin(me)) throw new AccessDeniedException("Only an admin can remove uploads");
        TaskAttachment a = repo.findById(id).orElseThrow(() -> new NoSuchElementException("File not found"));
        cloudinary.uploader().destroy(a.getPublicId(), ObjectUtils.asMap("resource_type", a.getResourceType()));
        repo.delete(a);
    }

}