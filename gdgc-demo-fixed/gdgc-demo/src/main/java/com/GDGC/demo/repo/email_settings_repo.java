package com.GDGC.demo.repo;

import com.GDGC.demo.entity.EmailSettings;
import org.springframework.data.jpa.repository.JpaRepository;

public interface email_settings_repo extends JpaRepository<EmailSettings, String> {
}
