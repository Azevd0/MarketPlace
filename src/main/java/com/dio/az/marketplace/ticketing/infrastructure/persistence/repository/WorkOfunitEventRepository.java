package com.dio.az.marketplace.ticketing.infrastructure.persistence.repository;

import com.dio.az.marketplace.ticketing.domain.customer.CustomerId;
import com.dio.az.marketplace.ticketing.domain.event_domain.Event;
import com.dio.az.marketplace.ticketing.domain.event_domain.EventId;
import com.dio.az.marketplace.ticketing.domain.event_domain.EventRepository;
import com.dio.az.marketplace.ticketing.domain.seat_domain.Seat;
import com.dio.az.marketplace.ticketing.domain.seat_domain.SeatId;
import com.dio.az.marketplace.ticketing.domain.sector_domain.Sector;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Repository
public class WorkOfunitEventRepository implements EventRepository {

    private final EventCRUDRepository eventCRUDRepository;
    private final StringRedisTemplate redisTemplate;

    public WorkOfunitEventRepository(
            EventCRUDRepository eventCRUDRepository,
            @Qualifier("ticketingStringRedisTemplate")
            StringRedisTemplate redisTemplate) {

        this.eventCRUDRepository = eventCRUDRepository;
        this.redisTemplate = redisTemplate;
    }

    @Transactional(transactionManager = "ticketingTransactionManager")
    @Override
    public void save(Event event) {

        var existingEvent = eventCRUDRepository
                .findByCorrelationId(event.getCorrelationId().id());

        if (existingEvent.isEmpty()) {
            eventCRUDRepository.save(toEntity(event));
            return;
        }
        var persistedSectors = eventCRUDRepository
                .findSectorsWithSeatsByEventCorrelationId(
                        event.getCorrelationId().id()
                );
        reconcileExistingEvent(persistedSectors, event);
    }

    private com.dio.az.marketplace.ticketing.infrastructure.persistence.entity.Event toEntity(
            Event event) {

        var sectors = event.getSeats().entrySet().stream()
                .map(entry -> {

                    Sector domainSector = entry.getKey();
                    List<Seat> domainSeats = entry.getValue();

                    var seats = domainSeats.stream()
                            .map(seat ->
                                    new com.dio.az.marketplace.ticketing.infrastructure.persistence.entity.Seat(
                                            seat.getId(),
                                            seat.getCorrelationId().id()
                                    )
                            )
                            .toList();

                    return new com.dio.az.marketplace.ticketing.infrastructure.persistence.entity.Sector(
                            domainSector.getId(),
                            domainSector.getCorrelationId().id(),
                            domainSector.getPrice(),
                            seats
                    );
                })
                .toList();

        return new com.dio.az.marketplace.ticketing.infrastructure.persistence.entity.Event(
                event.getId(),
                event.getCorrelationId().id(),
                sectors
        );
    }

