package com.dio.az.marketplace.ticketing.infrastructure.event;

import com.dio.az.marketplace.commom.infrastructure.event.dto.CustomerCreated;
import com.dio.az.marketplace.ticketing.application.CreateCustomerUsecase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class CustomerCreatedConsumer {

    private static final Logger logger =
            LoggerFactory.getLogger(CustomerCreatedConsumer.class);

    private final CreateCustomerUsecase createCustomerUsecase;

    public CustomerCreatedConsumer(
            CreateCustomerUsecase createCustomerUsecase) {
        this.createCustomerUsecase = createCustomerUsecase;
    }

    @KafkaListener(
            topics = "customer-created",
            groupId = "${spring.kafka.consumer.group-id}"
    )
    public void consume(CustomerCreated event) {

        logger.info(
                "CustomerCreated received from Kafka. CustomerId: {}",
                event.id()
        );

        createCustomerUsecase.execute(event);
    }
}