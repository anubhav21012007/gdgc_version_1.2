package com.GDGC.demo.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import java.time.Instant;

@Document("task_attachments")
public class TaskAttachment {
    @Id private String id;
    private String taskId, uploaderId, fileName, mimeType, url, publicId, resourceType;
    private long size;
    private Instant uploadedAt = Instant.now();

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
