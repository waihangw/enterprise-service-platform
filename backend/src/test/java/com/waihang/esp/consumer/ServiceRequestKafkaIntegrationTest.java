package com.waihang.esp.consumer;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.waihang.esp.outbox.OutboxMessage;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.time.Duration;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest(properties = "app.outbox.publisher.enabled=false")
@Testcontainers
class ServiceRequestKafkaIntegrationTest {
    @Container
    static final KafkaContainer KAFKA = new KafkaContainer(
            DockerImageName.parse("apache/kafka:3.9.1"));

    @DynamicPropertySource
    static void kafkaProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.kafka.bootstrap-servers", KAFKA::getBootstrapServers);
        registry.add("spring.datasource.url", () -> System.getenv().getOrDefault(
                "TEST_DB_URL", "jdbc:postgresql://localhost:5432/enterprise_service"));
        registry.add("spring.datasource.username", () -> System.getenv().getOrDefault(
                "TEST_DB_USERNAME", "esp_user"));
        registry.add("spring.datasource.password", () -> System.getenv().getOrDefault(
                "TEST_DB_PASSWORD", "esp_local_password"));
    }

    @Autowired KafkaTemplate<String, String> kafkaTemplate;
    @Autowired ObjectMapper objectMapper;
    @Autowired ProcessedEventRepository processedEvents;

    @BeforeEach
    void cleanProcessedEvents() {
        processedEvents.deleteAll();
    }

    @Test
    void consumesKafkaEventAndPersistsProcessingRecord() throws Exception {
        UUID eventId = UUID.randomUUID();
        sendEvent(eventId);

        await().atMost(Duration.ofSeconds(20)).untilAsserted(() ->
                assertEquals(1, processedEvents.count()));
        ProcessedEvent stored = processedEvents.findById(eventId).orElseThrow();
        assertEquals("service-request.created.v1", stored.getEventType());
        assertEquals("ServiceRequest", stored.getAggregateType());
        assertEquals(42L, stored.getAggregateId());
    }

    @Test
    void invalidEventIsPublishedToDeadLetterTopicAfterRetries() throws Exception {
        String eventKey = UUID.randomUUID().toString();
        kafkaTemplate.send(new ProducerRecord<>("service-request-events", eventKey, "not-json")).get();

        Properties properties = new Properties();
        properties.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers());
        properties.put(ConsumerConfig.GROUP_ID_CONFIG, "dlt-verification-" + UUID.randomUUID());
        properties.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        properties.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, "false");
        properties.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        properties.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);

        try (KafkaConsumer<String, String> dltConsumer = new KafkaConsumer<>(properties)) {
            dltConsumer.subscribe(Set.of("service-request-events.DLT"));
            ConsumerRecord<String, String> deadLetter = null;
            long deadline = System.nanoTime() + Duration.ofSeconds(20).toNanos();

            while (deadLetter == null && System.nanoTime() < deadline) {
                var records = dltConsumer.poll(Duration.ofMillis(500));
                for (ConsumerRecord<String, String> record : records) {
                    if (eventKey.equals(record.key())) {
                        deadLetter = record;
                        break;
                    }
                }
            }

            assertNotNull(deadLetter, "Expected invalid event to reach the dead-letter topic");
            assertEquals("not-json", deadLetter.value());
            assertNotNull(deadLetter.headers().lastHeader("kafka_dlt-exception-fqcn"));
        }
    }

    @Test
    void duplicateDeliveryIsRecordedOnlyOnce() throws Exception {
        UUID eventId = UUID.randomUUID();
        sendEvent(eventId);
        sendEvent(eventId);

        await().atMost(Duration.ofSeconds(20)).untilAsserted(() ->
                assertEquals(1, processedEvents.count()));
        assertEquals(1, processedEvents.findAll().size());
    }

    private void sendEvent(UUID eventId) throws Exception {
        ObjectNode payload = objectMapper.createObjectNode().put("status", "OPEN");
        OutboxMessage event = new OutboxMessage(eventId, "service-request.created.v1",
                1, "ServiceRequest", 42L, payload);
        kafkaTemplate.send(new ProducerRecord<>("service-request-events",
                eventId.toString(), objectMapper.writeValueAsString(event))).get();
    }
}
