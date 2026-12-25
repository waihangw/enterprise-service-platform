package com.waihang.esp.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CustomUserDetailsServiceTest {
    private final AppUserRepository users = mock(AppUserRepository.class);
    private final CustomUserDetailsService service = new CustomUserDetailsService(users);

    @Test
    void mapsStoredAccountToSpringUserDetails() {
        AppUser account = new AppUser("Support Agent", "support@example.com", "$2a$hash", Role.SUPPORT);
        when(users.findByEmailIgnoreCase("support@example.com")).thenReturn(Optional.of(account));

        UserDetails details = service.loadUserByUsername("support@example.com");

        assertEquals("support@example.com", details.getUsername());
        assertEquals("$2a$hash", details.getPassword());
        assertTrue(details.isEnabled());
        assertTrue(details.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_SUPPORT")));
    }

    @Test
    void disabledAccountRemainsDisabledInUserDetails() {
        AppUser account = new AppUser("Former Agent", "former@example.com", "$2a$hash", Role.USER);
        ReflectionTestUtils.setField(account, "enabled", false);
        when(users.findByEmailIgnoreCase("former@example.com")).thenReturn(Optional.of(account));

        UserDetails details = service.loadUserByUsername("former@example.com");

        assertFalse(details.isEnabled());
    }

    @Test
    void rejectsUnknownEmail() {
        when(users.findByEmailIgnoreCase("missing@example.com")).thenReturn(Optional.empty());

        assertThrows(UsernameNotFoundException.class,
                () -> service.loadUserByUsername("missing@example.com"));
    }
}
