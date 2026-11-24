package com.GDGC.demo.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/** One MongoDB document per meeting (collection "meetings"). */
@Document(collection = "meetings")
public class Meeting {

    @Id
    private String id;

    private String title;
    private LocalDate date;          // day the meeting is held
    private LocalTime time;          // start time
    private String mode;             // "GDGC office" | "Online" | "Other"
    private String place;            // room / place (office or other)
    private String link;             // only for online meetings
    private boolean all;             // true = every department is included
    private List<String> deptIds = new ArrayList<>();
    private String conductedBy;      // dashboard user id of whoever conducted it (may be empty)
    private String conductedByName;  // free text when the conductor is not a member
    private String agenda;

    private String createdBy;        // login name of the person who scheduled it (set by the SERVER, never by the client)
    private Instant createdAt;

    private String conclusion;       // written only by createdBy, only after the meeting has started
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
