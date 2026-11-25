package com.GDGC.demo.repo;

import com.GDGC.demo.entity.ImgMetaData;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ImageMetaData_repo extends JpaRepository<ImgMetaData, String> {

    // PostgreSQL has no "natural order" like MongoDB, so lists are sorted explicitly (oldest first).
    @Override
    @Query("select i from ImgMetaData i order by i.createdAt, i.id")
    List<ImgMetaData> findAll();

    Optional<ImgMetaData> findByPublicId(String publicId);

    // Everything except profile photos (banners, events, posters...). Rows without a type are included.
    @Query("select i from ImgMetaData i where i.type is null or i.type <> :type order by i.createdAt, i.id")
    List<ImgMetaData> findByTypeNot(@Param("type") String type);
}
