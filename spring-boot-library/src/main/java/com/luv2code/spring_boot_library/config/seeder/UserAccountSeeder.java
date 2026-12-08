package com.luv2code.spring_boot_library.config.seeder;

import com.luv2code.spring_boot_library.config.seeder.dto.SeedPayloads.UserJson;
import com.luv2code.spring_boot_library.entity.AppUser;
import com.luv2code.spring_boot_library.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class UserAccountSeeder {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public Map<String, AppUser> seedUsers(List<UserJson> userJsons) {
        Map<String, AppUser> map = new HashMap<>();
        for (UserJson json : userJsons) {
            AppUser user = new AppUser();
            user.setUsername(json.getUsername());
            user.setEmail(json.getEmail());
            String pwd = json.getPassword();
            if (pwd != null && (pwd.startsWith("$2a$") || pwd.startsWith("$2b$") || pwd.startsWith("$2y$"))) {
                user.setPassword(pwd);
            } else if (pwd != null) {
                user.setPassword(passwordEncoder.encode(pwd));
            }
            user.setRole(json.getRole());
            user = userRepository.save(user);
            map.put(user.getEmail(), user);
        }
        log.info(">> Seeded {} users.", map.size());
        return map;
    }

    private static final String LEGACY_PLACEHOLDER_HASH =
            "$2a$10$wK1bA8sO/9X7qBqC8mFfge7V9R9D5e1A3S6W8Y0Z2U4I6O8Q0E2S4";

    public void healDemoAccounts() {
        Map<String, String> demoPasswords = Map.of(
                "admin@example.com", "admin123",
                "alex@demo.com", "Password123!",
                "sarah@demo.com", "Password123!"
        );

        demoPasswords.forEach((email, expectedPassword) -> {
            AppUser user = userRepository.findByEmail(email);
            if (user != null) {
                healAccountPassword(user, expectedPassword);
            }
        });

        for (AppUser user : userRepository.findAll()) {
            if (LEGACY_PLACEHOLDER_HASH.equals(user.getPassword())) {
                String fallback = "admin@example.com".equals(user.getEmail()) ? "admin123" : "Password123!";
                healAccountPassword(user, fallback);
            }
        }
    }

    private void healAccountPassword(AppUser user, String expectedPassword) {
        if (!passwordEncoder.matches(expectedPassword, user.getPassword())) {
            user.setPassword(passwordEncoder.encode(expectedPassword));
            userRepository.save(user);
            log.info(">> [Account Recovery] Reset password for {}", user.getEmail());
        }
    }
}

