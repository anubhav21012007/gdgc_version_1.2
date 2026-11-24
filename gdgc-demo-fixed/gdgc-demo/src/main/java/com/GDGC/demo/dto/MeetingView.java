package com.GDGC.demo.dto;

import com.GDGC.demo.entity.Meeting;

import java.time.Instant;
import java.time.LocalDate;

/**
 * What a user who is NOT part of the meeting receives: the title, the date and the conclusion, nothing else.
 * No link, no place, no agenda, no conductor, no department list, so there is nothing to join or retrieve.
 */
public record MeetingView(String id, String title, LocalDate date, String conclusion, Instant concludedAt,
                          String createdBy, boolean restricted) {
    public static MeetingView of(Meeting m) {
        return new MeetingView(m.getId(), m.getTitle(), m.getDate(), m.getConclusion(), m.getConcludedAt(),
                m.getCreatedBy(), true);
    }
}
