package com.GDGC.demo.entity;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** One row per "Send" click: who sent what to how many people, and how it went. */
@Document(collection = "email_log")
@Data
public class EmailLog {

    @Id
    private String id;

    private String sentById;
    private String sentByName;
    private String templateId;
    private String subject;
    private String audience;        // human readable, e.g. "Everyone" or "Tech department"
    private String departmentId;

    private int total;              // people we tried to email
    private int sent;
    private int failed;
    private int skipped;            // no email address / not active

    private String status;          // RUNNING, DONE, FAILED
    private List<String> errors = new ArrayList<>();

    private Instant createdAt;
    private Instant finishedAt;
}
