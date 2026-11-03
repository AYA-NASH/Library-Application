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

    public void healDemoAccounts() {
        AppUser admin = userRepository.findByEmail("admin@example.com");
        if (admin != null) {
            if (!passwordEncoder.matches("admin123", admin.getPassword())) {
                admin.setPassword(passwordEncoder.encode("admin123"));
                userRepository.save(admin);
                log.info(">> [Account Recovery] Successfully reset admin@example.com password to 'admin123'");
            }
        }
        AppUser alex = userRepository.findByEmail("alex@demo.com");
        if (alex != null) {
            if (!passwordEncoder.matches("Password123!", alex.getPassword())) {
                alex.setPassword(passwordEncoder.encode("Password123!"));
                userRepository.save(alex);
                log.info(">> [Account Recovery] Successfully reset alex@demo.com password to 'Password123!'");
            }
        }
    }
}

