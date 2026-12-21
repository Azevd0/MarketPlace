package com.dio.az.marketplace.ticketing.application.port.in;

import com.dio.az.marketplace.ticketing.application.command.CreateCustomerCommand;

public interface CreateCustomerInputPort {

    void execute(CreateCustomerCommand command);
}