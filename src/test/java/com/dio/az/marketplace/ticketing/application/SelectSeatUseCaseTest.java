package com.dio.az.marketplace.ticketing.application;

import com.dio.az.marketplace.ticketing.domain.customer.CustomerId;
import com.dio.az.marketplace.ticketing.domain.event_domain.EventId;
import com.dio.az.marketplace.ticketing.domain.event_domain.EventRepository;
import com.dio.az.marketplace.ticketing.domain.exception.SeatAlreadyReservedException;
import com.dio.az.marketplace.ticketing.domain.seat_domain.SeatId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SelectSeatUseCaseTest {

    @Mock
    private EventRepository eventRepository;

    @InjectMocks
    private SelectSeatUseCase selectSeatUseCase;

    @Test
    void shouldBlockSecondCustomerWhileSeatLockIsActive() {

        EventId eventId = new EventId(UUID.randomUUID());
        SeatId seatId = new SeatId("GEN-A1");

        CustomerId firstCustomer = new CustomerId(UUID.randomUUID());
        CustomerId secondCustomer = new CustomerId(UUID.randomUUID());

        when(eventRepository.existsSeat(eventId, seatId))
                .thenReturn(true);

        when(eventRepository.tryLockSeat(eventId, seatId, firstCustomer))
                .thenReturn(true);

        when(eventRepository.tryLockSeat(eventId, seatId, secondCustomer))
                .thenReturn(false);

        assertThatCode(() ->
                selectSeatUseCase.execute(eventId, seatId, firstCustomer)
        ).doesNotThrowAnyException();

        assertThatThrownBy(() ->
                selectSeatUseCase.execute(eventId, seatId, secondCustomer)
        ).isInstanceOf(SeatAlreadyReservedException.class);

        verify(eventRepository, times(2))
                .existsSeat(eventId, seatId);

        verify(eventRepository).tryLockSeat(
                eventId, seatId, firstCustomer
        );

        verify(eventRepository).tryLockSeat(
                eventId, seatId, secondCustomer
        );
    }
}