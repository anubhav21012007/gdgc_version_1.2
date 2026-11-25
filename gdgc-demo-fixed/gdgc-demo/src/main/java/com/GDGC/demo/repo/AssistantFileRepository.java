package com.GDGC.demo.repo;

import com.GDGC.demo.entity.AssistantFile;
import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data JPA repository. Primary key = file name ("intents" or "knowledge"). */
public interface AssistantFileRepository extends JpaRepository<AssistantFile, String> {
}
