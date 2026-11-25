package com.GDGC.demo.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;

import java.time.Instant;

/**
 * The ONE official GDGC Gmail account used to send every email.
 * Stored as a single row with id "main". The app password is stored encrypted
 * (AES-GCM, see SecretBox) and is never sent back to the browser.
 */
@Entity
@Table(name = "email_settings")
@Data
public class EmailSettings {

    public static final String MAIN_ID = "main";

    @Id
    @Column(name = "id", length = 50)
    private String id = MAIN_ID;

    @Column(name = "address")
    private String address;            // e.g. gdgc.itmgoi@gmail.com

    @Column(name = "from_name")
    private String fromName;           // shown as the sender name, e.g. "GDGC ITM GOI"

    @Column(name = "encrypted_password", columnDefinition = "text")
    private String encryptedPassword;  // Gmail app password, encrypted

    @Column(name = "site_url", columnDefinition = "text")
    private String siteUrl;            // default link for the buttons in the templates

    @Column(name = "updated_at")
    private Instant updatedAt;

    @Column(name = "updated_by")
    private String updatedBy;
}
