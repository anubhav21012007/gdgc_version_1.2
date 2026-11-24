package com.GDGC.demo.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/**
 * One MongoDB document per training file used by the dashboard assistant "Om".
 * name = "intents" or "knowledge", content = the XML text.
 * Only these two XML files are stored here. No member data, passwords or any other confidential field.
 */
@Document(collection = "assistant_file")
public class AssistantFile {

    @Id
    private String name;

    private String content;

    private Instant updatedAt;

    private String updatedBy;

    protected AssistantFile() { }   // required by Spring Data (object mapping)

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
