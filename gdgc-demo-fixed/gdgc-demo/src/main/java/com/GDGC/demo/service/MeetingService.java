package com.GDGC.demo.service;

import com.GDGC.demo.entity.Meeting;
import com.GDGC.demo.entity.MeetingView;
import com.GDGC.demo.repo.MeetingRepository;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * Meeting rules (enforced here, so they hold even if someone calls the API directly):
 *  - only creator roles may schedule a meeting;
 *  - only the creator or an admin may edit or delete it;
 *  - the conclusion can be written ONLY by the creator, and ONLY after the meeting has started;
 *  - a meeting (link, place, agenda, conductor) is visible only to the tagged departments, its creator, its conductor
 *    and admins; everyone else can read the conclusion only.
 */
@Service
public class MeetingService {

    public static final Set<String> MODES = Set.of("GDGC office", "Online", "Other");

    private final MeetingRepository repo;
    private final ObjectProvider<MeetingUserDirectory> directory;
    private final ZoneId zone;

    public MeetingService(MeetingRepository repo,
                          ObjectProvider<MeetingUserDirectory> directory,
                          @Value("${gdgc.meetings.zone:Asia/Kolkata}") String zone) {
        this.repo = repo;
        this.directory = directory;
        this.zone = ZoneId.of(zone);
    }

    // ---------- read ----------
    /**
     * Full details go ONLY to: admins, members of a tagged department (or "all departments"), the person who scheduled
     * the meeting and the person who conducts it. Everyone else gets a {@link MeetingView} (title, date, conclusion)
     * and only once a conclusion has been written; meetings without a conclusion are not sent to them at all.
     */
    public List<Object> list(String username, boolean admin) {
        MeetingUserDirectory dir = directory.getIfAvailable();
        String dept = dir == null ? null : dir.departmentIdOf(username);
        String uid = dir == null ? username : dir.userIdOf(username);
        List<Meeting> all = new ArrayList<>(repo.findAll());
        all.sort(Comparator.comparing(Meeting::getDate, Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(Meeting::getTime, Comparator.nullsLast(Comparator.reverseOrder())));
        List<Object> out = new ArrayList<>();
        for (Meeting m : all) {
            if (admin || isInvited(m, username, uid, dept, dir != null)) out.add(m);
            else if (m.getConclusion() != null && !m.getConclusion().isBlank()) out.add(MeetingView.of(m));
        }
        return out;
    }

    static boolean isInvited(Meeting m, String username, String uid, String dept, boolean haveDirectory) {
        if (username.equals(m.getCreatedBy())) return true;
        if (uid != null && !uid.isEmpty() && uid.equals(m.getConductedBy())) return true;
        if (!haveDirectory) return false;                       // cannot tell the department -> stay closed
        if (m.isAll()) return true;
        return dept != null && m.getDeptIds() != null && m.getDeptIds().contains(dept);
    }

    // ---------- write ----------
    public Meeting create(MeetingRequest r, String username) {
        Meeting m = new Meeting();
        apply(m, r);
        m.setCreatedBy(username);
        m.setCreatedAt(Instant.now());
        return repo.save(m);
    }

    public Meeting update(String id, MeetingRequest r, String username, boolean admin) {
        Meeting m = find(id);
        if (!admin && !username.equals(m.getCreatedBy()))
            throw new MeetingException(403, "Only the person who scheduled this meeting (or an admin) can edit it");
        apply(m, r);                 // conclusion and createdBy are never touched here
        return repo.save(m);
    }

    public Meeting conclude(String id, String text, String username) {
        Meeting m = find(id);
        if (!username.equals(m.getCreatedBy()))
            throw new MeetingException(403, "Only the person who scheduled this meeting can write its conclusion");
        if (!hasStarted(m))
            throw new MeetingException(409, "The conclusion can be written after the meeting has started");
        if (text == null || text.isBlank())
            throw new MeetingException(400, "The conclusion is empty");
        if (text.length() > 10_000)
            throw new MeetingException(400, "The conclusion is too long (max 10,000 characters)");
        m.setConclusion(text.trim());
        m.setConcludedAt(Instant.now());
        return repo.save(m);
    }

    public void delete(String id, String username, boolean admin) {
        Meeting m = find(id);
        if (!admin && !username.equals(m.getCreatedBy()))
            throw new MeetingException(403, "Only the person who scheduled this meeting (or an admin) can delete it");
        repo.deleteById(id);
    }

    // ---------- helpers ----------
    boolean hasStarted(Meeting m) {
        if (m.getDate() == null) return false;
        LocalDateTime start = LocalDateTime.of(m.getDate(), m.getTime() == null ? LocalTime.MIDNIGHT : m.getTime());
        return !Instant.now().isBefore(start.atZone(zone).toInstant());
    }

    private Meeting find(String id) {
        return repo.findById(id).orElseThrow(() -> new MeetingException(404, "Meeting not found"));
    }

    static void apply(Meeting m, MeetingRequest r) {
        if (r == null) throw new MeetingException(400, "Empty request");
        String title = clean(r.title());
        if (title.isEmpty() || title.length() > 200) throw new MeetingException(400, "Title is required (max 200 characters)");
        LocalDate date;
        LocalTime time;
        try {
            date = LocalDate.parse(clean(r.date()));
            time = LocalTime.parse(clean(r.time()));
        } catch (Exception e) {
            throw new MeetingException(400, "Date must look like 2026-11-24 and time like 18:00");
        }
        String mode = clean(r.mode());
        if (!MODES.contains(mode)) throw new MeetingException(400, "Where must be GDGC office, Online or Other");
        String link = clean(r.link());
        if ("Online".equals(mode)) {
            if (!link.matches("(?i)^https?://[^\\s<>\"']+$"))
                throw new MeetingException(400, "An online meeting needs a link starting with http:// or https://");
        } else {
            link = "";
        }
        boolean all = Boolean.TRUE.equals(r.all());
        List<String> depts = r.deptIds() == null ? List.of() : r.deptIds().stream().map(MeetingService::clean).filter(s -> !s.isEmpty()).distinct().toList();
        if (!all && depts.isEmpty()) throw new MeetingException(400, "Pick at least one department");
        String by = clean(r.conductedBy()), byName = clean(r.conductedByName());
        if (by.isEmpty() && byName.isEmpty()) throw new MeetingException(400, "Say who conducts the meeting");
        String place = clean(r.place()), agenda = clean(r.agenda());
        if (place.length() > 200 || agenda.length() > 4_000) throw new MeetingException(400, "Place or agenda is too long");

        m.setTitle(title);
        m.setDate(date);
        m.setTime(time);
        m.setMode(mode);
        m.setPlace("Online".equals(mode) ? "" : place);
        m.setLink(link);
        m.setAll(all);
        m.setDeptIds(all ? List.of() : depts);
        m.setConductedBy(by);
        m.setConductedByName(by.isEmpty() ? byName : "");
        m.setAgenda(agenda);
    }

    private static String clean(String s) { return s == null ? "" : s.trim(); }
}
