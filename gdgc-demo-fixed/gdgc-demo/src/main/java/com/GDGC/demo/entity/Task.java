package com.GDGC.demo.entity;

import com.GDGC.demo.enums.TaskStatus;
import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.time.LocalDate;

@Document(collection = "tasks")
@Data
public class Task {

    @Id
    private String id;

    private String title;
    private String description;

    @Indexed
    private String assigneeId;

    @Indexed
    private String departmentId;

    private String assignedById;

    private TaskStatus status = TaskStatus.TODO;
    private int progress = 0;          // 0..100

    private LocalDate dueDate;

    private Instant createdAt;
    private Instant updatedAt;
    private Instant completedAt;
}
