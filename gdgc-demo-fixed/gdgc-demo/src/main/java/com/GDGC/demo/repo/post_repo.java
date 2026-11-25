package com.GDGC.demo.repo;

import com.GDGC.demo.entity.Post;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

public interface post_repo extends JpaRepository<Post, String> {

    // PostgreSQL has no "natural order" like MongoDB, so lists are sorted explicitly (oldest first).
    @Override
    @Query("select p from Post p order by p.createdAt, p.id")
    List<Post> findAll();

    @Query("select p from Post p where p.departmentId = :departmentId order by p.createdAt, p.id")
    List<Post> findByDepartmentId(@Param("departmentId") String departmentId);

    // derived delete queries need a transaction in JPA
    @Transactional
    void deleteByDepartmentId(String departmentId);
}
