package com.waihang.esp.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Creates a support account for local demos. Only active when app.demo.enabled is true. */
@Component
@ConditionalOnProperty(name = "app.demo.enabled", havingValue = "true")
public class DemoAccountInitializer implements ApplicationRunner {
    static final String EMAIL = "support@example.com";
    private static final Logger log = LoggerFactory.getLogger(DemoAccountInitializer.class);

    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final String password;

    public DemoAccountInitializer(AppUserRepository users, PasswordEncoder passwordEncoder,
                                  @Value("${app.demo.support-password:}") String password) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (password.length() < 12 || password.length() > 72) {
            throw new IllegalStateException("Demo mode needs DEMO_SUPPORT_PASSWORD of 12 to 72 characters.");
        }
        if (users.existsByEmailIgnoreCase(EMAIL)) {
            log.info("Demo account {} already exists; leaving it unchanged", EMAIL);
            return;
        }
        users.save(new AppUser("Demo Support", EMAIL, passwordEncoder.encode(password), Role.SUPPORT));
        log.warn("Demo mode: created support account {}. Do not use demo mode in production.", EMAIL);
    }
}
