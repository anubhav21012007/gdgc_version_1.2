package com.GDGC.demo.repo;

import com.GDGC.demo.entity.AssistantFile;
import org.springframework.data.mongodb.repository.MongoRepository;

/** Spring Data MongoDB repository. _id = file name ("intents" or "knowledge"). */
public interface AssistantFileRepository extends MongoRepository<AssistantFile, String> {
}
