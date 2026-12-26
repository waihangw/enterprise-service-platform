package com.waihang.esp.servicerequest;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.waihang.esp.customer.CustomerRepository;
import com.waihang.esp.outbox.OutboxEventRepository;
import com.waihang.esp.vehicle.VehicleRepository;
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
    @Autowired VehicleRepository vehicles;

    @BeforeEach
    void cleanDatabase() {
        outboxEvents.deleteAll();
        history.deleteAll();
        requests.deleteAll();
        vehicles.deleteAll();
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

        long vehicleId = createVehicle(customerId, "demo 101");

        mockMvc.perform(post("/api/service-requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"vehicleId":%d,"title":"Brake noise","description":"Squeals","mileage":42000,"priority":"URGENT"}
                                """.formatted(vehicleId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.customerName").value("Alex Tan"))
                .andExpect(jsonPath("$.plateNumber").value("DEMO101"))
                .andExpect(jsonPath("$.priority").value("URGENT"))
                .andExpect(jsonPath("$.status").value("BOOKED"));
        org.junit.jupiter.api.Assertions.assertEquals(1, history.count());
        org.junit.jupiter.api.Assertions.assertEquals(1, outboxEvents.count());
    }

    @Test
    void persistsAllowedTransitionsAndAuditHistory() throws Exception {
        long requestId = createRequest();

        mockMvc.perform(patch("/api/service-requests/{id}/status", requestId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"IN_WORKSHOP","note":"Assigned to support"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_WORKSHOP"));

        mockMvc.perform(patch("/api/service-requests/{id}/status", requestId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"READY","note":"Issue fixed"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("READY"));

        mockMvc.perform(get("/api/service-requests/{id}/history", requestId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].previousStatus").doesNotExist())
                .andExpect(jsonPath("$[0].newStatus").value("BOOKED"))
                .andExpect(jsonPath("$[1].previousStatus").value("BOOKED"))
                .andExpect(jsonPath("$[1].newStatus").value("IN_WORKSHOP"))
                .andExpect(jsonPath("$[2].newStatus").value("READY"));
        org.junit.jupiter.api.Assertions.assertEquals(3, outboxEvents.count());
    }

    @Test
    void rejectsInvalidTransitionAndKeepsPersistedState() throws Exception {
        long requestId = createRequest();

        mockMvc.perform(patch("/api/service-requests/{id}/status", requestId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"COLLECTED"}
                                """))
                .andExpect(status().isConflict());

        mockMvc.perform(get("/api/service-requests"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("BOOKED"));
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
        changeStatus(requestId, "IN_WORKSHOP");
        changeStatus(requestId, "READY");
        changeStatus(requestId, "IN_WORKSHOP");
        changeStatus(requestId, "READY");
        changeStatus(requestId, "COLLECTED");

        mockMvc.perform(get("/api/service-requests/{id}/history", requestId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(6)))
                .andExpect(jsonPath("$[5].newStatus").value("COLLECTED"));

        mockMvc.perform(patch("/api/service-requests/{id}/status", requestId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"IN_WORKSHOP"}
                                """))
                .andExpect(status().isConflict());
    }


    @Test
    void rejectsStaleConcurrentUpdateUsingOptimisticLocking() throws Exception {
        long requestId = createRequest();
        ServiceRequest staleCopy = requests.findByIdWithCustomer(requestId).orElseThrow();

        serviceRequestService.changeStatus(requestId, ServiceRequestStatus.IN_WORKSHOP, "First update");
        staleCopy.changeStatus(ServiceRequestStatus.IN_WORKSHOP);

        org.junit.jupiter.api.Assertions.assertThrows(ObjectOptimisticLockingFailureException.class,
                () -> requests.saveAndFlush(staleCopy));
    }

    @Test
    void returnsNotFoundForUnknownServiceRequest() throws Exception {
        mockMvc.perform(patch("/api/service-requests/{id}/status", 99999L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"IN_WORKSHOP"}
                                """))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/service-requests/{id}/history", 99999L))
                .andExpect(status().isNotFound());
    }

    @Test
    @org.springframework.transaction.annotation.Transactional
    void offersOnlyTheOldestUnpublishedEventOfEachRequest() throws Exception {
        long requestId = createRequest();
        changeStatus(requestId, "IN_WORKSHOP");

        var batch = outboxEvents.lockNextPendingBatch(50, 20);

        org.junit.jupiter.api.Assertions.assertEquals(1, batch.size());
        org.junit.jupiter.api.Assertions.assertEquals("service-request.created.v1", batch.get(0).getEventType());
    }

    @Test
    void rejectsDuplicatePlateRegardlessOfCaseAndSpacing() throws Exception {
        String customerJson = mockMvc.perform(post("/api/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Alex Tan","email":"alex@example.com"}
                                """))
                .andReturn().getResponse().getContentAsString();
        long customerId = objectMapper.readTree(customerJson).get("id").asLong();
        createVehicle(customerId, "DEMO 103");

        mockMvc.perform(post("/api/vehicles").contentType(MediaType.APPLICATION_JSON)
                        .content(vehicleJson(customerId, "demo103")))
                .andExpect(status().isConflict());
        mockMvc.perform(get("/api/vehicles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].customerName").value("Alex Tan"));
    }

    private long createVehicle(long customerId, String plate) throws Exception {
        String json = mockMvc.perform(post("/api/vehicles").contentType(MediaType.APPLICATION_JSON)
                        .content(vehicleJson(customerId, plate)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(json).get("id").asLong();
    }

    private String vehicleJson(long customerId, String plate) {
        return """
                {"customerId":%d,"plateNumber":"%s","make":"Perodua","model":"Myvi","year":2020}
                """.formatted(customerId, plate);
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
                                {"vehicleId":%d,"title":"Test job","description":"Test description","mileage":100}
                                """.formatted(createVehicle(customer.get("id").asLong(), "DEMO102"))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(requestJson).get("id").asLong();
    }
}
