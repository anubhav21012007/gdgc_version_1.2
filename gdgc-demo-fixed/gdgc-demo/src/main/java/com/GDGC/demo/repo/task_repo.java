package com.GDGC.demo.repo;

import com.GDGC.demo.entity.Task;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface task_repo extends MongoRepository<Task, String> {

    List<Task> findByAssigneeId(String assigneeId);

    List<Task> findByDepartmentId(String departmentId);

    void deleteByAssigneeId(String assigneeId);

    void deleteByDepartmentId(String departmentId);

}
