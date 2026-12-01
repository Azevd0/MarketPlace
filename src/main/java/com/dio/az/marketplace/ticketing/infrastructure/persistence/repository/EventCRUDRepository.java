package com.dio.az.marketplace.ticketing.infrastructure.persistence.repository;

import com.dio.az.marketplace.ticketing.infrastructure.persistence.entity.Event;
import com.dio.az.marketplace.ticketing.infrastructure.persistence.entity.Sector;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.data.rest.core.annotation.RepositoryRestResource;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@RepositoryRestResource(exported = false, path = "_event")
public interface EventCRUDRepository extends CrudRepository<Event, UUID> {

    Optional<Event> findByCorrelationId(UUID correlationId);

    @Query("""
            select distinct s
            from Event e
            join e.sectors s
            left join fetch s.seats
            where e.correlationId = :correlationId
            """)
    List<Sector> findSectorsWithSeatsByEventCorrelationId(
            @Param("correlationId") UUID correlationId
    );

    boolean existsByCorrelationIdAndSectors_Seats_CorrelationId(
            UUID eventId,
            String seatId
    );
}