package com.dio.az.marketplace.registration.application;

import com.dio.az.marketplace.registration.application.event.CustomerCreatedEvent;
import com.dio.az.marketplace.registration.application.port.in.CustomerCreatedInputPort;
import com.dio.az.marketplace.registration.application.port.out.CustomerCreatedOutputPort;
import org.springframework.stereotype.Service;

@Service
public class PublishCustomerCreatedUseCase implements CustomerCreatedInputPort {

    private final CustomerCreatedOutputPort outputPort;

    public PublishCustomerCreatedUseCase(CustomerCreatedOutputPort outputPort) {
        this.outputPort = outputPort;
    }

    @Override
    public void publish(CustomerCreatedEvent event) {
        outputPort.publish(event);
    }
}