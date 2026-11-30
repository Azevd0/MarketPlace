package com.dio.az.marketplace.ticketing.infrastructure.persistence.repository;
import com.dio.az.marketplace.ticketing.domain.customer.CustomerId;
import com.dio.az.marketplace.ticketing.domain.event_domain.Event;
import com.dio.az.marketplace.ticketing.domain.event_domain.EventId;
import com.dio.az.marketplace.ticketing.domain.seat_domain.Seat;
import com.dio.az.marketplace.ticketing.domain.seat_domain.SeatId;
import com.dio.az.marketplace.ticketing.domain.sector_domain.Sector;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WorkOfunitEventRepositoryTest {

    @Mock
    private EventCRUDRepository eventCRUDRepository;

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    @InjectMocks
    private WorkOfunitEventRepository repository;

    @Test
    void shouldPreserveEventIdentityWhenUpdatingExistingEvent() {
        UUID persistedEventId = UUID.randomUUID();
        UUID correlationId = UUID.randomUUID();

        var existingEvent =
                new com.dio.az.marketplace.ticketing.infrastructure.persistence.entity.Event(
                        persistedEventId,
                        correlationId,
                        List.of()
                );

        when(eventCRUDRepository.findByCorrelationId(correlationId))
                .thenReturn(Optional.of(existingEvent));

        Event updatedEvent = new Event();

        updatedEvent.setId(UUID.randomUUID());
        updatedEvent.setCorrelationId(new EventId(correlationId));

        Sector sector = new Sector(
                "VIP",
                new BigDecimal("250.00")
        );
        Seat seat = new Seat("VIP-A1");
        updatedEvent.setSeats(Map.of(
                sector,
                List.of(seat)
        ));
        repository.save(updatedEvent);

        ArgumentCaptor<com.dio.az.marketplace.ticketing.infrastructure.persistence.entity.Event>
                eventCaptor = ArgumentCaptor.forClass(
                com.dio.az.marketplace.ticketing.infrastructure.persistence.entity.Event.class
        );
        verify(eventCRUDRepository).save(eventCaptor.capture());

        var savedEvent = eventCaptor.getValue();

        assertEquals(
                persistedEventId,
                savedEvent.getId(),
                "The event must preserve its original database identity"
        );
        assertEquals(
                correlationId,
                savedEvent.getCorrelationId(),
                "The event must preserve its correlation identity"
        );
        assertEquals(
                "VIP",
                savedEvent.getSectors().getFirst().getCorrelationId()
        );
        assertEquals(
                new BigDecimal("250.00"),
                savedEvent.getSectors().getFirst().getPrice()
        );
    }

    @Test
    void shouldUseNewIdentityWhenSavingEventForTheFirstTime() {
        UUID correlationId = UUID.randomUUID();
        UUID newEventId = UUID.randomUUID();

        when(eventCRUDRepository.findByCorrelationId(correlationId))
                .thenReturn(Optional.empty());

        Event event = new Event();

        event.setId(newEventId);
        event.setCorrelationId(new EventId(correlationId));
        event.setSeats(Map.of());

        repository.save(event);
        ArgumentCaptor<com.dio.az.marketplace.ticketing.infrastructure.persistence.entity.Event>
                eventCaptor = ArgumentCaptor.forClass(
                com.dio.az.marketplace.ticketing.infrastructure.persistence.entity.Event.class
        );
        verify(eventCRUDRepository).save(eventCaptor.capture());
        var savedEvent = eventCaptor.getValue();

        assertEquals(newEventId, savedEvent.getId());
        assertEquals(correlationId, savedEvent.getCorrelationId());
    }

    @Test
    void shouldRejectSecondCustomerWhileRedisLockIsActive() {
        UUID eventUUID = UUID.randomUUID();

        EventId eventId = new EventId(eventUUID);
        SeatId seatId = new SeatId("GEN-A1");

        CustomerId firstCustomer = new CustomerId(UUID.randomUUID());
        CustomerId secondCustomer = new CustomerId(UUID.randomUUID());

        String lockKey = "seat:lock:" + eventUUID + ":GEN-A1";

        when(redisTemplate.opsForValue()).thenReturn(valueOperations);

        when(valueOperations.setIfAbsent(
                lockKey,
                firstCustomer.id().toString(),
                Duration.ofSeconds(45)
        )).thenReturn(true);

        when(valueOperations.setIfAbsent(
                lockKey,
                secondCustomer.id().toString(),
                Duration.ofSeconds(45)
        )).thenReturn(false);

        boolean firstAcquired = repository.tryLockSeat(
                eventId,
                seatId,
                firstCustomer
        );

        boolean secondAcquired = repository.tryLockSeat(
                eventId,
                seatId,
                secondCustomer
        );

        assertTrue(firstAcquired);
        assertFalse(secondAcquired);

        verify(valueOperations).setIfAbsent(
                lockKey,
                firstCustomer.id().toString(),
                Duration.ofSeconds(45)
        );

        verify(valueOperations).setIfAbsent(
                lockKey,
                secondCustomer.id().toString(),
                Duration.ofSeconds(45)
        );
    }
}
