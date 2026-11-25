package com.GDGC.demo.entity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Data;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * One registration for one event from the public website.
 *
 * Individual registration:
 *   - registrationType = "individual"
 *   - fullName, email, phone, rollNo, branch, year, section are filled
 *   - teamName is null and members is empty
 *   - emailKey / rollKey are used to prevent duplicate individual sign-ups
 *
 * Team registration:
 *   - registrationType = "team"
 *   - teamName is filled (unique per event)
 *   - members holds each member's name + rollNo + email (own table event_registration_members)
 *   - fullName, email, rollNo etc. hold the LEADER's details
 *   - emailKey / rollKey are still stored (leader's) for the unique constraints
 */
@Entity
@Table(name = "event_registrations",
        indexes = @Index(name = "idx_event_registrations_event", columnList = "event_id"),
        uniqueConstraints = {
                @UniqueConstraint(name = "event_email_uq", columnNames = {"event_id", "email_key"}),
                @UniqueConstraint(name = "event_roll_uq", columnNames = {"event_id", "roll_key"}),
                @UniqueConstraint(name = "event_team_uq", columnNames = {"event_id", "team_name"})
        })
@Data
public class EventRegistration {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", length = 36)
    private String id;

    @Column(name = "event_id", nullable = false, length = 36)
    private String eventId;

    @Column(name = "event_title")
    private String eventTitle;

    // "individual" or "team"
    @Column(name = "registration_type", length = 20)
    private String registrationType;

    // ---- Individual fields (also used for the team leader) ----
    @Column(name = "full_name")
    private String fullName;

    @Column(name = "email")
    private String email;

    @Column(name = "phone")
    private String phone;

    @Column(name = "roll_no")
    private String rollNo;

    @Column(name = "branch")
    private String branch;

    @Column(name = "study_year")
    private String year;

    @Column(name = "section")
    private String section;

    // ---- Team-only fields ----
    @Column(name = "team_name")
    private String teamName;           // unique per event (NULL for individuals, NULLs never clash)

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "event_registration_members",
            joinColumns = @JoinColumn(name = "registration_id"))
    @OrderColumn(name = "position")
    private List<TeamMember> members = new ArrayList<>();   // all team members including the leader

    // ---- Duplicate-check keys ----
    @Column(name = "email_key", nullable = false)
    private String emailKey;   // email.toLowerCase()

    @Column(name = "roll_key", nullable = false)
    private String rollKey;    // rollNo stripped of spaces, uppercased

    @Column(name = "created_at")
    private Instant createdAt;

    /** One member of a team registration. */
    @Embeddable
    @Data
    public static class TeamMember {
        @Column(name = "roll_no")
        private String rollNo;
        @Column(name = "email")
        private String email;
        @Column(name = "member_name")
        private String name;   // optional - nice to have in the CSV export
    }
}
