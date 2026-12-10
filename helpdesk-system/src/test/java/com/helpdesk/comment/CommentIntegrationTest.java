package com.helpdesk.comment;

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

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("dev")
class CommentIntegrationTest {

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
    void comments_shouldEnforceVisibilityAndClosedTicketRules() throws Exception {
        User employee = userRepository.findByEmailIgnoreCase("employee@helpdesk.com").orElseThrow();
        User otherEmployee = getOrCreateUser("comment.other@helpdesk.com", Role.EMPLOYEE);
        User agent = userRepository.findByEmailIgnoreCase("agent@helpdesk.com").orElseThrow();

        String employeeToken = jwtTokenService.generateToken(employee);
        String otherEmployeeToken = jwtTokenService.generateToken(otherEmployee);
        String agentToken = jwtTokenService.generateToken(agent);

        MvcResult createdTicket = mockMvc.perform(post("/api/v1/tickets")
                        .header("Authorization", "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Printer offline on 4th floor",
                                  "description": "Shared network printer is unreachable from macOS laptops.",
                                  "priority": "MEDIUM",
                                  "category": "HARDWARE"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        long ticketId = objectMapper.readTree(createdTicket.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/v1/tickets/{ticketId}/comments", ticketId)
                        .header("Authorization", "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"body\": \"Tried restarting print spooler.\", \"internal\": false}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.internal").value(false))
                .andExpect(jsonPath("$.author.email").value("employee@helpdesk.com"));

        mockMvc.perform(post("/api/v1/tickets/{ticketId}/comments", ticketId)
                        .header("Authorization", "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"body\": \"Attempting internal note\", \"internal\": true}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/tickets/{ticketId}/comments", ticketId)
                        .header("Authorization", "Bearer " + agentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"body\": \"Checking switch port MAC table\", \"internal\": true}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.internal").value(true));

        mockMvc.perform(get("/api/v1/tickets/{ticketId}/comments", ticketId)
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].body").value("Tried restarting print spooler."));

        mockMvc.perform(get("/api/v1/tickets/{ticketId}/comments", ticketId)
                        .header("Authorization", "Bearer " + agentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        mockMvc.perform(get("/api/v1/tickets/{ticketId}/comments", ticketId)
                        .header("Authorization", "Bearer " + otherEmployeeToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/v1/tickets/{id}/status", ticketId)
                        .header("Authorization", "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"CLOSED\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/tickets/{ticketId}/comments", ticketId)
                        .header("Authorization", "Bearer " + agentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"body\": \"Late note\", \"internal\": false}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Cannot add comments to a closed ticket"));
    }

    private User getOrCreateUser(String email, Role role) {
        return userRepository.findByEmailIgnoreCase(email).orElseGet(() -> {
            User user = new User();
            user.setFullName("Other Employee");
            user.setEmail(email);
            user.setPasswordHash(passwordEncoder.encode("Password@123"));
            user.setRole(role);
            user.setDepartment("Operations");
            user.setActive(true);
            return userRepository.save(user);
        });
    }
}
