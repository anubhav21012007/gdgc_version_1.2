package com.GDGC.demo.entity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/** One row per meeting (table "meetings"; the departments invited are in "meeting_departments"). */
@Entity
@Table(name = "meetings")
public class Meeting {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", length = 36)
    private String id;

    @Column(name = "title", columnDefinition = "text")
    private String title;
    @Column(name = "meeting_date")
    private LocalDate date;          // day the meeting is held
    @Column(name = "start_time")
    private LocalTime time;          // start time
    @Column(name = "mode")
    private String mode;             // "GDGC office" | "Online" | "Other"
    @Column(name = "place", columnDefinition = "text")
    private String place;            // room / place (office or other)
    @Column(name = "link", columnDefinition = "text")
    private String link;             // only for online meetings
    @Column(name = "all_departments", nullable = false)
    private boolean all;             // true = every department is included
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "meeting_departments", joinColumns = @JoinColumn(name = "meeting_id"))
    @OrderColumn(name = "position")
    @Column(name = "department_id")
    private List<String> deptIds = new ArrayList<>();
    @Column(name = "conducted_by")
    private String conductedBy;      // dashboard user id of whoever conducted it (may be empty)
    @Column(name = "conducted_by_name")
    private String conductedByName;  // free text when the conductor is not a member
    @Column(name = "agenda", columnDefinition = "text")
    private String agenda;

    @Column(name = "created_by")
    private String createdBy;        // login name of the person who scheduled it (set by the SERVER, never by the client)
    @Column(name = "created_at")
    private Instant createdAt;

    @Column(name = "conclusion", columnDefinition = "text")
    private String conclusion;       // written only by createdBy, only after the meeting has started
    @Column(name = "concluded_at")
    private Instant concludedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public LocalDate getDate() { return date; }
    public void setDate(LocalDate date) { this.date = date; }
    public LocalTime getTime() { return time; }
    public void setTime(LocalTime time) { this.time = time; }
    public String getMode() { return mode; }
    public void setMode(String mode) { this.mode = mode; }
    public String getPlace() { return place; }
    public void setPlace(String place) { this.place = place; }
    public String getLink() { return link; }
    public void setLink(String link) { this.link = link; }
    public boolean isAll() { return all; }
    public void setAll(boolean all) { this.all = all; }
    public List<String> getDeptIds() { return deptIds; }
    public void setDeptIds(List<String> deptIds) { this.deptIds = deptIds == null ? new ArrayList<>() : new ArrayList<>(deptIds); }
    public String getConductedBy() { return conductedBy; }
    public void setConductedBy(String conductedBy) { this.conductedBy = conductedBy; }
    public String getConductedByName() { return conductedByName; }
    public void setConductedByName(String conductedByName) { this.conductedByName = conductedByName; }
    public String getAgenda() { return agenda; }
    public void setAgenda(String agenda) { this.agenda = agenda; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public String getConclusion() { return conclusion; }
    public void setConclusion(String conclusion) { this.conclusion = conclusion; }
    public Instant getConcludedAt() { return concludedAt; }
    public void setConcludedAt(Instant concludedAt) { this.concludedAt = concludedAt; }
}
