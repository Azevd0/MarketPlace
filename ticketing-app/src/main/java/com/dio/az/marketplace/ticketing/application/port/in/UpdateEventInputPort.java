package com.dio.az.marketplace.ticketing.application.port.in;

import com.dio.az.marketplace.ticketing.application.command.UpdateEventCommand;

public interface UpdateEventInputPort {

    void execute(UpdateEventCommand command);
}