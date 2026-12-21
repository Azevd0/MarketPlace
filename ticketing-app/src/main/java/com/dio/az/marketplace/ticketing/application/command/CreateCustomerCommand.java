package com.dio.az.marketplace.ticketing.application.command;

import java.util.UUID;

public record CreateCustomerCommand(
        UUID customerId,
        String name
) {
}