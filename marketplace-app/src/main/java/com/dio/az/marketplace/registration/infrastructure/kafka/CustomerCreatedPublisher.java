package com.dio.az.marketplace.registration.infrastructure.kafka;

import com.dio.az.marketplace.contracts.event.dto.CustomerCreated;
import com.dio.az.marketplace.registration.application.event.CustomerCreatedEvent;
import com.dio.az.marketplace.registration.application.port.out.CustomerCreatedOutputPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class CustomerCreatedPublisher implements CustomerCreatedOutputPort {

    private static final Logger logger =
            LoggerFactory.getLogger(CustomerCreatedPublisher.class);

    private static final String TOPIC = "customer-created";

    private final KafkaTemplate<String, CustomerCreated> kafkaTemplate;

    public CustomerCreatedPublisher(
            KafkaTemplate<String, CustomerCreated> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    @Override
    public void publish(CustomerCreatedEvent event) {

        var message = new CustomerCreated(
                event.customerId(),
                event.name()
        );

        kafkaTemplate.send(TOPIC, message.id(), message)
                .whenComplete((result, exception) -> {

                    if (exception != null) {
                        logger.error(
                                "Failed to publish CustomerCreated. CustomerId: {}",
                                message.id(),
                                exception
                        );
                        return;
                    }

                    logger.info(
                            "CustomerCreated published. CustomerId: {}, Topic: {}, Partition: {}, Offset: {}",
                            message.id(),
                            result.getRecordMetadata().topic(),
                            result.getRecordMetadata().partition(),
                            result.getRecordMetadata().offset()
                    );
                });
    }
}