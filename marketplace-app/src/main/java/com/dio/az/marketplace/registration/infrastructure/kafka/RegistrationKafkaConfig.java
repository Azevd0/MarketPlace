package com.dio.az.marketplace.registration.infrastructure.kafka;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration(proxyBeanMethods = false)
public class RegistrationKafkaConfig {

    @Bean
    public NewTopic customerCreatedTopic() {
        return TopicBuilder
                .name("customer-created")
                .partitions(3)
                .replicas(1)
                .build();
    }
}