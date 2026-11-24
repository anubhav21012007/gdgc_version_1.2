//package com.GDGC.demo.service;
//
//import com.GDGC.demo.entity.EventRegistration;
//import com.GDGC.demo.entity.ImgMetaData;
//import com.GDGC.demo.entity.User;
//import com.GDGC.demo.repo.EventRegistrationRepo;
//import com.GDGC.demo.repo.ImageMetaData_repo;
//import org.bson.types.ObjectId;
//import org.springframework.dao.DuplicateKeyException;
//import org.springframework.security.access.AccessDeniedException;
//import org.springframework.stereotype.Service;
//
//import java.time.Instant;
//import java.time.LocalDate;
//import java.time.LocalDateTime;
//import java.time.ZoneId;
//import java.time.ZonedDateTime;
//import java.time.format.DateTimeParseException;
//import java.util.ArrayDeque;
//import java.util.ArrayList;
//import java.util.Deque;
//import java.util.LinkedHashMap;
//import java.util.List;
//import java.util.Map;
//import java.util.NoSuchElementException;
//import java.util.concurrent.ConcurrentHashMap;
//import java.util.regex.Pattern;
//
///**
// * Event registrations made on the public website.
// *  - anyone can register for an event that is still open (POST /public/events/{id}/register)
// *  - Admin, Head, Co-Head and Lead can see them in the dashboard and export them (CSV)
// *  - only the Admin can delete one
// */
//@Service
//public class RegistrationService {
//
//    /** Thrown for "already registered" so the API can answer 409. */
//    public static class Duplicate extends RuntimeException {
//        public Duplicate(String m) { super(m); }
//    }
//
//    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
//    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$");
//    private static final Pattern PHONE = Pattern.compile("^[+0-9][0-9 \\-]{6,17}$");
//
//    private final EventRegistrationRepo repo;
//    private final ImageMetaData_repo images;
//    private final AccessService access;
//
//    // very small in-memory limit per client address: 40 sign-ups per 10 minutes (a college Wi-Fi shares one address)
//    private final Map<String, Deque<Long>> hits = new ConcurrentHashMap<>();
//
//    public RegistrationService(EventRegistrationRepo repo, ImageMetaData_repo images, AccessService access) {
//        this.repo = repo;
//        this.images = images;
//        this.access = access;
//    }
//
//    // ------------------------------------------------------------------ public sign-up
//
//    public Map<String, Object> register(String eventId, Map<String, String> body, String clientIp) {
//        throttle(clientIp);
//        ImgMetaData ev = findEvent(eventId);
//        if (isClosed(ev)) throw new IllegalArgumentException("Registration for this event has closed.");
//
//        String name = clean(body.get("fullName"), 80);
//        String email = clean(body.get("email"), 120);
//        String phone = clean(body.get("phone"), 18);
//        String roll = clean(body.get("rollNo"), 30);
//        String branch = clean(body.get("branch"), 60);
//        String year = clean(body.get("year"), 30);
//        String section = clean(body.get("section"), 12);
//
//        if (name.length() < 2) throw new IllegalArgumentException("Please enter your full name.");
//        if (!EMAIL.matcher(email).matches()) throw new IllegalArgumentException("Please enter a valid email address.");
//        if (roll.isEmpty()) throw new IllegalArgumentException("Please enter your roll number.");
//        if (branch.isEmpty()) throw new IllegalArgumentException("Please enter your branch.");
//        if (year.isEmpty()) throw new IllegalArgumentException("Please choose your year.");
//        if (!phone.isEmpty() && !PHONE.matcher(phone).matches()) throw new IllegalArgumentException("Please enter a valid phone number or leave it empty.");
//
//        String emailKey = email.toLowerCase();
//        String rollKey = roll.replaceAll("\\s+", "").toUpperCase();
//        if (repo.existsByEventIdAndEmailKey(eventId, emailKey))
//            throw new Duplicate("This email is already registered for this event.");
//        if (repo.existsByEventIdAndRollKey(eventId, rollKey))
//            throw new Duplicate("This roll number is already registered for this event.");
//
//        EventRegistration r = new EventRegistration();
//        r.setEventId(eventId);
//        r.setEventTitle(ev.headline() == null ? "Event" : ev.headline());
//        r.setFullName(name);
//        r.setEmail(email);
//        r.setPhone(phone.isEmpty() ? null : phone);
//        r.setRollNo(roll);
//        r.setBranch(branch);
//        r.setYear(year);
//        r.setSection(section.isEmpty() ? null : section);
//        r.setEmailKey(emailKey);
//        r.setRollKey(rollKey);
//        r.setCreatedAt(Instant.now());
//        try {
//            repo.save(r);
//        } catch (DuplicateKeyException e) {
//            throw new Duplicate("You are already registered for this event.");
//        }
//        Map<String, Object> out = new LinkedHashMap<>();
//        out.put("ok", true);
//        out.put("eventTitle", r.getEventTitle());
//        out.put("message", "You are registered for " + r.getEventTitle() + ".");
//        return out;
//    }
//
//    // ------------------------------------------------------------------ core team panel
//
//    public boolean canView(User u) {
//        if (access.isAdmin(u)) return true;
//        String p = access.position(u);
//        return "HEAD".equals(p) || "COHEAD".equals(p) || "LEAD".equals(p);
//    }
//
//    private void requireViewer(User u) {
//        if (!canView(u)) throw new AccessDeniedException("Only the core team can see event registrations");
//    }
//
//    public List<Map<String, Object>> list(User u, String eventId) {
//        requireViewer(u);
//        List<EventRegistration> rows = (eventId == null || eventId.isBlank())
//                ? repo.findAllByOrderByCreatedAtDesc() : repo.findByEventIdOrderByCreatedAtDesc(eventId);
//        List<Map<String, Object>> out = new ArrayList<>();
//        for (EventRegistration r : rows) out.add(view(r));
//        return out;
//    }
//
//    /** Every event on the website with how many people registered, for the dashboard's first page. */
//    public List<Map<String, Object>> events(User u) {
//        requireViewer(u);
//        List<Map<String, Object>> out = new ArrayList<>();
//        for (ImgMetaData ev : images.findAll()) {
//            if (ev.type() == null || !ev.type().equalsIgnoreCase("event")) continue;
//            Map<String, Object> m = new LinkedHashMap<>(com.GDGC.demo.controller.Imgcontroller.view(ev));
//            m.put("registrations", repo.countByEventId(String.valueOf(m.get("id"))));
//            out.add(m);
//        }
//        return out;
//    }
//
//    public String csv(User u, String eventId) {
//        requireViewer(u);
//        List<EventRegistration> rows = (eventId == null || eventId.isBlank())
//                ? repo.findAllByOrderByCreatedAtDesc() : repo.findByEventIdOrderByCreatedAtDesc(eventId);
//        StringBuilder sb = new StringBuilder("﻿Event,Name,Email,Phone,Roll no,Branch,Year,Section,Registered at\r\n");
//        for (EventRegistration r : rows) {
//            sb.append(cell(r.getEventTitle())).append(',').append(cell(r.getFullName())).append(',')
//              .append(cell(r.getEmail())).append(',').append(cell(r.getPhone())).append(',')
//              .append(cell(r.getRollNo())).append(',').append(cell(r.getBranch())).append(',')
//              .append(cell(r.getYear())).append(',').append(cell(r.getSection())).append(',')
//              .append(cell(r.getCreatedAt() == null ? "" : r.getCreatedAt().toString())).append("\r\n");
//        }
//        return sb.toString();
//    }
//
//    public void delete(User u, String id) {
//        if (!access.isAdmin(u)) throw new AccessDeniedException("Only an admin can delete a registration");
//        if (!repo.existsById(id)) throw new NoSuchElementException("Registration not found");
//        repo.deleteById(id);
//    }
//
//    // ------------------------------------------------------------------ helpers
//
//    private Map<String, Object> view(EventRegistration r) {
//        Map<String, Object> m = new LinkedHashMap<>();
//        m.put("id", r.getId());
//        m.put("eventId", r.getEventId());
//        m.put("eventTitle", r.getEventTitle());
//        m.put("fullName", r.getFullName());
//        m.put("email", r.getEmail());
//        m.put("phone", r.getPhone());
//        m.put("rollNo", r.getRollNo());
//        m.put("branch", r.getBranch());
//        m.put("year", r.getYear());
//        m.put("section", r.getSection());
//        m.put("createdAt", r.getCreatedAt() == null ? null : r.getCreatedAt().toString());
//        return m;
//    }
//
//    private ImgMetaData findEvent(String eventId) {
//        if (eventId == null || !ObjectId.isValid(eventId)) throw new IllegalArgumentException("Unknown event.");
//        ImgMetaData ev = images.findById(new ObjectId(eventId)).orElseThrow(() -> new NoSuchElementException("Event not found."));
//        if (ev.type() == null || !ev.type().equalsIgnoreCase("event")) throw new NoSuchElementException("Event not found.");
//        return ev;
//    }
//
//    /** An event is closed once it has finished. Events without a date stay open. */
//    private boolean isClosed(ImgMetaData ev) {
//        Instant start = parse(ev.Startdate(), false), end = parse(ev.lastdate(), true);
//        Instant closeAt;
//        if (end != null) closeAt = end;
//        else if (start != null) closeAt = dateOnly(ev.Startdate()) ? parse(ev.Startdate(), true) : start.plusSeconds(3 * 3600);
//        else return false;
//        return closeAt.isBefore(Instant.now());
//    }
//
//    private static boolean dateOnly(String s) { return s != null && s.trim().matches("\\d{4}-\\d{2}-\\d{2}"); }
//
//    /** Accepts 2026-11-15, 2026-11-15T10:00 (India time) or a full ISO instant. endOfDay: date-only means the end of that day. */
//    private static Instant parse(String v, boolean endOfDay) {
//        if (v == null || v.isBlank()) return null;
//        String s = v.trim();
//        try {
//            if (dateOnly(s)) {
//                LocalDate d = LocalDate.parse(s);
//                return (endOfDay ? d.plusDays(1).atStartOfDay(IST).minusSeconds(1) : d.atStartOfDay(IST)).toInstant();
//            }
//            if (s.matches("\\d{4}-\\d{2}-\\d{2}[T ]\\d{1,2}:\\d{2}(:\\d{2})?"))
//                return LocalDateTime.parse(s.replace(' ', 'T')).atZone(IST).toInstant();
//            return ZonedDateTime.parse(s).toInstant();
//        } catch (DateTimeParseException e) {
//            try { return Instant.parse(s); } catch (DateTimeParseException e2) { return null; }
//        }
//    }
//
//    private void throttle(String ip) {
//        long now = System.currentTimeMillis();
//        Deque<Long> q = hits.computeIfAbsent(ip == null ? "?" : ip, k -> new ArrayDeque<>());
//        synchronized (q) {
//            while (!q.isEmpty() && now - q.peekFirst() > 600_000) q.pollFirst();
//            if (q.size() >= 40) throw new IllegalArgumentException("Too many sign-ups from this connection. Please try again in a few minutes.");
//            q.addLast(now);
//        }
//        if (hits.size() > 5000) hits.clear();
//    }
//
//    /** Trim, collapse control characters, and cap the length. */
//    private static String clean(String s, int max) {
//        if (s == null) return "";
//        String t = s.replaceAll("[\\p{Cntrl}]", " ").trim();
//        return t.length() > max ? t.substring(0, max) : t;
//    }
//
//    /** CSV cell: quoted, and neutralised against spreadsheet formula injection. */
//    private static String cell(String v) {
//        String s = v == null ? "" : v.replace("\r", " ").replace("\n", " ");
//        if (!s.isEmpty() && "=+-@\t".indexOf(s.charAt(0)) >= 0) s = "'" + s;
//        return '"' + s.replace("\"", "\"\"") + '"';
//    }
//}


