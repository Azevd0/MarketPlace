package com.dio.az.marketplace.ticketing.infrastructure.event.mapper;

import com.dio.az.marketplace.commom.infrastructure.event.dto.CustomerCreated;
import com.dio.az.marketplace.ticketing.application.command.CreateCustomerCommand;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class CustomerCreatedCommandMapper {

    public CreateCustomerCommand toCommand(CustomerCreated event) {

        return new CreateCustomerCommand(
                UUID.fromString(event.id()),
                event.name()
        );
    }
}