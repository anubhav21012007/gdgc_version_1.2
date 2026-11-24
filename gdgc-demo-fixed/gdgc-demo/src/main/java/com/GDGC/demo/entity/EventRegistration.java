//package com.GDGC.demo.entity;
//
//import lombok.Data;
//import org.springframework.data.annotation.Id;
//import org.springframework.data.mongodb.core.index.CompoundIndex;
//import org.springframework.data.mongodb.core.index.Indexed;
//import org.springframework.data.mongodb.core.mapping.Document;
//
//import java.time.Instant;
//
///**
// * One person registered for one event from the public website.
// * emailKey / rollKey are the normalised versions used to stop the same person registering twice.
// */
//@Document(collection = "event_registrations")
//@CompoundIndex(name = "event_email_uq", def = "{'eventId': 1, 'emailKey': 1}", unique = true)
//@CompoundIndex(name = "event_roll_uq", def = "{'eventId': 1, 'rollKey': 1}", unique = true)
//@Data
//public class EventRegistration {
//
//    @Id
//    private String id;
//
//    @Indexed
//    private String eventId;
//    private String eventTitle;
//
//    private String fullName;
//    private String email;
//    private String phone;
//    private String rollNo;
//    private String branch;
//    private String year;
//    private String section;
//
//    private String emailKey;
//    private String rollKey;
//    private Instant createdAt;
//}


package com.GDGC.demo.entity;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.List;

/**
 * One registration for one event from the public website.
 *
 * Individual registration:
 *   - registrationType = "individual"
 *   - fullName, email, phone, rollNo, branch, year, section are filled
 *   - teamName and members are null
 *   - emailKey / rollKey are used to prevent duplicate individual sign-ups
 *
 * Team registration:
 *   - registrationType = "team"
 *   - teamName is filled (unique per event)
 *   - members list contains each member's rollNo + email
 *   - fullName, email, rollNo etc. hold the LEADER's details
 *   - emailKey / rollKey are still stored (leader's) for the unique index
 */
@Document(collection = "event_registrations")
@CompoundIndexes({
        @CompoundIndex(name = "event_email_uq",  def = "{'eventId': 1, 'emailKey': 1}",  unique = true),
        @CompoundIndex(name = "event_roll_uq",   def = "{'eventId': 1, 'rollKey': 1}",   unique = true),
        @CompoundIndex(name = "event_team_uq",   def = "{'eventId': 1, 'teamName': 1}",  unique = true, sparse = true)
})
@Data
public class EventRegistration {

    @Id
    private String id;

    @Indexed
    private String eventId;
    private String eventTitle;

    // "individual" or "team"
    private String registrationType;

    // ── Individual fields (also used for team leader) ──────────────────────
    private String fullName;
    private String email;
    private String phone;
    private String rollNo;
    private String branch;
    private String year;
    private String section;

    // ── Team-only fields ────────────────────────────────────────────────────
    private String teamName;           // unique per event (enforced by compound index above)
    private List<TeamMember> members;  // all team members including the leader

    // ── Duplicate-check keys ────────────────────────────────────────────────
    private String emailKey;   // email.toLowerCase()
    private String rollKey;    // rollNo stripped of spaces, uppercased

    private Instant createdAt;

    // ── Inner class: one member in a team registration ───────────────────────
    @Data
    public static class TeamMember {
        private String rollNo;
        private String email;
        private String name;   // optional — nice to have in the CSV export
    }
}