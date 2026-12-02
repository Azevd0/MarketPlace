package com.dio.az.marketplace.ticketing.application;

import com.dio.az.marketplace.commom.infrastructure.event.dto.CustomerCreated;
import com.dio.az.marketplace.ticketing.domain.customer.Customer;
import com.dio.az.marketplace.ticketing.domain.customer.CustomerId;
import com.dio.az.marketplace.ticketing.domain.customer.CustomerRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class CreateCustomerUsecase {

    private static final Logger logger =
            LoggerFactory.getLogger(CreateCustomerUsecase.class);

    private final CustomerRepository customerRepository;

    public CreateCustomerUsecase(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }
    public void execute(CustomerCreated event) {

        var customerId = new CustomerId(event.id());

        if (customerRepository.existsByCorrelationId(customerId)) {
            logger.info(
                    "Customer already processed. CustomerId: {}",
                    event.id()
            );
            return;
        }
        var customer = new Customer(event.id(), event.name());
        customerRepository.save(customer);

        logger.info(
                "Customer successfully created. CustomerId: {}",
                event.id()
        );
    }
}