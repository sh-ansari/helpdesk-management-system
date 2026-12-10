package com.helpdesk.user;

import com.helpdesk.common.dto.PageResponse;
import com.helpdesk.common.exception.BusinessRuleException;
import com.helpdesk.common.exception.DuplicateResourceException;
import com.helpdesk.common.exception.ResourceNotFoundException;
import com.helpdesk.user.dto.AgentSummaryResponse;
import com.helpdesk.user.dto.CreateUserRequest;
import com.helpdesk.user.dto.UpdateUserRequest;
import com.helpdesk.user.dto.UpdateUserStatusRequest;
import com.helpdesk.user.dto.UserResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class UserService {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "id", "fullName", "email", "role", "department", "active", "createdAt", "updatedAt"
    );

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional(readOnly = true)
    public PageResponse<UserResponse> getUsers(
            Role role,
            Boolean active,
            String search,
            int page,
            int size,
            String sortBy,
            String sortDir) {
        if (!ALLOWED_SORT_FIELDS.contains(sortBy)) {
            throw new BusinessRuleException("Invalid sort field: '" + sortBy + "'");
        }

        Sort.Direction direction = "asc".equalsIgnoreCase(sortDir) ? Sort.Direction.ASC : Sort.Direction.DESC;
        Pageable pageable = PageRequest.of(page, size, Sort.by(direction, sortBy));
        Specification<User> spec = UserSpecification.withFilters(role, active, search);

        Page<UserResponse> result = userRepository.findAll(spec, pageable).map(UserResponse::from);
        return PageResponse.from(result);
    }

    @Transactional(readOnly = true)
    public List<AgentSummaryResponse> getActiveSupportAgents() {
        return userRepository.findAllByRoleAndActiveTrueOrderByFullNameAsc(Role.SUPPORT_AGENT)
                .stream()
                .map(AgentSummaryResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public UserResponse getUserById(Long id, String currentUserEmail, boolean isAdmin) {
        User user = findUserOrThrow(id);
        if (!isAdmin && !user.getEmail().equalsIgnoreCase(currentUserEmail)) {
            throw new AccessDeniedException("You do not have permission to view this user");
        }
        return UserResponse.from(user);
    }

    @Transactional
    public UserResponse createUser(CreateUserRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new DuplicateResourceException("An account with email '" + normalizedEmail + "' already exists");
        }

        User user = new User();
        user.setFullName(request.fullName().trim());
        user.setEmail(normalizedEmail);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(request.role());
        user.setDepartment(normalizeOptional(request.department()));
        user.setActive(true);

        return UserResponse.from(userRepository.save(user));
    }

    @Transactional
    public UserResponse updateUser(Long id, UpdateUserRequest request) {
        User user = findUserOrThrow(id);

        if (user.getRole() == Role.ADMIN
                && request.role() != Role.ADMIN
                && user.isActive()
                && userRepository.countByRoleAndActiveTrue(Role.ADMIN) <= 1) {
            throw new BusinessRuleException("Cannot demote the last active admin");
        }

        user.setFullName(request.fullName().trim());
        user.setRole(request.role());
        user.setDepartment(normalizeOptional(request.department()));

        return UserResponse.from(userRepository.save(user));
    }

    @Transactional
    public UserResponse updateUserStatus(Long id, UpdateUserStatusRequest request, String currentUserEmail) {
        User user = findUserOrThrow(id);

        if (!request.active()) {
            if (user.getEmail().equalsIgnoreCase(currentUserEmail)) {
                throw new BusinessRuleException("You cannot deactivate your own account");
            }
            if (user.getRole() == Role.ADMIN
                    && user.isActive()
                    && userRepository.countByRoleAndActiveTrue(Role.ADMIN) <= 1) {
                throw new BusinessRuleException("Cannot deactivate the last active admin");
            }
        }

        user.setActive(request.active());
        return UserResponse.from(userRepository.save(user));
    }

    private User findUserOrThrow(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", id));
    }

    private String normalizeOptional(String value) {
        return (value != null && !value.isBlank()) ? value.trim() : null;
    }
}
