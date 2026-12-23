package com.fleetflow.platform;

import com.fleetflow.identity.AppUser;
import com.fleetflow.identity.AppUserRepository;
import com.fleetflow.identity.AuthService;
import com.fleetflow.identity.EmailOwnershipGuard;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Creates the platform administrator from configuration (PLATFORM_ADMIN_EMAIL / PLATFORM_ADMIN_PASSWORD). */
@Component
public class PlatformAdminSeeder implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(PlatformAdminSeeder.class);

    private final AppUserRepository users;
    private final PasswordEncoder encoder;
    private final EmailOwnershipGuard emailGuard;
    private final String email;
    private final String password;

    public PlatformAdminSeeder(AppUserRepository users, PasswordEncoder encoder, EmailOwnershipGuard emailGuard,
                               @Value("${fleetflow.platform-admin.email:}") String email,
                               @Value("${fleetflow.platform-admin.password:}") String password) {
        this.users = users; this.encoder = encoder; this.emailGuard = emailGuard;
        this.email = email; this.password = password;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (email.isBlank() || password.isBlank()) return;
        String normalized = AuthService.normalizeEmail(email);
        if (users.findByEmail(normalized).isEmpty()) {
            emailGuard.assertEmailAvailableForWrite(normalized, null);
            users.save(new AppUser(normalized, "Platform Administrator", encoder.encode(password), true));
            log.info("Platform administrator account created for {}", normalized);
        }
    }
}
