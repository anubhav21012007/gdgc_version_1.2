//package com.GDGC.demo.entity;
//
//import org.bson.types.ObjectId;
//import org.springframework.data.annotation.Id;
//import org.springframework.data.mongodb.core.mapping.Document;
//
//import java.time.Instant;
//
///**
// * Metadata of an image stored in Cloudinary.
// * storedName = Cloudinary secure URL, publicId = Cloudinary public id (needed for delete).
// * Field names are unchanged so existing documents keep working.
// */
//@Document("image_metadata")
//public record ImgMetaData(
//        String originalName,
//        String storedName,
//        String publicId,
//        String type,
//        String headline,
//        String slogan,
//        String addedby,
//        String Startdate,
//        String lastdate,
//        String content,
//        String mimeType,
//        String ownerId,
//        long size,
//        Instant createdAt,
//        @Id ObjectId id
//) {
//}

package com.GDGC.demo.entity;

import org.bson.types.ObjectId;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/**
 * Metadata of an image stored in Cloudinary.
 * storedName = Cloudinary secure URL, publicId = Cloudinary public id (needed for delete).
 * Field names are unchanged so existing documents keep working.
 *
 * registrationType: "individual" or "team" — controls which registration form is shown.
 * maxTeamSize: how many members are allowed per team (e.g. 3, 4, 5). Only used when registrationType = "team".
 */
@Document("image_metadata")
public record ImgMetaData(
        String originalName,
        String storedName,
        String publicId,
        String type,
        String headline,
        String slogan,
        String addedby,
        String Startdate,
        String lastdate,
        String content,
        String mimeType,
        String ownerId,
        long size,
        Instant createdAt,
        String registrationType,
        Integer maxTeamSize,
        @Id ObjectId id
) {
}
