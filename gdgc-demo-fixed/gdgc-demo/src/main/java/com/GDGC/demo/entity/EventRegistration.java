package com.GDGC.demo.entity;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/**
 * One person registered for one event from the public website.
 * emailKey / rollKey are the normalised versions used to stop the same person registering twice.
 */
@Document(collection = "event_registrations")
@CompoundIndex(name = "event_email_uq", def = "{'eventId': 1, 'emailKey': 1}", unique = true)
@CompoundIndex(name = "event_roll_uq", def = "{'eventId': 1, 'rollKey': 1}", unique = true)
@Data
public class EventRegistration {

    @Id
    private String id;

    @Indexed
    private String eventId;
    private String eventTitle;

    private String fullName;
    private String email;
    private String phone;
    private String rollNo;
    private String branch;
    private String year;
    private String section;

    private String emailKey;
    private String rollKey;
    private Instant createdAt;
}
