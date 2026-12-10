package com.helpdesk.ticket;

import com.helpdesk.auth.JwtTokenService;
import com.helpdesk.user.Role;
import com.helpdesk.user.User;
import com.helpdesk.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("dev")
class TicketIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtTokenService jwtTokenService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ObjectMapper objectMapper;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void ticketLifecycle_createUpdateAssignResolveReopenAndClose() throws Exception {
        User employee = userRepository.findByEmailIgnoreCase("employee@helpdesk.com").orElseThrow();
        User agent = userRepository.findByEmailIgnoreCase("agent@helpdesk.com").orElseThrow();

        String employeeToken = jwtTokenService.generateToken(employee);
        String agentToken = jwtTokenService.generateToken(agent);

        String createPayload = """
                {
                  "title": "Cannot access internal Git server",
                  "description": "SSH authentication fails with permission denied since this morning.",
                  "priority": "HIGH",
                  "category": "ACCESS"
                }
                """;

        MvcResult createdResult = mockMvc.perform(post("/api/v1/tickets")
                        .header("Authorization", "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.ticketNumber").value(notNullValue()))
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.priority").value("HIGH"))
                .andExpect(jsonPath("$.category").value("ACCESS"))
                .andExpect(jsonPath("$.createdBy.email").value("employee@helpdesk.com"))
                .andReturn();

        JsonNode createdJson = objectMapper.readTree(createdResult.getResponse().getContentAsString());
        long ticketId = createdJson.get("id").asLong();
        String ticketNumber = createdJson.get("ticketNumber").asString();

        String updatePayload = """
                {
                  "title": "Cannot access internal Git server via SSH",
                  "description": "SSH key authentication fails across all repositories since 9 AM.",
                  "priority": "URGENT",
                  "category": "ACCESS"
                }
                """;

        mockMvc.perform(put("/api/v1/tickets/{id}", ticketId)
                        .header("Authorization", "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updatePayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.priority").value("URGENT"))
                .andExpect(jsonPath("$.title").value("Cannot access internal Git server via SSH"));

        mockMvc.perform(get("/api/v1/tickets")
                        .header("Authorization", "Bearer " + agentToken)
                        .param("status", "OPEN")
                        .param("priority", "URGENT")
                        .param("category", "ACCESS")
                        .param("unassignedOnly", "true")
                        .param("search", ticketNumber))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(ticketId));

        mockMvc.perform(patch("/api/v1/tickets/{id}/assign", ticketId)
                        .header("Authorization", "Bearer " + agentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assigneeId\": " + agent.getId() + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.assignedTo.email").value("agent@helpdesk.com"));

        mockMvc.perform(put("/api/v1/tickets/{id}", ticketId)
                        .header("Authorization", "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updatePayload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Employees can only edit tickets while in OPEN status"));

        String resolvePayload = """
                {
                  "status": "RESOLVED",
                  "resolutionNotes": "Re-synced SSH public key in identity directory."
                }
                """;

        mockMvc.perform(patch("/api/v1/tickets/{id}/status", ticketId)
                        .header("Authorization", "Bearer " + agentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(resolvePayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"))
                .andExpect(jsonPath("$.resolutionNotes").value("Re-synced SSH public key in identity directory."))
                .andExpect(jsonPath("$.resolvedAt").value(notNullValue()));

        mockMvc.perform(patch("/api/v1/tickets/{id}/status", ticketId)
                        .header("Authorization", "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"IN_PROGRESS\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.resolvedAt").value(nullValue()));

        mockMvc.perform(patch("/api/v1/tickets/{id}/status", ticketId)
                        .header("Authorization", "Bearer " + agentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"RESOLVED\", \"resolutionNotes\": \"Confirmed working\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"));

        mockMvc.perform(patch("/api/v1/tickets/{id}/status", ticketId)
                        .header("Authorization", "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"CLOSED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"))
                .andExpect(jsonPath("$.closedAt").value(notNullValue()));

        mockMvc.perform(patch("/api/v1/tickets/{id}/status", ticketId)
                        .header("Authorization", "Bearer " + agentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"OPEN\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rbacAndValidation_shouldEnforceTicketPermissionsAndInputConstraints() throws Exception {
        User employee = userRepository.findByEmailIgnoreCase("employee@helpdesk.com").orElseThrow();
        User otherEmployee = getOrCreateUser("second.employee@helpdesk.com", Role.EMPLOYEE);
        User agent = userRepository.findByEmailIgnoreCase("agent@helpdesk.com").orElseThrow();

        String employeeToken = jwtTokenService.generateToken(employee);
        String otherEmployeeToken = jwtTokenService.generateToken(otherEmployee);
        String agentToken = jwtTokenService.generateToken(agent);

        mockMvc.perform(get("/api/v1/tickets"))
                .andExpect(status().isUnauthorized());

        MvcResult createdResult = mockMvc.perform(post("/api/v1/tickets")
                        .header("Authorization", "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Monitor display flickering",
                                  "description": "External monitor flickers every few minutes over HDMI.",
                                  "category": "HARDWARE"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.priority").value("MEDIUM"))
                .andReturn();

        long ticketId = objectMapper.readTree(createdResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/v1/tickets/{id}", ticketId)
                        .header("Authorization", "Bearer " + otherEmployeeToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/tickets")
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].createdBy.email", everyItem(is("employee@helpdesk.com"))));

        mockMvc.perform(patch("/api/v1/tickets/{id}/assign", ticketId)
                        .header("Authorization", "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assigneeId\": " + agent.getId() + "}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/v1/tickets/{id}/status", ticketId)
                        .header("Authorization", "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"IN_PROGRESS\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/tickets")
                        .header("Authorization", "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"bad\", \"description\": \"short\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.fieldErrors").isArray());

        mockMvc.perform(get("/api/v1/tickets/999999")
                        .header("Authorization", "Bearer " + agentToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/tickets")
                        .header("Authorization", "Bearer " + agentToken)
                        .param("search", "%"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty());
    }

    private User getOrCreateUser(String email, Role role) {
        return userRepository.findByEmailIgnoreCase(email).orElseGet(() -> {
            User user = new User();
            user.setFullName("Second Employee");
            user.setEmail(email);
            user.setPasswordHash(passwordEncoder.encode("Password@123"));
            user.setRole(role);
            user.setDepartment("Marketing");
            user.setActive(true);
            return userRepository.save(user);
        });
    }
}