package com.GDGC.demo.service;

import com.GDGC.demo.entity.EventRegistration;
import com.GDGC.demo.entity.EventRegistration.TeamMember;
import com.GDGC.demo.entity.ImgMetaData;
import com.GDGC.demo.entity.User;
import com.GDGC.demo.repo.EventRegistrationRepo;
import com.GDGC.demo.repo.ImageMetaData_repo;
import org.bson.types.ObjectId;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * Event registrations made on the public website.
 *
 * Individual registration:
 *   POST /public/events/{id}/register  with fields: fullName, email, phone, rollNo, branch, year, section
 *
 * Team registration:
 *   POST /public/events/{id}/register  with fields: teamName,
 *        leaderName, leaderEmail, leaderPhone, leaderRoll, branch, year, section
 *        member2Roll, member2Email, member2Name  (and so on up to maxTeamSize)
 *
 *  - Admin, Head, Co-Head and Lead can see all registrations in the dashboard and export CSV
 *  - Only Admin can delete a registration
 */
@Service
public class RegistrationService {

    /** Thrown for "already registered" so the API can answer 409. */
    public static class Duplicate extends RuntimeException {
        public Duplicate(String m) { super(m); }
    }

    private static final ZoneId IST    = ZoneId.of("Asia/Kolkata");
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$");
    private static final Pattern PHONE = Pattern.compile("^[+0-9][0-9 \\-]{6,17}$");

