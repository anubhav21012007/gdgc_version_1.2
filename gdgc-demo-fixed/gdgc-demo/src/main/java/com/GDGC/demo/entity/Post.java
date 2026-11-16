package com.GDGC.demo.entity;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/** A department announcement. Everyone in the department can read it. */
@Document(collection = "posts")
@Data
public class Post {

    @Id
    private String id;

    @Indexed
    private String departmentId;

    private String title;
    private String body;
    private String authorId;
    private Instant createdAt;
}
