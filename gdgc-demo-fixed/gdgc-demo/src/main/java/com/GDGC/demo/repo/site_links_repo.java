package com.GDGC.demo.repo;

import com.GDGC.demo.entity.SiteLinks;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface site_links_repo extends MongoRepository<SiteLinks, String> {
}