    private final EventRegistrationRepo repo;
    private final ImageMetaData_repo    images;
    private final AccessService         access;

    // very small in-memory rate-limit per client address:
    // 40 sign-ups per 10 minutes (a college Wi-Fi shares one IP)
    private final Map<String, Deque<Long>> hits = new ConcurrentHashMap<>();

    public RegistrationService(EventRegistrationRepo repo, ImageMetaData_repo images, AccessService access) {
        this.repo   = repo;
        this.images = images;
        this.access = access;
    }

    // ------------------------------------------------------------------ public sign-up

    public Map<String, Object> register(String eventId, Map<String, String> body, String clientIp) {
        throttle(clientIp);
        ImgMetaData ev = findEvent(eventId);
        if (isClosed(ev)) throw new IllegalArgumentException("Registration for this event has closed.");

        // Decide individual vs team based on the event's registrationType field.
        // null or anything other than "team" is treated as individual.
        boolean isTeam = "team".equalsIgnoreCase(ev.registrationType());

        if (isTeam) {
            return registerTeam(eventId, ev, body);
        } else {
            return registerIndividual(eventId, ev, body);
        }
    }

    // ------------------------------------------------------------------ individual registration

    private Map<String, Object> registerIndividual(String eventId, ImgMetaData ev, Map<String, String> body) {
        String name    = clean(body.get("fullName"), 80);
        String email   = clean(body.get("email"),    120);
        String phone   = clean(body.get("phone"),    18);
        String roll    = clean(body.get("rollNo"),   30);
        String branch  = clean(body.get("branch"),   60);
        String year    = clean(body.get("year"),     30);
        String section = clean(body.get("section"),  12);

        if (name.length() < 2)                           throw new IllegalArgumentException("Please enter your full name.");
        if (!EMAIL.matcher(email).matches())             throw new IllegalArgumentException("Please enter a valid email address.");
        if (roll.isEmpty())                              throw new IllegalArgumentException("Please enter your roll number.");
        if (branch.isEmpty())                            throw new IllegalArgumentException("Please enter your branch.");
        if (year.isEmpty())                              throw new IllegalArgumentException("Please choose your year.");
        if (!phone.isEmpty() && !PHONE.matcher(phone).matches())
            throw new IllegalArgumentException("Please enter a valid phone number or leave it empty.");

        String emailKey = email.toLowerCase();
        String rollKey  = roll.replaceAll("\\s+", "").toUpperCase();

        if (repo.existsByEventIdAndEmailKey(eventId, emailKey))
            throw new Duplicate("This email is already registered for this event.");
        if (repo.existsByEventIdAndRollKey(eventId, rollKey))
            throw new Duplicate("This roll number is already registered for this event.");

        EventRegistration r = new EventRegistration();
        r.setEventId(eventId);
        r.setEventTitle(ev.headline() == null ? "Event" : ev.headline());
        r.setRegistrationType("individual");
        r.setFullName(name);
        r.setEmail(email);
        r.setPhone(phone.isEmpty() ? null : phone);
        r.setRollNo(roll);
        r.setBranch(branch);
        r.setYear(year);
        r.setSection(section.isEmpty() ? null : section);
        r.setEmailKey(emailKey);
        r.setRollKey(rollKey);
        r.setCreatedAt(Instant.now());

        try {
            repo.save(r);
        } catch (DuplicateKeyException e) {
            throw new Duplicate("You are already registered for this event.");
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("ok", true);
        out.put("eventTitle", r.getEventTitle());
        out.put("message", "You are registered for " + r.getEventTitle() + ".");
        return out;
    }

    // ------------------------------------------------------------------ team registration

    private Map<String, Object> registerTeam(String eventId, ImgMetaData ev, Map<String, String> body) {
        // ── Team info ──────────────────────────────────────────────────────
        String teamName = clean(body.get("teamName"), 80);
        if (teamName.isEmpty()) throw new IllegalArgumentException("Please enter a team name.");

        // ── Leader (member 1) ──────────────────────────────────────────────
        String leaderName  = clean(body.get("leaderName"),  80);
        String leaderEmail = clean(body.get("leaderEmail"), 120);
        String leaderPhone = clean(body.get("leaderPhone"), 18);
        String leaderRoll  = clean(body.get("leaderRoll"),  30);
        String branch      = clean(body.get("branch"),      60);
        String year        = clean(body.get("year"),        30);
        String section     = clean(body.get("section"),     12);

        if (leaderName.length() < 2)                              throw new IllegalArgumentException("Please enter the team leader's full name.");
        if (!EMAIL.matcher(leaderEmail).matches())                throw new IllegalArgumentException("Please enter a valid email for the team leader.");
        if (leaderRoll.isEmpty())                                 throw new IllegalArgumentException("Please enter the team leader's roll number.");
        if (branch.isEmpty())                                     throw new IllegalArgumentException("Please enter your branch.");
        if (year.isEmpty())                                       throw new IllegalArgumentException("Please choose your year.");
        if (!leaderPhone.isEmpty() && !PHONE.matcher(leaderPhone).matches())
            throw new IllegalArgumentException("Please enter a valid phone number for the leader or leave it empty.");

        // ── Duplicate checks ───────────────────────────────────────────────
        String leaderEmailKey = leaderEmail.toLowerCase();
        String leaderRollKey  = leaderRoll.replaceAll("\\s+", "").toUpperCase();

        if (repo.existsByEventIdAndTeamName(eventId, teamName))
            throw new Duplicate("A team with this name is already registered for this event.");
        if (repo.existsByEventIdAndEmailKey(eventId, leaderEmailKey))
            throw new Duplicate("The leader's email is already registered for this event.");
        if (repo.existsByEventIdAndRollKey(eventId, leaderRollKey))
            throw new Duplicate("The leader's roll number is already registered for this event.");

        // Also check existing team names (case-insensitive) and all members inside existing teams
        java.util.Set<String> existingEmails = new java.util.HashSet<>();
        java.util.Set<String> existingRolls  = new java.util.HashSet<>();
        for (EventRegistration prev : repo.findByEventIdOrderByCreatedAtDesc(eventId)) {
            if (prev.getTeamName() != null && prev.getTeamName().equalsIgnoreCase(teamName))
                throw new Duplicate("A team with this name is already registered for this event.");
            if (prev.getEmailKey() != null) existingEmails.add(prev.getEmailKey());
            if (prev.getRollKey()  != null) existingRolls.add(prev.getRollKey());
            if (prev.getMembers() != null) {
                for (TeamMember pm : prev.getMembers()) {
                    if (pm.getEmail()  != null) existingEmails.add(pm.getEmail().trim().toLowerCase());
                    if (pm.getRollNo() != null) existingRolls.add(pm.getRollNo().replaceAll("\\s+", "").toUpperCase());
                }
            }
        }
        if (existingEmails.contains(leaderEmailKey))
            throw new Duplicate("The leader's email is already registered for this event.");
        if (existingRolls.contains(leaderRollKey))
            throw new Duplicate("The leader's roll number is already registered for this event.");

        // ── Build members list ─────────────────────────────────────────────
        // Leader is always member 1; additional members come as member2*, member3*, etc.
        int maxSize = (ev.maxTeamSize() != null && ev.maxTeamSize() > 1) ? ev.maxTeamSize() : 5;

        List<TeamMember> members = new ArrayList<>();
        java.util.Set<String> teamEmails = new java.util.HashSet<>();
        java.util.Set<String> teamRolls  = new java.util.HashSet<>();
        teamEmails.add(leaderEmailKey);
        teamRolls.add(leaderRollKey);

        // Add leader as member 1
        TeamMember leader = new TeamMember();
        leader.setName(leaderName);
        leader.setEmail(leaderEmail);
        leader.setRollNo(leaderRoll);
        members.add(leader);

        // Additional members: member2, member3 … up to maxSize
        for (int i = 2; i <= maxSize; i++) {
            String mRoll  = clean(body.get("member" + i + "Roll"),  30);
            String mEmail = clean(body.get("member" + i + "Email"), 120);
            String mName  = clean(body.get("member" + i + "Name"),  80);

            // If both roll and email are empty, this slot was left blank — skip it
            if (mRoll.isEmpty() && mEmail.isEmpty()) continue;

            if (mRoll.isEmpty())
                throw new IllegalArgumentException("Please enter roll number for member " + i + ".");
            if (!EMAIL.matcher(mEmail).matches())
                throw new IllegalArgumentException("Please enter a valid email for member " + i + ".");

            String mEmailKey = mEmail.toLowerCase();
            String mRollKey  = mRoll.replaceAll("\\s+", "").toUpperCase();

            if (!teamEmails.add(mEmailKey))
                throw new IllegalArgumentException("Duplicate email in team: " + mEmail);
            if (!teamRolls.add(mRollKey))
                throw new IllegalArgumentException("Duplicate roll number in team: " + mRoll);

            if (existingEmails.contains(mEmailKey) || repo.existsByEventIdAndEmailKey(eventId, mEmailKey))
                throw new Duplicate("Member " + i + "'s email (" + mEmail + ") is already registered for this event.");
            if (existingRolls.contains(mRollKey) || repo.existsByEventIdAndRollKey(eventId, mRollKey))
                throw new Duplicate("Member " + i + "'s roll number (" + mRoll + ") is already registered for this event.");

            TeamMember m = new TeamMember();
            m.setName(mName.isEmpty() ? null : mName);
            m.setEmail(mEmail);
            m.setRollNo(mRoll);
            members.add(m);
        }

        if (members.size() < 2)
            throw new IllegalArgumentException("A team must have at least 2 members.");

        // ── Save one document for the whole team ───────────────────────────
        EventRegistration r = new EventRegistration();
        r.setEventId(eventId);
        r.setEventTitle(ev.headline() == null ? "Event" : ev.headline());
        r.setRegistrationType("team");
        r.setTeamName(teamName);
        r.setMembers(members);
        // Store leader's details in the top-level individual fields too,
        // so the existing dashboard view and CSV export keep working without special-casing.
        r.setFullName(leaderName);
        r.setEmail(leaderEmail);
        r.setPhone(leaderPhone.isEmpty() ? null : leaderPhone);
        r.setRollNo(leaderRoll);
        r.setBranch(branch);
        r.setYear(year);
        r.setSection(section.isEmpty() ? null : section);
        r.setEmailKey(leaderEmailKey);
        r.setRollKey(leaderRollKey);
        r.setCreatedAt(Instant.now());

        try {
            repo.save(r);
        } catch (DuplicateKeyException e) {
            throw new Duplicate("This team (or one of its members) is already registered for this event.");
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("ok", true);
        out.put("eventTitle", r.getEventTitle());
        out.put("teamName", teamName);
        out.put("memberCount", members.size());
        out.put("message", "Team \"" + teamName + "\" is registered for " + r.getEventTitle() + ".");
        return out;
    }

    // ------------------------------------------------------------------ core team panel

    public boolean canView(User u) {
        if (access.isAdmin(u)) return true;
        String p = access.position(u);
        return "HEAD".equals(p) || "COHEAD".equals(p) || "LEAD".equals(p);
    }

    private void requireViewer(User u) {
        if (!canView(u)) throw new AccessDeniedException("Only the core team can see event registrations");
    }

    public List<Map<String, Object>> list(User u, String eventId) {
        requireViewer(u);
        List<EventRegistration> rows = (eventId == null || eventId.isBlank())
                ? repo.findAllByOrderByCreatedAtDesc()
                : repo.findByEventIdOrderByCreatedAtDesc(eventId);
        List<Map<String, Object>> out = new ArrayList<>();
        for (EventRegistration r : rows) out.add(view(r));
        return out;
    }

    /** Every event on the website with how many people registered, for the dashboard's first page. */
    public List<Map<String, Object>> events(User u) {
        requireViewer(u);
        List<Map<String, Object>> out = new ArrayList<>();
        for (ImgMetaData ev : images.findAll()) {
            if (ev.type() == null || !ev.type().equalsIgnoreCase("event")) continue;
            Map<String, Object> m = new LinkedHashMap<>(com.GDGC.demo.controller.Imgcontroller.view(ev));
            m.put("registrations", repo.countByEventId(String.valueOf(m.get("id"))));
            m.put("registrationType", ev.registrationType() == null ? "individual" : ev.registrationType());
            out.add(m);
        }
        return out;
    }

    public String csv(User u, String eventId) {
        requireViewer(u);
        List<EventRegistration> rows = (eventId == null || eventId.isBlank())
                ? repo.findAllByOrderByCreatedAtDesc()
                : repo.findByEventIdOrderByCreatedAtDesc(eventId);

        // Updated CSV header — includes team columns
        StringBuilder sb = new StringBuilder(
                "\uFEFFEvent,Type,Team Name,Leader / Full Name,Email,Phone,Roll No,Branch,Year,Section,Team Members,Registered At\r\n");

        for (EventRegistration r : rows) {
            String type     = r.getRegistrationType() == null ? "individual" : r.getRegistrationType();
            String teamName = r.getTeamName() == null ? "" : r.getTeamName();

            // Build a readable "members" cell: "Roll | Email | Name ; Roll | Email | Name"
            String membersCell = "";
            if (r.getMembers() != null && !r.getMembers().isEmpty()) {
                StringBuilder mb = new StringBuilder();
                for (TeamMember m : r.getMembers()) {
                    if (mb.length() > 0) mb.append(" ; ");
                    mb.append(m.getRollNo() == null ? "" : m.getRollNo())
                            .append(" | ")
                            .append(m.getEmail() == null ? "" : m.getEmail());
                    if (m.getName() != null && !m.getName().isEmpty())
                        mb.append(" | ").append(m.getName());
                }
                membersCell = mb.toString();
            }

            sb.append(cell(r.getEventTitle())).append(',')
                    .append(cell(type)).append(',')
                    .append(cell(teamName)).append(',')
                    .append(cell(r.getFullName())).append(',')
                    .append(cell(r.getEmail())).append(',')
                    .append(cell(r.getPhone())).append(',')
                    .append(cell(r.getRollNo())).append(',')
                    .append(cell(r.getBranch())).append(',')
                    .append(cell(r.getYear())).append(',')
                    .append(cell(r.getSection())).append(',')
                    .append(cell(membersCell)).append(',')
                    .append(cell(r.getCreatedAt() == null ? "" : r.getCreatedAt().toString()))
                    .append("\r\n");
        }
        return sb.toString();
    }

    public void delete(User u, String id) {
        if (!access.isAdmin(u)) throw new AccessDeniedException("Only an admin can delete a registration");
        if (!repo.existsById(id)) throw new NoSuchElementException("Registration not found");
        repo.deleteById(id);
    }

    // ------------------------------------------------------------------ helpers

    private Map<String, Object> view(EventRegistration r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id",               r.getId());
        m.put("eventId",          r.getEventId());
        m.put("eventTitle",       r.getEventTitle());
        m.put("registrationType", r.getRegistrationType() == null ? "individual" : r.getRegistrationType());
        m.put("teamName",         r.getTeamName());
        m.put("members",          r.getMembers());
        m.put("fullName",         r.getFullName());
        m.put("email",            r.getEmail());
        m.put("phone",            r.getPhone());
        m.put("rollNo",           r.getRollNo());
        m.put("branch",           r.getBranch());
        m.put("year",             r.getYear());
        m.put("section",          r.getSection());
        m.put("createdAt",        r.getCreatedAt() == null ? null : r.getCreatedAt().toString());
        return m;
    }

    private ImgMetaData findEvent(String eventId) {
        if (eventId == null || !ObjectId.isValid(eventId))
            throw new IllegalArgumentException("Unknown event.");
        ImgMetaData ev = images.findById(new ObjectId(eventId))
                .orElseThrow(() -> new NoSuchElementException("Event not found."));
        if (ev.type() == null || !ev.type().equalsIgnoreCase("event"))
            throw new NoSuchElementException("Event not found.");
        return ev;
    }

    /** An event is closed once it has finished. Events without a date stay open. */
    private boolean isClosed(ImgMetaData ev) {
        Instant start   = parse(ev.Startdate(), false);
        Instant end     = parse(ev.lastdate(),  true);
        Instant closeAt;
        if (end != null)        closeAt = end;
        else if (start != null) closeAt = dateOnly(ev.Startdate())
                ? parse(ev.Startdate(), true)
                : start.plusSeconds(3 * 3600);
        else return false;
        return closeAt.isBefore(Instant.now());
    }

    private static boolean dateOnly(String s) {
        return s != null && s.trim().matches("\\d{4}-\\d{2}-\\d{2}");
    }

    /** Accepts 2026-11-15, 2026-11-15T10:00 (India time) or a full ISO instant. */
    private static Instant parse(String v, boolean endOfDay) {
        if (v == null || v.isBlank()) return null;
        String s = v.trim();
        try {
            if (dateOnly(s)) {
                LocalDate d = LocalDate.parse(s);
                return (endOfDay
                        ? d.plusDays(1).atStartOfDay(IST).minusSeconds(1)
                        : d.atStartOfDay(IST)).toInstant();
            }
            if (s.matches("\\d{4}-\\d{2}-\\d{2}[T ]\\d{1,2}:\\d{2}(:\\d{2})?"))
                return LocalDateTime.parse(s.replace(' ', 'T')).atZone(IST).toInstant();
            return ZonedDateTime.parse(s).toInstant();
        } catch (DateTimeParseException e) {
            try { return Instant.parse(s); } catch (DateTimeParseException e2) { return null; }
        }
    }

    private void throttle(String ip) {
        long now = System.currentTimeMillis();
        Deque<Long> q = hits.computeIfAbsent(ip == null ? "?" : ip, k -> new ArrayDeque<>());
        synchronized (q) {
            while (!q.isEmpty() && now - q.peekFirst() > 600_000) q.pollFirst();
            if (q.size() >= 40)
                throw new IllegalArgumentException("Too many sign-ups from this connection. Please try again in a few minutes.");
            q.addLast(now);
        }
        if (hits.size() > 5000) hits.clear();
    }

    /** Trim, collapse control characters, and cap the length. */
    private static String clean(String s, int max) {
        if (s == null) return "";
        String t = s.replaceAll("[\\p{Cntrl}]", " ").trim();
        return t.length() > max ? t.substring(0, max) : t;
    }

    /** CSV cell: quoted, and neutralised against spreadsheet formula injection. */
    private static String cell(String v) {
        String s = v == null ? "" : v.replace("\r", " ").replace("\n", " ");
        if (!s.isEmpty() && "=+-@\t".indexOf(s.charAt(0)) >= 0) s = "'" + s;
        return '"' + s.replace("\"", "\"\"") + '"';
    }
}