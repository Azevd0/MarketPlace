package com.dio.az.marketplace.registration.application.port.out;

import com.dio.az.marketplace.registration.application.event.CustomerCreatedEvent;

public interface CustomerCreatedOutputPort {

    void publish(CustomerCreatedEvent event);
}