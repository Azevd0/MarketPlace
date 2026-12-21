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

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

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
    void shouldPersistEventWithItsSectorsAndSeatsWhenEventDoesNotExist() {

        UUID eventId = UUID.randomUUID();
        UUID correlationId = UUID.randomUUID();

        Sector domainSector = new Sector(
                "VIP",
                new BigDecimal("250.00")
        );

        Seat domainSeat = new Seat("VIP-A1");

        Event event = new Event();
        event.setId(eventId);
        event.setCorrelationId(new EventId(correlationId));
        event.setSeats(Map.of(
                domainSector,
                List.of(domainSeat)
        ));

        when(eventCRUDRepository.findByCorrelationId(correlationId))
                .thenReturn(Optional.empty());

        repository.save(event);

        ArgumentCaptor<com.dio.az.marketplace.ticketing.infrastructure.persistence.entity.Event>
                eventCaptor = ArgumentCaptor.forClass(
                com.dio.az.marketplace.ticketing.infrastructure.persistence.entity.Event.class
        );

        verify(eventCRUDRepository).save(eventCaptor.capture());

        var savedEvent = eventCaptor.getValue();

        assertEquals(eventId, savedEvent.getId());
        assertEquals(correlationId, savedEvent.getCorrelationId());

        var savedSector = savedEvent.getSectors().getFirst();

        assertEquals(domainSector.getId(), savedSector.getId());
        assertEquals("VIP", savedSector.getCorrelationId());
        assertEquals(
                new BigDecimal("250.00"),
                savedSector.getPrice()
        );

        var savedSeat = savedSector.getSeats().getFirst();

        assertEquals(domainSeat.getId(), savedSeat.getId());
        assertEquals("VIP-A1", savedSeat.getCorrelationId());
    }
    @Test
    void shouldNotDuplicateEventWhenSameUpdateIsReprocessed() {

        UUID correlationId = UUID.randomUUID();
        UUID persistedEventId = UUID.randomUUID();
        UUID persistedSectorId = UUID.randomUUID();
        UUID persistedSeatId = UUID.randomUUID();

        var existingEvent =
                new com.dio.az.marketplace.ticketing.infrastructure.persistence.entity.Event(
                        persistedEventId,
                        correlationId,
                        List.of()
                );

        var persistedSeat =
                new com.dio.az.marketplace.ticketing.infrastructure.persistence.entity.Seat(
                        persistedSeatId,
                        "A01"
                );

        var persistedSector =
                new com.dio.az.marketplace.ticketing.infrastructure.persistence.entity.Sector(
                        persistedSectorId,
                        "VIP",
                        new BigDecimal("250.00"),
                        List.of(persistedSeat)
                );

        when(eventCRUDRepository.findByCorrelationId(correlationId))
                .thenReturn(Optional.of(existingEvent));

        when(eventCRUDRepository.findSectorsWithSeatsByEventCorrelationId(correlationId))
                .thenReturn(List.of(persistedSector));

        Event firstDelivery = createIncomingEvent(correlationId);
        Event secondDelivery = createIncomingEvent(correlationId);

        repository.save(firstDelivery);
        repository.save(secondDelivery);

        assertEquals(persistedEventId, existingEvent.getId());
        assertEquals(persistedSectorId, persistedSector.getId());
        assertEquals(persistedSeatId, persistedSeat.getId());

        assertEquals("VIP", persistedSector.getCorrelationId());
        assertEquals("A01", persistedSeat.getCorrelationId());
        assertEquals(new BigDecimal("250.00"), persistedSector.getPrice());

        assertEquals(1, persistedSector.getSeats().size());

        verify(eventCRUDRepository, times(2))
                .findByCorrelationId(correlationId);

        verify(eventCRUDRepository, times(2))
                .findSectorsWithSeatsByEventCorrelationId(correlationId);

        verify(eventCRUDRepository, never()).save(any(
                com.dio.az.marketplace.ticketing.infrastructure.persistence.entity.Event.class
        ));
    }

    @Test
    void shouldUpdateSectorPriceAndPreserveExistingIdentities() {

        UUID eventId = UUID.randomUUID();
        UUID correlationId = UUID.randomUUID();

        UUID persistedSectorId = UUID.randomUUID();
        UUID persistedSeatId = UUID.randomUUID();

        var existingEvent =
                new com.dio.az.marketplace.ticketing.infrastructure.persistence.entity.Event(
                        eventId,
                        correlationId,
                        List.of()
                );

        var persistedSeat =
                new com.dio.az.marketplace.ticketing.infrastructure.persistence.entity.Seat(
                        persistedSeatId,
                        "VIP-A1"
                );

        var persistedSector =
                new com.dio.az.marketplace.ticketing.infrastructure.persistence.entity.Sector(
                        persistedSectorId,
                        "VIP",
                        new BigDecimal("100.00"),
                        List.of(persistedSeat)
                );

        when(eventCRUDRepository.findByCorrelationId(correlationId))
                .thenReturn(Optional.of(existingEvent));

        when(eventCRUDRepository.findSectorsWithSeatsByEventCorrelationId(correlationId))
                .thenReturn(List.of(persistedSector));

        Event incomingEvent = new Event();

        incomingEvent.setId(UUID.randomUUID());
        incomingEvent.setCorrelationId(new EventId(correlationId));

        Sector incomingSector = new Sector(
                "VIP",
                new BigDecimal("250.00")
        );

        Seat incomingSeat = new Seat("VIP-A1");

        incomingEvent.setSeats(Map.of(
                incomingSector,
                List.of(incomingSeat)
        ));

        repository.save(incomingEvent);

        assertEquals(
                new BigDecimal("250.00"),
                persistedSector.getPrice()
        );

        assertEquals(
                persistedSectorId,
                persistedSector.getId()
        );

        assertEquals(
                "VIP",
                persistedSector.getCorrelationId()
        );

        assertEquals(
                persistedSeatId,
                persistedSeat.getId()
        );

        assertEquals(
                "VIP-A1",
                persistedSeat.getCorrelationId()
        );

        assertEquals(eventId, existingEvent.getId());

        verify(eventCRUDRepository, never()).save(any(
                com.dio.az.marketplace.ticketing.infrastructure.persistence.entity.Event.class
        ));
    }

    @Test
    void shouldRejectSectorNameChangeWithDifferentCapitalization() {

        UUID correlationId = UUID.randomUUID();

        var existingEvent =
                new com.dio.az.marketplace.ticketing.infrastructure.persistence.entity.Event(
                        UUID.randomUUID(),
                        correlationId,
                        List.of()
                );

        var persistedSector =
                new com.dio.az.marketplace.ticketing.infrastructure.persistence.entity.Sector(
                        UUID.randomUUID(),
                        "VIP",
                        new BigDecimal("100.00"),
                        List.of()
                );

        when(eventCRUDRepository.findByCorrelationId(correlationId))
                .thenReturn(Optional.of(existingEvent));

        when(eventCRUDRepository.findSectorsWithSeatsByEventCorrelationId(correlationId))
                .thenReturn(List.of(persistedSector));

        Event incomingEvent = new Event();
        incomingEvent.setId(UUID.randomUUID());
        incomingEvent.setCorrelationId(new EventId(correlationId));

        incomingEvent.setSeats(Map.of(
                new Sector("Vip", new BigDecimal("200.00")),
                List.of()
        ));

        assertThrows(
                IllegalStateException.class,
                () -> repository.save(incomingEvent)
        );

        assertEquals(
                new BigDecimal("100.00"),
                persistedSector.getPrice()
        );
    }
    @Test
    void shouldRejectSeatCodeChangeWithDifferentCapitalization() {

        UUID correlationId = UUID.randomUUID();

        var existingEvent =
                new com.dio.az.marketplace.ticketing.infrastructure.persistence.entity.Event(
                        UUID.randomUUID(),
                        correlationId,
                        List.of()
                );

        var persistedSeat =
                new com.dio.az.marketplace.ticketing.infrastructure.persistence.entity.Seat(
                        UUID.randomUUID(),
                        "VIP-A1"
                );

        var persistedSector =
                new com.dio.az.marketplace.ticketing.infrastructure.persistence.entity.Sector(
                        UUID.randomUUID(),
                        "VIP",
                        new BigDecimal("100.00"),
                        List.of(persistedSeat)
                );

        when(eventCRUDRepository.findByCorrelationId(correlationId))
                .thenReturn(Optional.of(existingEvent));

        when(eventCRUDRepository.findSectorsWithSeatsByEventCorrelationId(correlationId))
                .thenReturn(List.of(persistedSector));

        Event incomingEvent = new Event();
        incomingEvent.setId(UUID.randomUUID());
        incomingEvent.setCorrelationId(new EventId(correlationId));

        incomingEvent.setSeats(Map.of(
                new Sector("VIP", new BigDecimal("200.00")),
                List.of(new Seat("vip-a1"))
        ));

        assertThrows(
                IllegalStateException.class,
                () -> repository.save(incomingEvent)
        );

        assertEquals(
                "VIP-A1",
                persistedSeat.getCorrelationId()
        );

        assertEquals(
                new BigDecimal("100.00"),
                persistedSector.getPrice()
        );
    }
    @Test
    void shouldRejectSectorNameChangeWithWhitespace() {

        UUID correlationId = UUID.randomUUID();

        var existingEvent =
                new com.dio.az.marketplace.ticketing.infrastructure.persistence.entity.Event(
                        UUID.randomUUID(),
                        correlationId,
                        List.of()
                );

        var persistedSector =
                new com.dio.az.marketplace.ticketing.infrastructure.persistence.entity.Sector(
                        UUID.randomUUID(),
                        "VIP",
                        new BigDecimal("100.00"),
                        List.of()
                );

        when(eventCRUDRepository.findByCorrelationId(correlationId))
                .thenReturn(Optional.of(existingEvent));

        when(eventCRUDRepository.findSectorsWithSeatsByEventCorrelationId(correlationId))
                .thenReturn(List.of(persistedSector));

        Event incomingEvent = new Event();
        incomingEvent.setId(UUID.randomUUID());
        incomingEvent.setCorrelationId(new EventId(correlationId));

        incomingEvent.setSeats(Map.of(
                new Sector(" VIP ", new BigDecimal("200.00")),
                List.of()
        ));

        assertThrows(
                IllegalStateException.class,
                () -> repository.save(incomingEvent)
        );
    }


    @Test
    void shouldRejectSectorStructureChanges() {

        UUID correlationId = UUID.randomUUID();

        var existingEvent =
                new com.dio.az.marketplace.ticketing.infrastructure.persistence.entity.Event(
                        UUID.randomUUID(),
                        correlationId,
                        List.of()
                );

        var persistedSector =
                new com.dio.az.marketplace.ticketing.infrastructure.persistence.entity.Sector(
                        UUID.randomUUID(),
                        "VIP",
                        new BigDecimal("100.00"),
                        List.of()
                );

        when(eventCRUDRepository.findByCorrelationId(correlationId))
                .thenReturn(Optional.of(existingEvent));

        when(eventCRUDRepository.findSectorsWithSeatsByEventCorrelationId(correlationId))
                .thenReturn(List.of(persistedSector));

        Event incomingEvent = new Event();
        incomingEvent.setId(UUID.randomUUID());
        incomingEvent.setCorrelationId(new EventId(correlationId));

        Sector vip = new Sector("VIP", new BigDecimal("250.00"));
        Sector pista = new Sector("PISTA", new BigDecimal("100.00"));

        incomingEvent.setSeats(Map.of(
                vip, List.of(),
                pista, List.of()
        ));

        assertThrows(
                IllegalStateException.class,
                () -> repository.save(incomingEvent)
        );

        verify(eventCRUDRepository, never()).save(any(
                com.dio.az.marketplace.ticketing.infrastructure.persistence.entity.Event.class
        ));
    }


    @Test
    void shouldRejectSeatStructureChanges() {

        UUID correlationId = UUID.randomUUID();

        var existingEvent =
                new com.dio.az.marketplace.ticketing.infrastructure.persistence.entity.Event(
                        UUID.randomUUID(),
                        correlationId,
                        List.of()
                );

        var persistedSeat =
                new com.dio.az.marketplace.ticketing.infrastructure.persistence.entity.Seat(
                        UUID.randomUUID(),
                        "VIP-A1"
                );

        var persistedSector =
                new com.dio.az.marketplace.ticketing.infrastructure.persistence.entity.Sector(
                        UUID.randomUUID(),
                        "VIP",
                        new BigDecimal("100.00"),
                        List.of(persistedSeat)
                );

        when(eventCRUDRepository.findByCorrelationId(correlationId))
                .thenReturn(Optional.of(existingEvent));

        when(eventCRUDRepository.findSectorsWithSeatsByEventCorrelationId(correlationId))
                .thenReturn(List.of(persistedSector));

        Event incomingEvent = new Event();
        incomingEvent.setId(UUID.randomUUID());
        incomingEvent.setCorrelationId(new EventId(correlationId));

        Sector incomingSector = new Sector(
                "VIP",
                new BigDecimal("250.00")
        );

        incomingEvent.setSeats(Map.of(
                incomingSector,
                List.of(
                        new Seat("VIP-A1"),
                        new Seat("VIP-A2")
                )
        ));

        assertThrows(
                IllegalStateException.class,
                () -> repository.save(incomingEvent)
        );

        assertEquals(
                new BigDecimal("100.00"),
                persistedSector.getPrice()
        );

        verify(eventCRUDRepository, never()).save(any(
                com.dio.az.marketplace.ticketing.infrastructure.persistence.entity.Event.class
        ));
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
    private Event createIncomingEvent(UUID correlationId) {

        Event event = new Event();

        event.setId(UUID.randomUUID());
        event.setCorrelationId(new EventId(correlationId));

        event.setSeats(Map.of(
                new Sector("VIP", new BigDecimal("250.00")),
                List.of(new Seat("A01"))
        ));

        return event;
    }
}