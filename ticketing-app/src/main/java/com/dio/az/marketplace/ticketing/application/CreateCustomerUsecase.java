package com.dio.az.marketplace.ticketing.application;

import com.dio.az.marketplace.ticketing.application.command.CreateCustomerCommand;
import com.dio.az.marketplace.ticketing.application.port.in.CreateCustomerInputPort;
import com.dio.az.marketplace.ticketing.domain.customer.Customer;
import com.dio.az.marketplace.ticketing.domain.customer.CustomerId;
import com.dio.az.marketplace.ticketing.domain.customer.CustomerRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class CreateCustomerUsecase implements CreateCustomerInputPort {

    private static final Logger logger =
            LoggerFactory.getLogger(CreateCustomerUsecase.class);

    private final CustomerRepository customerRepository;

    public CreateCustomerUsecase(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }
    @Override
    public void execute(CreateCustomerCommand command) {

        var customerId = new CustomerId(command.customerId());

        if (customerRepository.existsByCorrelationId(customerId)) {
            logger.info(
                    "Customer already processed. CustomerId: {}",
                    command.customerId()
            );
            return;
        }

        var customer = new Customer(
                command.customerId().toString(),
                command.name()
        );

        customerRepository.save(customer);

        logger.info(
                "Customer successfully created. CustomerId: {}",
                command.customerId()
        );
    }
}