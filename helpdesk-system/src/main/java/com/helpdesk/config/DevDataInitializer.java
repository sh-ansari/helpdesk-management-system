package com.helpdesk.config;

import com.helpdesk.user.Role;
import com.helpdesk.user.User;
import com.helpdesk.user.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@Profile("dev")
@RequiredArgsConstructor
public class DevDataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {
        seedUserIfMissing("System Admin", "admin@helpdesk.com", "Admin@123", Role.ADMIN, "IT Operations");
        seedUserIfMissing("Alex Support", "agent@helpdesk.com", "Agent@123", Role.SUPPORT_AGENT, "IT Support");
        seedUserIfMissing("Jane Employee", "employee@helpdesk.com", "Employee@123", Role.EMPLOYEE, "Engineering");
    }

    private void seedUserIfMissing(String fullName, String email, String rawPassword, Role role, String department) {
        if (userRepository.existsByEmailIgnoreCase(email)) {
            return;
        }
        User user = new User();
        user.setFullName(fullName);
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        user.setRole(role);
        user.setDepartment(department);
        user.setActive(true);
        userRepository.save(user);
        log.info("Seeded dev user [{}] with role {}", email, role);
    }
}
