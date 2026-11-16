package com.GDGC.demo.controller;

import com.GDGC.demo.service.AccessService;
import com.GDGC.demo.service.PostService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
public class PostController {

    private final PostService posts;
    private final AccessService access;

    public PostController(PostService posts, AccessService access) {
        this.posts = posts;
        this.access = access;
    }

    @GetMapping("/api/posts")
    public List<Map<String, Object>> list(Authentication auth) {
        return posts.visibleTo(access.current(auth));
    }

    @PostMapping("/api/posts")
    public ResponseEntity<Map<String, Object>> create(@RequestBody Map<String, String> body, Authentication auth) {
        Map<String, Object> created = posts.create(access.current(auth), body.get("departmentId"),
                body.get("title"), body.get("body"));
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @DeleteMapping("/api/posts/{id}")
    public Map<String, String> delete(@PathVariable String id, Authentication auth) {
        posts.delete(access.current(auth), id);
        return Map.of("message", "Post deleted");
    }
}
