package com.GDGC.demo.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "task_attachments")
public class TaskAttachment {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", length = 36)
    private String id;

    @Column(name = "task_id", length = 36) private String taskId;
    @Column(name = "uploader_id", length = 36) private String uploaderId;
    @Column(name = "file_name") private String fileName;
    @Column(name = "mime_type") private String mimeType;
    @Column(name = "url", columnDefinition = "text") private String url;
    @Column(name = "public_id", columnDefinition = "text") private String publicId;
    @Column(name = "resource_type") private String resourceType;
    @Column(name = "size_bytes") private long size;
    @Column(name = "uploaded_at") private Instant uploadedAt = Instant.now();

    public String getId() { return id; }
    public String getTaskId() { return taskId; }
    public void setTaskId(String v) { taskId = v; }
    public String getUploaderId() { return uploaderId; }
    public void setUploaderId(String v) { uploaderId = v; }
    public String getFileName() { return fileName; }
    public void setFileName(String v) { fileName = v; }
    public String getMimeType() { return mimeType; }
    public void setMimeType(String v) { mimeType = v; }
    public String getUrl() { return url; }
    public void setUrl(String v) { url = v; }
    public String getPublicId() { return publicId; }
    public void setPublicId(String v) { publicId = v; }
    public String getResourceType() { return resourceType; }
    public void setResourceType(String v) { resourceType = v; }
    public long getSize() { return size; }
    public void setSize(long v) { size = v; }
    public Instant getUploadedAt() { return uploadedAt; }
}
