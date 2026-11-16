package com.GDGC.demo.entity;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/**
 * A GDGC department (Tech, Design, PR...).
 * Members are found through User.departmentId, so there is no second list to keep in sync.
 */
@Document(collection = "department")
@Data
public class Department {

    @Id
    private String id;

    private String name;
    private String description;

    // User.id of the department head (null = no head yet)
    private String headUserId;

    private Instant createdAt;
}
