package com.dio.az.marketplace.registration.application.event;

public record CustomerCreatedEvent(
        String customerId,
        String name
) {
}