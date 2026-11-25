package com.GDGC.demo.repo;

import com.GDGC.demo.entity.Meeting;
import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data JPA repository for meetings. */
public interface MeetingRepository extends JpaRepository<Meeting, String> {
}
