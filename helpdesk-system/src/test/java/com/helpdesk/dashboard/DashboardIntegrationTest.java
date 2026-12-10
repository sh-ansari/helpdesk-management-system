package com.helpdesk.dashboard;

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
import tools.jackson.databind.ObjectMapper;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("dev")
class DashboardIntegrationTest {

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
    void summary_shouldReturnRoleScopedCountsForEmployeeAndGlobalCountsForAgent() throws Exception {
        User scopedEmployee = getOrCreateUser("dashboard.emp@helpdesk.com", Role.EMPLOYEE);
        User admin = userRepository.findByEmailIgnoreCase("admin@helpdesk.com").orElseThrow();
        User agent = userRepository.findByEmailIgnoreCase("agent@helpdesk.com").orElseThrow();

        String scopedEmpToken = jwtTokenService.generateToken(scopedEmployee);
        String adminToken = jwtTokenService.generateToken(admin);
        String agentToken = jwtTokenService.generateToken(agent);

        MvcResult adminTicketResult = mockMvc.perform(post("/api/v1/tickets")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Firewall rule update required",
                                  "description": "Allow staging build server access to artifact repository.",
                                  "priority": "HIGH",
                                  "category": "NETWORK"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        long adminTicketId = objectMapper.readTree(adminTicketResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(patch("/api/v1/tickets/{id}/assign", adminTicketId)
                        .header("Authorization", "Bearer " + agentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assigneeId\": " + agent.getId() + "}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/tickets")
                        .header("Authorization", "Bearer " + scopedEmpToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Request IntelliJ license renewal",
                                  "description": "My IDE license expires next week and needs renewal.",
                                  "priority": "LOW",
                                  "category": "SOFTWARE"
                                }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/dashboard/summary")
                        .header("Authorization", "Bearer " + scopedEmpToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalTickets").value(1))
                .andExpect(jsonPath("$.openTickets").value(1))
                .andExpect(jsonPath("$.unassignedTickets").value(1))
                .andExpect(jsonPath("$.myAssignedActiveTickets").value(0))
                .andExpect(jsonPath("$.ticketsByPriority.LOW").value(1))
                .andExpect(jsonPath("$.ticketsByCategory.SOFTWARE").value(1))
                .andExpect(jsonPath("$.recentTickets[0].createdBy.email").value("dashboard.emp@helpdesk.com"));

        mockMvc.perform(get("/api/v1/dashboard/summary")
                        .header("Authorization", "Bearer " + agentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalTickets").value(greaterThanOrEqualTo(2)))
                .andExpect(jsonPath("$.myAssignedActiveTickets").value(greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.ticketsByPriority.HIGH").value(greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.ticketsByCategory.NETWORK").value(greaterThanOrEqualTo(1)));
    }

    @Test
    void summary_shouldRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/dashboard/summary"))
                .andExpect(status().isUnauthorized());
    }

    private User getOrCreateUser(String email, Role role) {
        return userRepository.findByEmailIgnoreCase(email).orElseGet(() -> {
            User user = new User();
            user.setFullName("Dashboard Employee");
            user.setEmail(email);
            user.setPasswordHash(passwordEncoder.encode("Password@123"));
            user.setRole(role);
            user.setDepartment("QA");
            user.setActive(true);
            return userRepository.save(user);
        });
    }
}
