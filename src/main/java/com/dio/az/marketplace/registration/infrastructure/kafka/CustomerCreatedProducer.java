package com.dio.az.marketplace.registration.infrastructure.kafka;

import com.dio.az.marketplace.commom.infrastructure.event.dto.CustomerCreated;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class CustomerCreatedProducer {

    private static final Logger logger =
            LoggerFactory.getLogger(CustomerCreatedProducer.class);

    private static final String TOPIC = "customer-created";

    private final KafkaTemplate<String, CustomerCreated> kafkaTemplate;

    public CustomerCreatedProducer(
            KafkaTemplate<String, CustomerCreated> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void publish(CustomerCreated event) {

        kafkaTemplate.send(TOPIC, event.id(), event)
                .whenComplete((result, exception) -> {

                    if (exception != null) {
                        logger.error(
                                "Failed to publish CustomerCreated. CustomerId: {}",
                                event.id(),
                                exception
                        );
                        return;
                    }

                    logger.info(
                            "CustomerCreated published. CustomerId: {}, Topic: {}, Partition: {}, Offset: {}",
                            event.id(),
                            result.getRecordMetadata().topic(),
                            result.getRecordMetadata().partition(),
                            result.getRecordMetadata().offset()
                    );
                });
    }
}