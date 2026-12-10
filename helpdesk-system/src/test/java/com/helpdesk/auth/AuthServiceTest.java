package com.helpdesk.auth;

import com.helpdesk.auth.dto.AuthResponse;
import com.helpdesk.auth.dto.LoginRequest;
import com.helpdesk.auth.dto.RegisterRequest;
import com.helpdesk.auth.dto.UserProfileResponse;
import com.helpdesk.common.exception.DuplicateResourceException;
import com.helpdesk.common.exception.ResourceNotFoundException;
import com.helpdesk.user.Role;
import com.helpdesk.user.User;
import com.helpdesk.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private AuthenticationManager authenticationManager;
    @Mock
    private JwtTokenService jwtTokenService;

    @InjectMocks
    private AuthService authService;

    @Test
    void register_shouldCreateEmployeeWithEncodedPasswordAndReturnJwt() {
        RegisterRequest request = new RegisterRequest("  Alice Smith ", "Alice@Helpdesk.com ", "Secret@123", " Finance ");

        when(userRepository.existsByEmailIgnoreCase("alice@helpdesk.com")).thenReturn(false);
        when(passwordEncoder.encode("Secret@123")).thenReturn("$2a$10$hashed");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            saved.setId(10L);
            return saved;
        });
        when(jwtTokenService.generateToken(any(User.class))).thenReturn("jwt-token");
        when(jwtTokenService.getExpirationSeconds()).thenReturn(86400L);

        AuthResponse response = authService.register(request);

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());

        User persisted = userCaptor.getValue();
        assertThat(persisted.getFullName()).isEqualTo("Alice Smith");
        assertThat(persisted.getEmail()).isEqualTo("alice@helpdesk.com");
        assertThat(persisted.getPasswordHash()).isEqualTo("$2a$10$hashed");
        assertThat(persisted.getRole()).isEqualTo(Role.EMPLOYEE);
        assertThat(persisted.getDepartment()).isEqualTo("Finance");
        assertThat(persisted.isActive()).isTrue();

        assertThat(response.accessToken()).isEqualTo("jwt-token");
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.expiresIn()).isEqualTo(86400L);
        assertThat(response.user().id()).isEqualTo(10L);
        assertThat(response.user().role()).isEqualTo(Role.EMPLOYEE);
    }

    @Test
    void register_shouldThrowDuplicateResourceExceptionWhenEmailAlreadyExists() {
        RegisterRequest request = new RegisterRequest("Alice", "alice@helpdesk.com", "Secret@123", null);
        when(userRepository.existsByEmailIgnoreCase("alice@helpdesk.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("alice@helpdesk.com");

        verify(userRepository, never()).save(any());
    }

    @Test
    void login_shouldAuthenticateAndReturnBearerToken() {
        LoginRequest request = new LoginRequest("Agent@Helpdesk.com", "Agent@123");
        User user = createUser(2L, "agent@helpdesk.com", Role.SUPPORT_AGENT, true);

        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenReturn(mock(Authentication.class));
        when(userRepository.findByEmailIgnoreCase("agent@helpdesk.com")).thenReturn(Optional.of(user));
        when(jwtTokenService.generateToken(user)).thenReturn("agent-jwt");
        when(jwtTokenService.getExpirationSeconds()).thenReturn(86400L);

        AuthResponse response = authService.login(request);

        assertThat(response.accessToken()).isEqualTo("agent-jwt");
        assertThat(response.user().email()).isEqualTo("agent@helpdesk.com");
        assertThat(response.user().role()).isEqualTo(Role.SUPPORT_AGENT);
    }

    @Test
    void login_shouldThrowWhenCredentialsAreInvalid() {
        LoginRequest request = new LoginRequest("agent@helpdesk.com", "wrong");
        when(authenticationManager.authenticate(any()))
                .thenThrow(new BadCredentialsException("Bad credentials"));

        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void getCurrentUser_shouldReturnProfileWhenActive() {
        User user = createUser(1L, "admin@helpdesk.com", Role.ADMIN, true);
        when(userRepository.findByEmailIgnoreCase("admin@helpdesk.com")).thenReturn(Optional.of(user));

        UserProfileResponse profile = authService.getCurrentUser("admin@helpdesk.com");

        assertThat(profile.id()).isEqualTo(1L);
        assertThat(profile.role()).isEqualTo(Role.ADMIN);
    }

    @Test
    void getCurrentUser_shouldThrowAccessDeniedWhenDeactivated() {
        User user = createUser(1L, "inactive@helpdesk.com", Role.EMPLOYEE, false);
        when(userRepository.findByEmailIgnoreCase("inactive@helpdesk.com")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.getCurrentUser("inactive@helpdesk.com"))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void getCurrentUser_shouldThrowNotFoundWhenMissing() {
        when(userRepository.findByEmailIgnoreCase("missing@helpdesk.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.getCurrentUser("missing@helpdesk.com"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    private User createUser(Long id, String email, Role role, boolean active) {
        User user = new User();
        user.setId(id);
        user.setFullName("Test User");
        user.setEmail(email);
        user.setPasswordHash("hashed");
        user.setRole(role);
        user.setActive(active);
        return user;
    }
}
