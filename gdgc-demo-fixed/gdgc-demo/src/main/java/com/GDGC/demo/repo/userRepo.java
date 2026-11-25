package com.GDGC.demo.repo;

import com.GDGC.demo.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface userRepo extends JpaRepository<User, String> {

    // PostgreSQL has no "natural order" like MongoDB, so lists are sorted explicitly (oldest first).
    @Override
    @Query("select u from User u order by u.createdAt, u.id")
    List<User> findAll();

    User findByUsername(String username);

    @Query("select u from User u where u.departmentId = :departmentId order by u.createdAt, u.id")
    List<User> findByDepartmentId(@Param("departmentId") String departmentId);

    @Query("select count(u) from User u join u.roles r where r = :role")
    long countWithRole(@Param("role") String role);

    // true if any user has this role (e.g. "ADMIN") in their roles list
    default boolean hasRole(String role) {
        return countWithRole(role) > 0;
    }
}
