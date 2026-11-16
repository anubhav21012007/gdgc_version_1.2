package com.GDGC.demo.entity;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The public links shown on the landing page (Instagram, LinkedIn, join form, ...).
 * One document with id "main". Admins edit it from the dashboard.
 */
@Document(collection = "site_links")
@Data
public class SiteLinks {

    public static final String MAIN_ID = "main";

    @Id
    private String id = MAIN_ID;

    // key -> url, e.g. "instagram" -> "https://instagram.com/gdgc"
    private Map<String, String> links = new LinkedHashMap<>();

    private Instant updatedAt;
    private String updatedBy;
}
