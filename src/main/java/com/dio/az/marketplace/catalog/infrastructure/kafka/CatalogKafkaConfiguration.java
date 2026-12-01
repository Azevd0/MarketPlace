package com.dio.az.marketplace.catalog.infrastructure.kafka;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration(proxyBeanMethods = false)
public class CatalogKafkaConfiguration {

    @Bean
    public NewTopic eventUpdatedTopic() {
        return TopicBuilder
                .name("event-updated")
                .partitions(3)
                .replicas(1)
                .build();
    }
}