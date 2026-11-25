package com.GDGC.demo.repo;

import com.GDGC.demo.entity.Department;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface department_repo extends JpaRepository<Department, String> {

    // PostgreSQL has no "natural order" like MongoDB, so lists are sorted explicitly (oldest first).
    @Override
    @Query("select d from Department d order by d.createdAt, d.id")
    List<Department> findAll();

    Optional<Department> findByNameIgnoreCase(String name);

    Optional<Department> findByHeadUserId(String headUserId);
}
