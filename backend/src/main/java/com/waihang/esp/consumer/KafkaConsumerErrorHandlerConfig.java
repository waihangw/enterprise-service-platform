package com.waihang.esp.consumer;

import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

@Configuration
@ConditionalOnProperty(name = "app.kafka.consumer.enabled", havingValue = "true", matchIfMissing = true)
public class KafkaConsumerErrorHandlerConfig {

    @Bean
    CommonErrorHandler kafkaConsumerErrorHandler(
            KafkaTemplate<String, String> kafkaTemplate,
            @Value("${app.kafka.consumer.dead-letter-suffix:.DLT}") String deadLetterSuffix,
            @Value("${app.kafka.consumer.retry.interval-ms:1000}") long retryIntervalMs,
            @Value("${app.kafka.consumer.retry.max-attempts:2}") long maxRetryAttempts) {

        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(
                kafkaTemplate,
                (record, exception) -> new TopicPartition(
                        record.topic() + deadLetterSuffix, record.partition()));

        DefaultErrorHandler errorHandler = new DefaultErrorHandler(
                recoverer,
                new FixedBackOff(retryIntervalMs, maxRetryAttempts));
        // Invalid messages can never succeed, so send them straight to the dead-letter topic.
        errorHandler.addNotRetryableExceptions(IllegalArgumentException.class);
        return errorHandler;
    }

    @Bean
    NewTopic serviceRequestDeadLetterTopic(
            @Value("${app.kafka.service-request-topic}") String sourceTopic,
            @Value("${app.kafka.consumer.dead-letter-suffix:.DLT}") String deadLetterSuffix) {
        return TopicBuilder.name(sourceTopic + deadLetterSuffix)
                .partitions(1)
                .replicas(1)
                .build();
    }
}
