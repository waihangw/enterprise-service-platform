package com.waihang.esp.servicerequest;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.waihang.esp.customer.CustomerRepository;
import com.waihang.esp.outbox.OutboxEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"app.outbox.publisher.enabled=false", "app.kafka.consumer.enabled=false"})
@AutoConfigureMockMvc
@WithMockUser(roles = "ADMIN")
class ServiceRequestIntegrationTest {
    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> System.getenv().getOrDefault(
                "TEST_DB_URL", "jdbc:postgresql://localhost:5432/enterprise_service"));
        registry.add("spring.datasource.username", () -> System.getenv().getOrDefault("TEST_DB_USERNAME", "esp_user"));
        registry.add("spring.datasource.password", () -> System.getenv().getOrDefault("TEST_DB_PASSWORD", "esp_local_password"));
    }

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired ServiceRequestRepository requests;
    @Autowired ServiceRequestService serviceRequestService;
    @Autowired ServiceRequestStatusHistoryRepository history;
    @Autowired CustomerRepository customers;
    @Autowired OutboxEventRepository outboxEvents;

    @BeforeEach
    void cleanDatabase() {
        outboxEvents.deleteAll();
        history.deleteAll();
        requests.deleteAll();
        customers.deleteAll();
    }

    @Test
    void createsCustomerAndServiceRequestAgainstPostgres() throws Exception {
        String customerJson = mockMvc.perform(post("/api/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Alex Tan","email":"alex@example.com"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("alex@example.com"))
                .andReturn().getResponse().getContentAsString();

        long customerId = objectMapper.readTree(customerJson).get("id").asLong();

        mockMvc.perform(post("/api/service-requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"customerId":%d,"title":"Login issue","description":"Cannot sign in"}
                                """.formatted(customerId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.customerName").value("Alex Tan"))
                .andExpect(jsonPath("$.status").value("OPEN"));
        org.junit.jupiter.api.Assertions.assertEquals(1, history.count());
        org.junit.jupiter.api.Assertions.assertEquals(1, outboxEvents.count());
    }

    @Test
    void persistsAllowedTransitionsAndAuditHistory() throws Exception {
        long requestId = createRequest();

        mockMvc.perform(patch("/api/service-requests/{id}/status", requestId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"IN_PROGRESS","note":"Assigned to support"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        mockMvc.perform(patch("/api/service-requests/{id}/status", requestId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"RESOLVED","note":"Issue fixed"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"));

        mockMvc.perform(get("/api/service-requests/{id}/history", requestId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].previousStatus").doesNotExist())
                .andExpect(jsonPath("$[0].newStatus").value("OPEN"))
                .andExpect(jsonPath("$[1].previousStatus").value("OPEN"))
                .andExpect(jsonPath("$[1].newStatus").value("IN_PROGRESS"))
                .andExpect(jsonPath("$[2].newStatus").value("RESOLVED"));
        org.junit.jupiter.api.Assertions.assertEquals(3, outboxEvents.count());
    }

    @Test
    void rejectsInvalidTransitionAndKeepsPersistedState() throws Exception {
        long requestId = createRequest();

        mockMvc.perform(patch("/api/service-requests/{id}/status", requestId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"CLOSED"}
                                """))
                .andExpect(status().isConflict());

        mockMvc.perform(get("/api/service-requests"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("OPEN"));
        org.junit.jupiter.api.Assertions.assertEquals(1, history.count());
    }

    @Test
    void rejectsDuplicateEmailRegardlessOfCase() throws Exception {
        String body = """
                {"name":"Alex Tan","email":"alex@example.com"}
                """;
        mockMvc.perform(post("/api/customers").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/customers").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Another Alex","email":"ALEX@EXAMPLE.COM"}
                                """))
                .andExpect(status().isConflict());
    }

    @Test
    void returnsBadRequestForInvalidPayload() throws Exception {
        mockMvc.perform(post("/api/customers").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":" ","email":"not-an-email"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Request validation failed"))
                .andExpect(jsonPath("$.fieldErrors", not(empty())));
    }


    @Test
    void supportsReopenThenCloseAndRejectsChangesAfterClosure() throws Exception {
        long requestId = createRequest();
        changeStatus(requestId, "IN_PROGRESS");
        changeStatus(requestId, "RESOLVED");
        changeStatus(requestId, "IN_PROGRESS");
        changeStatus(requestId, "RESOLVED");
        changeStatus(requestId, "CLOSED");

        mockMvc.perform(get("/api/service-requests/{id}/history", requestId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(6)))
                .andExpect(jsonPath("$[5].newStatus").value("CLOSED"));

        mockMvc.perform(patch("/api/service-requests/{id}/status", requestId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"IN_PROGRESS"}
                                """))
                .andExpect(status().isConflict());
    }


    @Test
    void rejectsStaleConcurrentUpdateUsingOptimisticLocking() throws Exception {
        long requestId = createRequest();
        ServiceRequest staleCopy = requests.findByIdWithCustomer(requestId).orElseThrow();

        serviceRequestService.changeStatus(requestId, ServiceRequestStatus.IN_PROGRESS, "First update");
        staleCopy.changeStatus(ServiceRequestStatus.IN_PROGRESS);

        org.junit.jupiter.api.Assertions.assertThrows(ObjectOptimisticLockingFailureException.class,
                () -> requests.saveAndFlush(staleCopy));
    }

    @Test
    void returnsNotFoundForUnknownServiceRequest() throws Exception {
        mockMvc.perform(patch("/api/service-requests/{id}/status", 99999L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"IN_PROGRESS"}
                                """))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/service-requests/{id}/history", 99999L))
                .andExpect(status().isNotFound());
    }

    @Test
    @org.springframework.transaction.annotation.Transactional
    void offersOnlyTheOldestUnpublishedEventOfEachRequest() throws Exception {
        long requestId = createRequest();
        changeStatus(requestId, "IN_PROGRESS");

        var batch = outboxEvents.lockNextPendingBatch(50, 20);

        org.junit.jupiter.api.Assertions.assertEquals(1, batch.size());
        org.junit.jupiter.api.Assertions.assertEquals("service-request.created.v1", batch.get(0).getEventType());
    }

    private void changeStatus(long requestId, String status) throws Exception {
        mockMvc.perform(patch("/api/service-requests/{id}/status", requestId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"%s\"}".formatted(status)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(status));
    }

    private long createRequest() throws Exception {
        String customerJson = mockMvc.perform(post("/api/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Test Customer","email":"test@example.com"}
                                """))
                .andReturn().getResponse().getContentAsString();
        JsonNode customer = objectMapper.readTree(customerJson);
        String requestJson = mockMvc.perform(post("/api/service-requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"customerId":%d,"title":"Test request","description":"Test description"}
                                """.formatted(customer.get("id").asLong())))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(requestJson).get("id").asLong();
    }
}
