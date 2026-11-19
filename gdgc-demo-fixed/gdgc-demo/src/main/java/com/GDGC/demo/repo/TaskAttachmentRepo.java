package com.GDGC.demo.repo;

import com.GDGC.demo.entity.TaskAttachment;
import org.springframework.data.mongodb.repository.MongoRepository;
import java.util.List;

public interface TaskAttachmentRepo extends MongoRepository<TaskAttachment, String> {
    List<TaskAttachment> findByTaskId(String taskId);
    boolean existsByTaskId(String taskId);
}