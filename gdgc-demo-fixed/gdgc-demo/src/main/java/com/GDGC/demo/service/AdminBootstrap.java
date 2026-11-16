package com.GDGC.demo.service;

import com.GDGC.demo.entity.User;
import com.GDGC.demo.repo.userRepo;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;

/**
 * Creates the first ADMIN account when the database has no admin yet.
 * Set app.admin.username / app.admin.password (or the env vars in application.properties).
 * If no password is configured, a random one is generated and printed ONCE in the console.
 */
@Component
public class AdminBootstrap implements CommandLineRunner {

    private final userRepo repo;
    private final user_service users;
    private final String username;
    private final String password;

    public AdminBootstrap(
            userRepo repo,
            user_service users,
            @Value("${app.admin.username:admin}") String username,
            @Value("${app.admin.password:}") String password
    ) {
        this.repo = repo;
        this.users = users;
        this.username = username;
        this.password = password;
    }

    @Override
    public void run(String... args) {
        if (repo.hasRole("ADMIN")) return;

        String pw = password;
        boolean generated = false;
        if (pw == null || pw.isBlank()) {
            pw = randomPassword();
            generated = true;
        }

        User admin = new User();
        admin.setUsername(username);
        admin.setPassword(pw);
        admin.setFullName("Administrator");
        admin.setShowOnSite(false);
        admin.setRoles(new ArrayList<>(List.of("ADMIN")));
        admin.setCreatedBy("bootstrap");
        users.createUser(admin);

        System.out.println("=====================================================");
        System.out.println(" First admin created. Username: " + username);
        if (generated) {
            System.out.println(" Generated password (shown once): " + pw);
        }
        System.out.println(" Log in on /dashboard.html and change the password.");
        System.out.println("=====================================================");
    }

    private static String randomPassword() {
        String chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789";
        SecureRandom r = new SecureRandom();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 14; i++) sb.append(chars.charAt(r.nextInt(chars.length())));
        return sb.toString();
    }
}
