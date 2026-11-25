package com.GDGC.demo.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * One row per training file used by the dashboard assistant "Om".
 * name = "intents" or "knowledge", content = the XML text.
 * Only these two XML files are stored here. No member data, passwords or any other confidential field.
 */
@Entity
@Table(name = "assistant_file")
public class AssistantFile {

    @Id
    @Column(name = "name")
    private String name;

    @Column(name = "content", columnDefinition = "text")
    private String content;

    @Column(name = "updated_at")
    private Instant updatedAt;

    @Column(name = "updated_by")
    private String updatedBy;

    protected AssistantFile() { }   // required by JPA

    public AssistantFile(String name, String content, String updatedBy) {
        this.name = name;
        this.content = content;
        this.updatedBy = updatedBy;
        this.updatedAt = Instant.now();
    }

    public String getName() { return name; }
    public String getContent() { return content; }
    public Instant getUpdatedAt() { return updatedAt; }
    public String getUpdatedBy() { return updatedBy; }

    public void update(String content, String updatedBy) {
        this.content = content;
        this.updatedBy = updatedBy;
        this.updatedAt = Instant.now();
    }
}
