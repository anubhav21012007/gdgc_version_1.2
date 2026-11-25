package com.GDGC.demo.entity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import lombok.Data;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** One row per "Send" click: who sent what to how many people, and how it went. */
@Entity
@Table(name = "email_log")
@Data
public class EmailLog {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", length = 36)
    private String id;

    @Column(name = "sent_by_id", length = 36)
    private String sentById;

    @Column(name = "sent_by_name")
    private String sentByName;

    @Column(name = "template_id")
    private String templateId;

    @Column(name = "subject", columnDefinition = "text")
    private String subject;

    @Column(name = "audience")
    private String audience;        // human readable, e.g. "Everyone" or "Tech department"

    @Column(name = "department_id")
    private String departmentId;

    @Column(name = "total")
    private int total;              // people we tried to email

    @Column(name = "sent")
    private int sent;

    @Column(name = "failed")
    private int failed;

    @Column(name = "skipped")
    private int skipped;            // no email address / not active

    @Column(name = "status", length = 20)
    private String status;          // RUNNING, DONE, FAILED

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "email_log_errors", joinColumns = @JoinColumn(name = "email_log_id"))
    @OrderColumn(name = "position")
    @Column(name = "error", columnDefinition = "text")
    private List<String> errors = new ArrayList<>();

    @Column(name = "created_at")
    private Instant createdAt;

    @Column(name = "finished_at")
    private Instant finishedAt;
}
