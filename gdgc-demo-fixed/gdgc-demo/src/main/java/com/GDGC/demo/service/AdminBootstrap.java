package com.GDGC.demo.service;

import com.GDGC.demo.entity.User;
import com.GDGC.demo.enums.AccountStatus;
import com.GDGC.demo.repo.userRepo;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;

/**
 * Runs on every server start and makes sure the admin from the environment variables exists:
 *   APP_ADMIN_USERNAME / APP_ADMIN_PASSWORD  (-> app.admin.username / app.admin.password)
 *
 *  - username NOT in the database -> a new ADMIN user is created
 *  - username already exists      -> its password is updated, the ADMIN role is added if
 *                                    missing and the account is set ACTIVE
 *
 * If no password is configured: an existing admin is left untouched; if there is no admin
 * at all, one is created with a random password printed ONCE in the console.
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
        this.username = username == null ? "" : username.trim();
        this.password = password;
    }

    @Override
    public void run(String... args) {
        if (username.isBlank()) {
            System.out.println("[AdminBootstrap] APP_ADMIN_USERNAME is empty - skipping admin setup.");
            return;
        }

        boolean hasPassword = password != null && !password.isBlank();
        User existing = repo.findByUsername(username);

        // ---------- already in the database: update ----------
        if (existing != null) {
            if (!hasPassword) {
                System.out.println("[AdminBootstrap] '" + username + "' exists, no APP_ADMIN_PASSWORD set - left unchanged.");
                return;
            }
            List<String> roles = existing.getRoles() == null
                    ? new ArrayList<>() : new ArrayList<>(existing.getRoles());
            if (!roles.contains("ADMIN")) roles.add("ADMIN");
            existing.setRoles(roles);
            existing.setStatus(AccountStatus.ACTIVE);
            users.updatePassword(existing, password);   // hashes + saves
            System.out.println("[AdminBootstrap] Admin '" + username + "' updated (password reset, ADMIN role ensured).");
            return;
        }

        // ---------- not in the database: create ----------
        String pw = password;
        boolean generated = false;
        if (!hasPassword) {
            if (repo.hasRole("ADMIN")) return;   // an admin already exists, nothing to do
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
        System.out.println(" Admin created. Username: " + username);
        if (generated) {
            System.out.println(" Generated password (shown once): " + pw);
        }
        System.out.println(" Log in on /dashboard.html");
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
