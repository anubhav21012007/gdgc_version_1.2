package com.GDGC.demo.service;

import com.GDGC.demo.entity.User;
import com.GDGC.demo.enums.AccountStatus;
import com.GDGC.demo.repo.userRepo;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final userRepo userRepo;

    public CustomUserDetailsService(userRepo userRepo) {
        this.userRepo = userRepo;
    }

    @Override
    public UserDetails loadUserByUsername(String username)
            throws UsernameNotFoundException {

        User u = userRepo.findByUsername(username);

        if (u == null) {
            throw new UsernameNotFoundException(
                    "User not found: " + username
            );
        }

        List<String> roles = u.getRoles();

        if (roles == null || roles.isEmpty()) {
            roles = List.of("USER");
        }

        // INACTIVE / SUSPENDED accounts cannot log in
        boolean disabled = u.getStatus() != null && u.getStatus() != AccountStatus.ACTIVE;

        return org.springframework.security.core.userdetails.User
                .builder()
                .username(u.getUsername())
                .password(u.getPassword())
                .disabled(disabled)
                .roles(roles.stream()
                        .map(role -> role.startsWith("ROLE_")
                                ? role.substring(5)
                                : role)
                        .toArray(String[]::new))
                .build();
    }
}
