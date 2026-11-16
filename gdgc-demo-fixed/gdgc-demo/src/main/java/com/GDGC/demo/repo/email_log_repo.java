package com.GDGC.demo.repo;

import com.GDGC.demo.entity.EmailLog;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface email_log_repo extends MongoRepository<EmailLog, String> {

    List<EmailLog> findTop50ByOrderByCreatedAtDesc();

    List<EmailLog> findTop50BySentByIdOrderByCreatedAtDesc(String sentById);
}
