package com.helpdesk.auth;

import com.helpdesk.user.Role;
import com.helpdesk.user.User;
import com.helpdesk.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CustomUserDetailsServiceTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private CustomUserDetailsService userDetailsService;

    @Test
    void loadUserByUsername_shouldReturnEnabledUserWithRoleAuthority() {
        User user = new User();
        user.setEmail("agent@helpdesk.com");
        user.setPasswordHash("bcrypt-hash");
        user.setRole(Role.SUPPORT_AGENT);
        user.setActive(true);

        when(userRepository.findByEmailIgnoreCase("agent@helpdesk.com")).thenReturn(Optional.of(user));

        UserDetails details = userDetailsService.loadUserByUsername(" agent@helpdesk.com ");

        assertThat(details.getUsername()).isEqualTo("agent@helpdesk.com");
        assertThat(details.getPassword()).isEqualTo("bcrypt-hash");
        assertThat(details.isEnabled()).isTrue();
        assertThat(details.getAuthorities())
                .extracting("authority")
                .containsExactly("ROLE_SUPPORT_AGENT");
    }

    @Test
    void loadUserByUsername_shouldMarkUserDisabledWhenInactive() {
        User user = new User();
        user.setEmail("disabled@helpdesk.com");
        user.setPasswordHash("bcrypt-hash");
        user.setRole(Role.EMPLOYEE);
        user.setActive(false);

        when(userRepository.findByEmailIgnoreCase("disabled@helpdesk.com")).thenReturn(Optional.of(user));

        UserDetails details = userDetailsService.loadUserByUsername("disabled@helpdesk.com");

        assertThat(details.isEnabled()).isFalse();
    }

    @Test
    void loadUserByUsername_shouldThrowWhenEmailNotFound() {
        when(userRepository.findByEmailIgnoreCase("unknown@helpdesk.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userDetailsService.loadUserByUsername("unknown@helpdesk.com"))
                .isInstanceOf(UsernameNotFoundException.class);
    }
}
