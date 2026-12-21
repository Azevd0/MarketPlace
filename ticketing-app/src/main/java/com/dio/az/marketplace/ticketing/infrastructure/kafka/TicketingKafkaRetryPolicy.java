package com.dio.az.marketplace.ticketing.infrastructure.kafka;

import org.springframework.kafka.support.ExponentialBackOffWithMaxRetries;

public final class TicketingKafkaRetryPolicy {

    private TicketingKafkaRetryPolicy() {
    }

    public static ExponentialBackOffWithMaxRetries createBackOff() {

        var backOff = new ExponentialBackOffWithMaxRetries(3);

        backOff.setInitialInterval(1_000L);
        backOff.setMultiplier(2.0);
        backOff.setMaxInterval(4_000L);

        return backOff;
    }
}