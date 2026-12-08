package com.dio.az.marketplace.ticketing.domain.customer;

public interface CustomerRepository {
    void save(Customer customer);
    boolean existsByCorrelationId(CustomerId correlationId);
}
