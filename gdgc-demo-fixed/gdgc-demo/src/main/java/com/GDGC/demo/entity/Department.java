package com.GDGC.demo.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;

import java.time.Instant;

/**
 * A GDGC department (Tech, Design, PR...).
 * Members are found through User.departmentId, so there is no second list to keep in sync.
 */
@Entity
@Table(name = "department")
@Data
public class Department {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", length = 36)
    private String id;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "description", columnDefinition = "text")
    private String description;

    // User.id of the department head (null = no head yet)
    @Column(name = "head_user_id", length = 36)
    private String headUserId;

    @Column(name = "created_at")
    private Instant createdAt;
}
