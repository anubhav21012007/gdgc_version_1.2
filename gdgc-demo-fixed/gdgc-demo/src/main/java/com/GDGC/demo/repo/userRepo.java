package com.GDGC.demo.repo;

import com.GDGC.demo.entity.User;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.util.List;

public interface userRepo extends MongoRepository<User, String> {

    User findByUsername(String username);

    List<User> findByDepartmentId(String departmentId);

    // true if any user has this role (e.g. "ADMIN") in their roles array
    @Query(value = "{ 'roles': ?0 }", exists = true)
    boolean hasRole(String role);
}
