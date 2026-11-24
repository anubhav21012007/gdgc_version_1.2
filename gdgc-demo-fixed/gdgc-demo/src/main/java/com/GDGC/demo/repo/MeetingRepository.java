package com.GDGC.demo.repo;

import com.GDGC.demo.entity.Meeting;
import org.springframework.data.mongodb.repository.MongoRepository;

/** Spring Data MongoDB repository for meetings. */
public interface MeetingRepository extends MongoRepository<Meeting, String> {
}
