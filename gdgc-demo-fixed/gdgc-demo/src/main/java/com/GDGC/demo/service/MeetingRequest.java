package com.GDGC.demo.service;

import java.util.List;

/**
 * Body of POST /api/meetings and PUT /api/meetings/{id}.
 * date = "2026-11-24", time = "18:00". There is deliberately no conclusion and no createdBy here.
 */
public record MeetingRequest(
        String title,
        String date,
        String time,
        String mode,
        String place,
        String link,
        Boolean all,
        List<String> deptIds,
        String conductedBy,
        String conductedByName,
        String agenda) {
}
