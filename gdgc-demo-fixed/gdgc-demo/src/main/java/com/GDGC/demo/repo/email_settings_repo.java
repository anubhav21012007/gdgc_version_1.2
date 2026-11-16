package com.GDGC.demo.repo;

import com.GDGC.demo.entity.EmailSettings;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface email_settings_repo extends MongoRepository<EmailSettings, String> {
}
