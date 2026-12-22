package com.dio.az.marketplace.registration.infrastructure.event;

import com.dio.az.marketplace.registration.application.event.CustomerCreatedEvent;
import com.dio.az.marketplace.registration.application.port.in.CustomerCreatedInputPort;
import com.dio.az.marketplace.registration.infrastructure.persistence.entity.Customer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.rest.core.annotation.HandleAfterCreate;
import org.springframework.data.rest.core.annotation.HandleAfterDelete;
import org.springframework.data.rest.core.annotation.HandleAfterSave;
import org.springframework.data.rest.core.annotation.RepositoryEventHandler;
import org.springframework.stereotype.Component;

@Component
@RepositoryEventHandler
public class CustomerEventHandler {

    private static final Logger logger =
            LoggerFactory.getLogger(CustomerEventHandler.class);

    private final CustomerCreatedInputPort inputPort;

    public CustomerEventHandler(CustomerCreatedInputPort inputPort) {
        this.inputPort = inputPort;
    }

    @HandleAfterSave
    private void handleAfterSave(Customer customer) {
        logger.info("CustomerEventHandler#handleAfterSave");
    }

    @HandleAfterCreate
    private void handleAfterCreate(Customer customer) {

        logger.info("CustomerEventHandler#handleAfterCreate");

        String name = customer.getFirstName();

        if (customer.getLastName() != null && !customer.getLastName().isBlank()) {
            name += " " + customer.getLastName();
        }

        var event = new CustomerCreatedEvent(
                customer.getId().toString(),
                name
        );

        inputPort.publish(event);
    }

    @HandleAfterDelete
    private void handleAfterDelete(Customer customer) {
        logger.info("CustomerEventHandler#handleAfterDelete");
    }
}