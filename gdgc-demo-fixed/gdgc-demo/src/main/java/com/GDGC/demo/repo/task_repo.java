package com.GDGC.demo.repo;

import com.GDGC.demo.entity.Task;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

public interface task_repo extends JpaRepository<Task, String> {

    // PostgreSQL has no "natural order" like MongoDB, so lists are sorted explicitly (oldest first).
    @Override
    @Query("select t from Task t order by t.createdAt, t.id")
    List<Task> findAll();

    @Query("select t from Task t where t.assigneeId = :assigneeId order by t.createdAt, t.id")
    List<Task> findByAssigneeId(@Param("assigneeId") String assigneeId);

    @Query("select t from Task t where t.departmentId = :departmentId order by t.createdAt, t.id")
    List<Task> findByDepartmentId(@Param("departmentId") String departmentId);

    // derived delete queries need a transaction in JPA
    @Transactional
    void deleteByAssigneeId(String assigneeId);

    @Transactional
    void deleteByDepartmentId(String departmentId);

}
