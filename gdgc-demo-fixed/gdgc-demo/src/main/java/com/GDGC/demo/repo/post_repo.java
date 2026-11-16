package com.GDGC.demo.repo;

import com.GDGC.demo.entity.Post;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface post_repo extends MongoRepository<Post, String> {

    List<Post> findByDepartmentId(String departmentId);

    void deleteByDepartmentId(String departmentId);
}
