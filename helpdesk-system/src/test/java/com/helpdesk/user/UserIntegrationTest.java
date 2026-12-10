package com.helpdesk.user;

import com.helpdesk.auth.JwtTokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("dev")
class UserIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtTokenService jwtTokenService;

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
    void admin_canCreateListUpdateAndDeactivateUsers() throws Exception {
        User admin = userRepository.findByEmailIgnoreCase("admin@helpdesk.com").orElseThrow();
        String adminToken = jwtTokenService.generateToken(admin);

        String createPayload = """
                {
                  "fullName": "Phase2 Support User",
                  "email": "phase2.agent@helpdesk.com",
                  "password": "Password@123",
                  "role": "SUPPORT_AGENT",
                  "department": "Network"
                }
                """;

        MvcResult created = mockMvc.perform(post("/api/v1/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("phase2.agent@helpdesk.com"))
                .andExpect(jsonPath("$.role").value("SUPPORT_AGENT"))
                .andReturn();

        JsonNode createdNode = objectMapper.readTree(created.getResponse().getContentAsString());
        long userId = createdNode.get("id").asLong();

        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("role", "SUPPORT_AGENT")
                        .param("search", "phase2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].email").value("phase2.agent@helpdesk.com"));

        String updatePayload = """
                {
                  "fullName": "Phase2 Updated User",
                  "role": "EMPLOYEE",
                  "department": "Operations"
                }
                """;

        mockMvc.perform(put("/api/v1/users/{id}", userId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updatePayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Phase2 Updated User"))
                .andExpect(jsonPath("$.role").value("EMPLOYEE"));

        mockMvc.perform(patch("/api/v1/users/{id}/status", userId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\": false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
    }

    @Test
    void rbac_shouldEnforceRoleRestrictionsOnUserEndpoints() throws Exception {
        User employee = userRepository.findByEmailIgnoreCase("employee@helpdesk.com").orElseThrow();
        User agent = userRepository.findByEmailIgnoreCase("agent@helpdesk.com").orElseThrow();
        User admin = userRepository.findByEmailIgnoreCase("admin@helpdesk.com").orElseThrow();

        String employeeToken = jwtTokenService.generateToken(employee);
        String agentToken = jwtTokenService.generateToken(agent);

        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/users/agents")
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/users/agents")
                        .header("Authorization", "Bearer " + agentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].email").value("agent@helpdesk.com"));

        mockMvc.perform(get("/api/v1/users/{id}", employee.getId())
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("employee@helpdesk.com"));

        mockMvc.perform(get("/api/v1/users/{id}", admin.getId())
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void jwtValidation_shouldRejectDeactivatedUsersAndEnforceLiveDbRole() throws Exception {
        User admin = userRepository.findByEmailIgnoreCase("admin@helpdesk.com").orElseThrow();
        String adminToken = jwtTokenService.generateToken(admin);

        String createPayload = """
                {
                  "fullName": "Security Test Admin",
                  "email": "sec.admin@helpdesk.com",
                  "password": "Password@123",
                  "role": "ADMIN",
                  "department": "Security"
                }
                """;

        MvcResult created = mockMvc.perform(post("/api/v1/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isCreated())
                .andReturn();

        long userId = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();
        User createdUser = userRepository.findById(userId).orElseThrow();
        String existingToken = jwtTokenService.generateToken(createdUser);

        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + existingToken))
                .andExpect(status().isOk());

        // Demote user to EMPLOYEE while their previously issued ADMIN JWT is still valid
        String demotePayload = """
                {
                  "fullName": "Security Test Employee",
                  "role": "EMPLOYEE",
                  "department": "Security"
                }
                """;
        mockMvc.perform(put("/api/v1/users/{id}", userId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(demotePayload))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + existingToken))
                .andExpect(status().isForbidden());

        // Deactivate user and confirm existing JWT is immediately rejected with 401
        mockMvc.perform(patch("/api/v1/users/{id}/status", userId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\": false}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/tickets")
                        .header("Authorization", "Bearer " + existingToken))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/dashboard/summary")
                        .header("Authorization", "Bearer " + existingToken))
                .andExpect(status().isUnauthorized());
    }
}
