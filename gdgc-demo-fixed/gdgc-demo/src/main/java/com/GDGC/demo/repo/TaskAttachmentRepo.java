package com.GDGC.demo.repo;

import com.GDGC.demo.entity.TaskAttachment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TaskAttachmentRepo extends JpaRepository<TaskAttachment, String> {
    List<TaskAttachment> findByTaskId(String taskId);
    boolean existsByTaskId(String taskId);
}
