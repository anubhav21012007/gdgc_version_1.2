package com.GDGC.demo.repo;

import com.GDGC.demo.entity.Department;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface department_repo extends MongoRepository<Department, String> {

    Optional<Department> findByNameIgnoreCase(String name);

    Optional<Department> findByHeadUserId(String headUserId);
}
