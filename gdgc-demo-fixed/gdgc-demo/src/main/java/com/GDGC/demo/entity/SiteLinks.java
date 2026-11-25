package com.GDGC.demo.entity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.Table;
import lombok.Data;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The public links shown on the landing page (Instagram, LinkedIn, join form, ...).
 * One row with id "main" (the links themselves are in site_link_items). Admins edit it from the dashboard.
 */
@Entity
@Table(name = "site_links")
@Data
public class SiteLinks {

    public static final String MAIN_ID = "main";

    @Id
    @Column(name = "id", length = 50)
    private String id = MAIN_ID;

    // key -> url, e.g. "instagram" -> "https://instagram.com/gdgc"
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "site_link_items", joinColumns = @JoinColumn(name = "site_links_id"))
    @MapKeyColumn(name = "link_key")
    @Column(name = "url", columnDefinition = "text")
    private Map<String, String> links = new LinkedHashMap<>();

    @Column(name = "updated_at")
    private Instant updatedAt;

    @Column(name = "updated_by")
    private String updatedBy;
}
