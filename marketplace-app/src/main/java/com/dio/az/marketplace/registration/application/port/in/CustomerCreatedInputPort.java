package com.dio.az.marketplace.registration.application.port.in;

import com.dio.az.marketplace.registration.application.event.CustomerCreatedEvent;

public interface CustomerCreatedInputPort {

    void publish(CustomerCreatedEvent event);
}