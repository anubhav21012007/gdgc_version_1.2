package com.GDGC.demo.service;

import com.GDGC.demo.entity.EventRegistration;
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
 *  - anyone can register for an event that is still open (POST /public/events/{id}/register)
 *  - Admin, Head, Co-Head and Lead can see them in the dashboard and export them (CSV)
 *  - only the Admin can delete one
 */
@Service
public class RegistrationService {

    /** Thrown for "already registered" so the API can answer 409. */
    public static class Duplicate extends RuntimeException {
        public Duplicate(String m) { super(m); }
    }

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$");
    private static final Pattern PHONE = Pattern.compile("^[+0-9][0-9 \\-]{6,17}$");

    private final EventRegistrationRepo repo;
    private final ImageMetaData_repo images;
    private final AccessService access;

    // very small in-memory limit per client address: 40 sign-ups per 10 minutes (a college Wi-Fi shares one address)
    private final Map<String, Deque<Long>> hits = new ConcurrentHashMap<>();

    public RegistrationService(EventRegistrationRepo repo, ImageMetaData_repo images, AccessService access) {
        this.repo = repo;
        this.images = images;
        this.access = access;
    }

    // ------------------------------------------------------------------ public sign-up

    public Map<String, Object> register(String eventId, Map<String, String> body, String clientIp) {
        throttle(clientIp);
        ImgMetaData ev = findEvent(eventId);
        if (isClosed(ev)) throw new IllegalArgumentException("Registration for this event has closed.");

        String name = clean(body.get("fullName"), 80);
        String email = clean(body.get("email"), 120);
        String phone = clean(body.get("phone"), 18);
        String roll = clean(body.get("rollNo"), 30);
        String branch = clean(body.get("branch"), 60);
        String year = clean(body.get("year"), 30);
        String section = clean(body.get("section"), 12);

        if (name.length() < 2) throw new IllegalArgumentException("Please enter your full name.");
        if (!EMAIL.matcher(email).matches()) throw new IllegalArgumentException("Please enter a valid email address.");
        if (roll.isEmpty()) throw new IllegalArgumentException("Please enter your roll number.");
        if (branch.isEmpty()) throw new IllegalArgumentException("Please enter your branch.");
        if (year.isEmpty()) throw new IllegalArgumentException("Please choose your year.");
        if (!phone.isEmpty() && !PHONE.matcher(phone).matches()) throw new IllegalArgumentException("Please enter a valid phone number or leave it empty.");

        String emailKey = email.toLowerCase();
        String rollKey = roll.replaceAll("\\s+", "").toUpperCase();
        if (repo.existsByEventIdAndEmailKey(eventId, emailKey))
            throw new Duplicate("This email is already registered for this event.");
        if (repo.existsByEventIdAndRollKey(eventId, rollKey))
            throw new Duplicate("This roll number is already registered for this event.");

        EventRegistration r = new EventRegistration();
        r.setEventId(eventId);
        r.setEventTitle(ev.headline() == null ? "Event" : ev.headline());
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
                ? repo.findAllByOrderByCreatedAtDesc() : repo.findByEventIdOrderByCreatedAtDesc(eventId);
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
            out.add(m);
        }
        return out;
    }

    public String csv(User u, String eventId) {
        requireViewer(u);
        List<EventRegistration> rows = (eventId == null || eventId.isBlank())
                ? repo.findAllByOrderByCreatedAtDesc() : repo.findByEventIdOrderByCreatedAtDesc(eventId);
        StringBuilder sb = new StringBuilder("﻿Event,Name,Email,Phone,Roll no,Branch,Year,Section,Registered at\r\n");
        for (EventRegistration r : rows) {
            sb.append(cell(r.getEventTitle())).append(',').append(cell(r.getFullName())).append(',')
              .append(cell(r.getEmail())).append(',').append(cell(r.getPhone())).append(',')
              .append(cell(r.getRollNo())).append(',').append(cell(r.getBranch())).append(',')
              .append(cell(r.getYear())).append(',').append(cell(r.getSection())).append(',')
              .append(cell(r.getCreatedAt() == null ? "" : r.getCreatedAt().toString())).append("\r\n");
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
        m.put("id", r.getId());
        m.put("eventId", r.getEventId());
        m.put("eventTitle", r.getEventTitle());
        m.put("fullName", r.getFullName());
        m.put("email", r.getEmail());
        m.put("phone", r.getPhone());
        m.put("rollNo", r.getRollNo());
        m.put("branch", r.getBranch());
        m.put("year", r.getYear());
        m.put("section", r.getSection());
        m.put("createdAt", r.getCreatedAt() == null ? null : r.getCreatedAt().toString());
        return m;
    }

    private ImgMetaData findEvent(String eventId) {
        if (eventId == null || !ObjectId.isValid(eventId)) throw new IllegalArgumentException("Unknown event.");
        ImgMetaData ev = images.findById(new ObjectId(eventId)).orElseThrow(() -> new NoSuchElementException("Event not found."));
        if (ev.type() == null || !ev.type().equalsIgnoreCase("event")) throw new NoSuchElementException("Event not found.");
        return ev;
    }

    /** An event is closed once it has finished. Events without a date stay open. */
    private boolean isClosed(ImgMetaData ev) {
        Instant start = parse(ev.Startdate(), false), end = parse(ev.lastdate(), true);
        Instant closeAt;
        if (end != null) closeAt = end;
        else if (start != null) closeAt = dateOnly(ev.Startdate()) ? parse(ev.Startdate(), true) : start.plusSeconds(3 * 3600);
        else return false;
        return closeAt.isBefore(Instant.now());
    }

    private static boolean dateOnly(String s) { return s != null && s.trim().matches("\\d{4}-\\d{2}-\\d{2}"); }

    /** Accepts 2026-11-15, 2026-11-15T10:00 (India time) or a full ISO instant. endOfDay: date-only means the end of that day. */
    private static Instant parse(String v, boolean endOfDay) {
        if (v == null || v.isBlank()) return null;
        String s = v.trim();
        try {
            if (dateOnly(s)) {
                LocalDate d = LocalDate.parse(s);
                return (endOfDay ? d.plusDays(1).atStartOfDay(IST).minusSeconds(1) : d.atStartOfDay(IST)).toInstant();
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
            if (q.size() >= 40) throw new IllegalArgumentException("Too many sign-ups from this connection. Please try again in a few minutes.");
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
