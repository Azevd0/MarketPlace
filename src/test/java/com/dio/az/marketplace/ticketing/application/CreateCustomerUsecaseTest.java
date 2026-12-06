package com.dio.az.marketplace.ticketing.application;

import com.dio.az.marketplace.ticketing.application.command.CreateCustomerCommand;
import com.dio.az.marketplace.ticketing.domain.customer.CustomerId;
import com.dio.az.marketplace.ticketing.domain.customer.CustomerRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CreateCustomerUsecaseTest {

    @Mock
    private CustomerRepository customerRepository;

    @InjectMocks
    private CreateCustomerUsecase createCustomerUsecase;

    @Test
    void shouldSaveCustomerWhenCustomerDoesNotExist() {

        UUID customerUUID = UUID.randomUUID();

        CreateCustomerCommand command = new CreateCustomerCommand(
                customerUUID,
                "Davyson Azevedo"
        );

        CustomerId customerId = new CustomerId(customerUUID);

        when(customerRepository.existsByCorrelationId(customerId))
                .thenReturn(false);

        createCustomerUsecase.execute(command);

        verify(customerRepository).existsByCorrelationId(customerId);

        verify(customerRepository).save(argThat(customer ->
                customer.getCorrelationId().equals(customerId)
                        && customer.getName().equals("Davyson Azevedo")
        ));

        verifyNoMoreInteractions(customerRepository);
    }

    @Test
    void shouldNotSaveCustomerWhenCustomerAlreadyExists() {

        UUID customerUUID = UUID.randomUUID();

        CreateCustomerCommand command = new CreateCustomerCommand(
                customerUUID,
                "Davyson Azevedo"
        );

        CustomerId customerId = new CustomerId(customerUUID);

        when(customerRepository.existsByCorrelationId(customerId))
                .thenReturn(true);

        createCustomerUsecase.execute(command);

        verify(customerRepository).existsByCorrelationId(customerId);
        verify(customerRepository, never()).save(any());

        verifyNoMoreInteractions(customerRepository);
    }
}