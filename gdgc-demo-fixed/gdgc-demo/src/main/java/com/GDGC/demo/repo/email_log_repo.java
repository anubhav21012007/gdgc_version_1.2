package com.GDGC.demo.repo;

import com.GDGC.demo.entity.EmailLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface email_log_repo extends JpaRepository<EmailLog, String> {

    List<EmailLog> findTop50ByOrderByCreatedAtDesc();

    List<EmailLog> findTop50BySentByIdOrderByCreatedAtDesc(String sentById);
}
