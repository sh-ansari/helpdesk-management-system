package com.helpdesk.user;

import com.helpdesk.common.dto.PageResponse;
import com.helpdesk.common.exception.BusinessRuleException;
import com.helpdesk.common.exception.DuplicateResourceException;
import com.helpdesk.user.dto.AgentSummaryResponse;
import com.helpdesk.user.dto.CreateUserRequest;
import com.helpdesk.user.dto.UpdateUserRequest;
import com.helpdesk.user.dto.UpdateUserStatusRequest;
import com.helpdesk.user.dto.UserResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UserService userService;

    @Test
    @SuppressWarnings("unchecked")
    void getUsers_shouldReturnPagedUsers() {
        User user = createUser(1L, "alice@helpdesk.com", Role.EMPLOYEE, true);
        Page<User> page = new PageImpl<>(List.of(user));
        when(userRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(page);

        PageResponse<UserResponse> response = userService.getUsers(Role.EMPLOYEE, true, "alice", 0, 10, "createdAt", "desc");

        assertThat(response.content()).hasSize(1);
        assertThat(response.content().get(0).email()).isEqualTo("alice@helpdesk.com");
    }

    @Test
    void getUsers_shouldThrowWhenSortFieldIsInvalid() {
        assertThatThrownBy(() -> userService.getUsers(null, null, null, 0, 10, "passwordHash", "asc"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Invalid sort field");
    }

    @Test
    void getActiveSupportAgents_shouldReturnMappedAgents() {
        User agent = createUser(2L, "agent@helpdesk.com", Role.SUPPORT_AGENT, true);
        when(userRepository.findAllByRoleAndActiveTrueOrderByFullNameAsc(Role.SUPPORT_AGENT))
                .thenReturn(List.of(agent));

        List<AgentSummaryResponse> agents = userService.getActiveSupportAgents();

        assertThat(agents).hasSize(1);
        assertThat(agents.get(0).email()).isEqualTo("agent@helpdesk.com");
    }

    @Test
    void getUserById_shouldDenyNonAdminAccessingAnotherUser() {
        User other = createUser(5L, "other@helpdesk.com", Role.EMPLOYEE, true);
        when(userRepository.findById(5L)).thenReturn(Optional.of(other));

        assertThatThrownBy(() -> userService.getUserById(5L, "alice@helpdesk.com", false))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void getUserById_shouldAllowUserAccessingOwnProfile() {
        User self = createUser(5L, "alice@helpdesk.com", Role.EMPLOYEE, true);
        when(userRepository.findById(5L)).thenReturn(Optional.of(self));

        UserResponse response = userService.getUserById(5L, "alice@helpdesk.com", false);

        assertThat(response.id()).isEqualTo(5L);
    }

    @Test
    void createUser_shouldSaveUserWithEncodedPasswordAndNormalizedEmail() {
        CreateUserRequest request = new CreateUserRequest("Bob Agent", "Bob@Helpdesk.com", "Secret@123", Role.SUPPORT_AGENT, "IT");
        when(userRepository.existsByEmailIgnoreCase("bob@helpdesk.com")).thenReturn(false);
        when(passwordEncoder.encode("Secret@123")).thenReturn("encoded-pass");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(12L);
            return u;
        });

        UserResponse response = userService.createUser(request);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertThat(captor.getValue().getEmail()).isEqualTo("bob@helpdesk.com");
        assertThat(captor.getValue().getPasswordHash()).isEqualTo("encoded-pass");
        assertThat(response.role()).isEqualTo(Role.SUPPORT_AGENT);
    }

    @Test
    void createUser_shouldThrowWhenEmailAlreadyExists() {
        CreateUserRequest request = new CreateUserRequest("Bob", "bob@helpdesk.com", "Secret@123", Role.EMPLOYEE, null);
        when(userRepository.existsByEmailIgnoreCase("bob@helpdesk.com")).thenReturn(true);

        assertThatThrownBy(() -> userService.createUser(request))
                .isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    void updateUser_shouldPreventDemotingLastActiveAdmin() {
        User admin = createUser(1L, "admin@helpdesk.com", Role.ADMIN, true);
        when(userRepository.findById(1L)).thenReturn(Optional.of(admin));
        when(userRepository.countByRoleAndActiveTrue(Role.ADMIN)).thenReturn(1L);

        UpdateUserRequest request = new UpdateUserRequest("Admin", Role.EMPLOYEE, "IT");

        assertThatThrownBy(() -> userService.updateUser(1L, request))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("last active admin");
    }

    @Test
    void updateUserStatus_shouldPreventDeactivatingOwnAccount() {
        User admin = createUser(1L, "admin@helpdesk.com", Role.ADMIN, true);
        when(userRepository.findById(1L)).thenReturn(Optional.of(admin));

        assertThatThrownBy(() -> userService.updateUserStatus(1L, new UpdateUserStatusRequest(false), "admin@helpdesk.com"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("own account");
    }

    @Test
    void updateUserStatus_shouldPreventDeactivatingLastActiveAdmin() {
        User otherAdmin = createUser(2L, "admin2@helpdesk.com", Role.ADMIN, true);
        when(userRepository.findById(2L)).thenReturn(Optional.of(otherAdmin));
        when(userRepository.countByRoleAndActiveTrue(Role.ADMIN)).thenReturn(1L);

        assertThatThrownBy(() -> userService.updateUserStatus(2L, new UpdateUserStatusRequest(false), "admin@helpdesk.com"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("last active admin");
    }

    private User createUser(Long id, String email, Role role, boolean active) {
        User user = new User();
        user.setId(id);
        user.setFullName("Test User");
        user.setEmail(email);
        user.setPasswordHash("hashed");
        user.setRole(role);
        user.setDepartment("IT");
        user.setActive(active);
        return user;
    }
}