    private void reconcileExistingEvent(
            List<com.dio.az.marketplace.ticketing.infrastructure.persistence.entity.Sector> persistedSectors,
            Event incomingEvent) {

        var persistedSectorsById = persistedSectors.stream()
                .collect(Collectors.toMap(
                        sector -> normalize(sector.getCorrelationId()),
                        Function.identity()
                ));

        var incomingSectorsById = incomingEvent.getSeats().entrySet().stream()
                .collect(Collectors.toMap(
                        entry -> normalize(entry.getKey().getCorrelationId().id()),
                        Map.Entry::getValue
                ));

        if (!persistedSectorsById.keySet().equals(incomingSectorsById.keySet())) {
            throw new IllegalStateException(
                    "Event update attempted to modify the sector structure."
            );
        }

        for (var entry : incomingEvent.getSeats().entrySet()) {

            Sector incomingSector = entry.getKey();
            List<Seat> incomingSeats = entry.getValue();

            String sectorCorrelationId = normalize(
                    incomingSector.getCorrelationId().id()
            );

            var persistedSector = persistedSectorsById.get(sectorCorrelationId);

            Set<String> persistedSeatIds = persistedSector.getSeats().stream()
                    .map(seat -> normalize(seat.getCorrelationId()))
                    .collect(Collectors.toSet());

            Set<String> incomingSeatIds = incomingSeats.stream()
                    .map(seat -> normalize(seat.getCorrelationId().id()))
                    .collect(Collectors.toSet());

            if (incomingSeatIds.size() != incomingSeats.size()
                    || !persistedSeatIds.equals(incomingSeatIds)) {

                throw new IllegalStateException(
                        "Event update attempted to modify the seat structure."
                );
            }

            persistedSector.setPrice(incomingSector.getPrice());
        }
    }

//    private Map<String, Map.Entry<Sector, List<Seat>>> indexIncomingSectors(
//            Event incomingEvent) {
//
//        Map<String, Map.Entry<Sector, List<Seat>>> sectors = new HashMap<>();
//
//        for (var entry : incomingEvent.getSeats().entrySet()) {
//
//            String identity = normalize(
//                    entry.getKey().getCorrelationId().id()
//            );
//
//            if (sectors.putIfAbsent(identity, entry) != null) {
//                throw new IllegalStateException(
//                        "Duplicate incoming sector identity: " + identity
//                );
//            }
//        }
//
//        return sectors;
//    }
//
//    private void validateSeatIdentities(
//            com.dio.az.marketplace.ticketing.infrastructure.persistence.entity.Sector persistedSector,
//            List<Seat> incomingSeats,
//            Event incomingEvent) {
//
//        Set<String> persistedSeatIds = new HashSet<>();
//
//        for (var persistedSeat : persistedSector.getSeats()) {
//
//            String identity = normalize(
//                    persistedSeat.getCorrelationId()
//            );
//
//            if (!persistedSeatIds.add(identity)) {
//                throw new IllegalStateException(
//                        "Duplicate persisted seat identity: " + identity
//                );
//            }
//        }
//
//        Set<String> incomingSeatIds = new HashSet<>();
//
//        for (Seat incomingSeat : incomingSeats) {
//
//            String identity = normalize(
//                    incomingSeat.getCorrelationId().id()
//            );
//
//            if (!incomingSeatIds.add(identity)) {
//                throw new IllegalStateException(
//                        "Duplicate incoming seat identity: " + identity
//                );
//            }
//        }
//
//        ensureSameIdentities(
//                "seats of sector " + persistedSector.getCorrelationId(),
//                persistedSeatIds,
//                incomingSeatIds,
//                incomingEvent
//        );
//    }

//    private void ensureSameIdentities(
//            String itemType,
//            Set<String> persisted,
//            Set<String> incoming,
//            Event event) {
//
//        if (!persisted.equals(incoming)) {
//
//            Set<String> missing = new HashSet<>(persisted);
//            missing.removeAll(incoming);
//
//            Set<String> unexpected = new HashSet<>(incoming);
//            unexpected.removeAll(persisted);
//
//            throw new IllegalStateException(
//                    "Immutable event structure changed. Event: "
//                            + event.getCorrelationId().id()
//                            + ". Type: " + itemType
//                            + ". Missing: " + missing
//                            + ". Unexpected: " + unexpected
//            );
//        }
//    }

    private String normalize(String value) {

        if (value == null || value.isBlank()) {
            throw new IllegalStateException(
                    "Correlation identity cannot be null or blank"
            );
        }

        return value.strip().toLowerCase(Locale.ROOT);
    }

    @Override
    public boolean existsSeat(EventId eventId, SeatId seatId) {

        return eventCRUDRepository.existsByCorrelationIdAndSectors_Seats_CorrelationId(
                eventId.id(),
                seatId.id()
        );
    }

    @Override
    public boolean tryLockSeat(
            EventId eventId,
            SeatId seatId,
            CustomerId customerId) {

        String lockKey = "seat:lock:"
                + eventId.id()
                + ":"
                + seatId.id();

        String customer = customerId.id().toString();

        Boolean acquired = redisTemplate.opsForValue()
                .setIfAbsent(
                        lockKey,
                        customer,
                        Duration.ofSeconds(45)
                );

        return Boolean.TRUE.equals(acquired);
    }
}