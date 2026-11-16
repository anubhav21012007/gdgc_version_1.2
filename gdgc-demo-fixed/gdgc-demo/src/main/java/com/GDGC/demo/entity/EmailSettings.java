package com.GDGC.demo.entity;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/**
 * The ONE official GDGC Gmail account used to send every email.
 * Stored as a single document with id "main". The app password is stored encrypted
 * (AES-GCM, see SecretBox) and is never sent back to the browser.
 */
@Document(collection = "email_settings")
@Data
public class EmailSettings {

    public static final String MAIN_ID = "main";

    @Id
    private String id = MAIN_ID;

    private String address;            // e.g. gdgc.itmgoi@gmail.com
    private String fromName;           // shown as the sender name, e.g. "GDGC ITM GOI"
    private String encryptedPassword;  // Gmail app password, encrypted
    private String siteUrl;            // default link for the buttons in the templates

    private Instant updatedAt;
    private String updatedBy;
}
