package com.waihang.esp.security;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class DemoAccountInitializerTest {
    private final AppUserRepository users = mock(AppUserRepository.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);

    @Test
    void createsASupportAccount() {
        when(encoder.encode("a-long-demo-password")).thenReturn("hash");

        new DemoAccountInitializer(users, encoder, "a-long-demo-password").run(null);

        ArgumentCaptor<AppUser> saved = ArgumentCaptor.forClass(AppUser.class);
        verify(users).save(saved.capture());
        assertEquals(Role.SUPPORT, saved.getValue().getRole());
        assertEquals("hash", saved.getValue().getPasswordHash());
    }

    @Test
    void leavesAnExistingAccountUnchanged() {
        when(users.existsByEmailIgnoreCase(DemoAccountInitializer.EMAIL)).thenReturn(true);

        new DemoAccountInitializer(users, encoder, "a-long-demo-password").run(null);

        verify(users, never()).save(any());
    }

    @Test
    void refusesAShortPassword() {
        DemoAccountInitializer initializer = new DemoAccountInitializer(users, encoder, "short");

        assertThrows(IllegalStateException.class, () -> initializer.run(null));
        verify(users, never()).save(any());
    }
}
