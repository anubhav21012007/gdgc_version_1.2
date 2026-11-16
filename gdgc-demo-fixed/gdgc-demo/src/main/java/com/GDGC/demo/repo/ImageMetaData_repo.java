package com.GDGC.demo.repo;

import com.GDGC.demo.entity.ImgMetaData;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface ImageMetaData_repo extends MongoRepository<ImgMetaData, ObjectId> {

    Optional<ImgMetaData> findByPublicId(String publicId);

    // Everything except profile photos (banners, events, posters...)
    List<ImgMetaData> findByTypeNot(String type);
}
