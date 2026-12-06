package com.dio.az.marketplace.ticketing.infrastructure.event;

import com.dio.az.marketplace.commom.infrastructure.event.dto.CustomerCreated;
import com.dio.az.marketplace.ticketing.application.CreateCustomerUsecase;
import com.dio.az.marketplace.ticketing.infrastructure.event.mapper.CustomerCreatedCommandMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class CustomerCreatedConsumer {

    private static final Logger logger =
            LoggerFactory.getLogger(CustomerCreatedConsumer.class);

    private final CreateCustomerUsecase createCustomerUsecase;
    private final CustomerCreatedCommandMapper mapper;

    public CustomerCreatedConsumer(
            CreateCustomerUsecase createCustomerUsecase,
            CustomerCreatedCommandMapper mapper) {
        this.createCustomerUsecase = createCustomerUsecase;
        this.mapper = mapper;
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

        var command = mapper.toCommand(event);

        createCustomerUsecase.execute(command);
    }
}