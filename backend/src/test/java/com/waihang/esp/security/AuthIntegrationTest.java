package com.waihang.esp.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"app.outbox.publisher.enabled=false", "app.kafka.consumer.enabled=false"})
@AutoConfigureMockMvc
class AuthIntegrationTest {
    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> System.getenv().getOrDefault(
                "TEST_DB_URL", "jdbc:postgresql://localhost:5432/enterprise_service"));
        registry.add("spring.datasource.username", () -> System.getenv().getOrDefault("TEST_DB_USERNAME", "esp_user"));
        registry.add("spring.datasource.password", () -> System.getenv().getOrDefault("TEST_DB_PASSWORD", "esp_local_password"));
    }

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired AppUserRepository users;

    @BeforeEach
    void cleanUsers() { users.deleteAll(); }

    @Test
    void registersUserHashesPasswordAndIssuesJwt() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Portfolio User","email":"user@example.com","password":"Correct-Horse-42!"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("USER"));

        AppUser saved = users.findByEmailIgnoreCase("user@example.com").orElseThrow();
        org.junit.jupiter.api.Assertions.assertNotEquals("Correct-Horse-42!", saved.getPasswordHash());
        org.junit.jupiter.api.Assertions.assertTrue(saved.getPasswordHash().startsWith("$2"));

        String response = mockMvc.perform(post("/api/auth/token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"USER@example.com","password":"Correct-Horse-42!"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(1800))
                .andExpect(jsonPath("$.role").value("USER"))
                .andReturn().getResponse().getContentAsString();

        JsonNode token = objectMapper.readTree(response);
        mockMvc.perform(get("/api/service-requests")
                        .header("Authorization", "Bearer " + token.get("accessToken").asText()))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/service-requests")
                        .header("Authorization", "Bearer " + token.get("accessToken").asText())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"vehicleId":1,"title":"Test","description":"Test","mileage":1}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void rejectsDuplicateRegistration() throws Exception {
        String body = """
                {"fullName":"Portfolio User","email":"user@example.com","password":"Correct-Horse-42!"}
                """;
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Other User","email":"USER@example.com","password":"Another-Strong-42!"}
                                """))
                .andExpect(status().isConflict());
    }

    @Test
    void rejectsInvalidCredentialsWithoutIssuingToken() throws Exception {
        mockMvc.perform(post("/api/auth/token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"unknown@example.com","password":"Wrong-Password-42!"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password."));
    }

    @Test
    void protectsPrivateEndpointsAndAllowsHealthCheck() throws Exception {
        mockMvc.perform(get("/api/customers")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/health")).andExpect(status().isOk());
    }
}
