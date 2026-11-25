package com.GDGC.demo.repo;

import com.GDGC.demo.entity.EventRegistration;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EventRegistrationRepo extends JpaRepository<EventRegistration, String> {

    // ---- Individual duplicate checks ----
    boolean existsByEventIdAndEmailKey(String eventId, String emailKey);

    boolean existsByEventIdAndRollKey(String eventId, String rollKey);

    // ---- Team duplicate check ----
    boolean existsByEventIdAndTeamName(String eventId, String teamName);

    // ---- Listing ----
    List<EventRegistration> findAllByOrderByCreatedAtDesc();

    List<EventRegistration> findByEventIdOrderByCreatedAtDesc(String eventId);

    // ---- Count ----
    long countByEventId(String eventId);
}
