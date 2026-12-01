package com.dio.az.marketplace.catalog.infrastructure.event;

import com.dio.az.marketplace.catalog.infrastructure.persistence.entity.EventMetadata;
import com.dio.az.marketplace.commom.infrastructure.event.dto.EventUpdated;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class EventUpdatedMapperTest {

    private final EventUpdatedMapper mapper = new EventUpdatedMapper();

    @Test
    void shouldMapEventIdAndSectorInformation() {

        UUID eventId = UUID.randomUUID();

        EventMetadata metadata = createEventMetadata(
                eventId,
                List.of(
                        new EventMetadata.Sector("VIP", new BigDecimal("250.00")),
                        new EventMetadata.Sector("GENERAL", new BigDecimal("100.00"))
                ),
                List.of()
        );

        EventUpdated result = mapper.toEventUpdated(metadata);

        assertNotNull(result);
        assertEquals(eventId.toString(), result.id());

        assertEquals(2, result.sectors().size());

        EventUpdated.Sector vipSector = result.sectors().getFirst();
        EventUpdated.Sector generalSector = result.sectors().get(1);

        assertEquals("VIP", vipSector.id());
        assertEquals(new BigDecimal("250.00"), vipSector.price());

        assertEquals("GENERAL", generalSector.id());
        assertEquals(new BigDecimal("100.00"), generalSector.price());
    }

    @Test
    void shouldAssociateOnlySeatsBelongingToTheirSectors() {

        EventMetadata metadata = createEventMetadata(
                UUID.randomUUID(),
                List.of(
                        new EventMetadata.Sector("VIP", new BigDecimal("250.00")),
                        new EventMetadata.Sector("GENERAL", new BigDecimal("100.00"))
                ),
                List.of(
                        new EventMetadata.Seat("A1", "VIP"),
                        new EventMetadata.Seat("A2", "VIP"),
                        new EventMetadata.Seat("B1", "GENERAL"),
                        new EventMetadata.Seat("B2", "GENERAL"),
                        new EventMetadata.Seat("C1", "BALCONY")
                )
        );

        EventUpdated result = mapper.toEventUpdated(metadata);

        EventUpdated.Sector vipSector = result.sectors().getFirst();
        EventUpdated.Sector generalSector = result.sectors().get(1);

        List<String> vipSeats = vipSector.seats().stream()
                .map(EventUpdated.Seat::number)
                .toList();

        List<String> generalSeats = generalSector.seats().stream()
                .map(EventUpdated.Seat::number)
                .toList();

        assertIterableEquals(
                List.of("A1", "A2"),
                vipSeats
        );

        assertIterableEquals(
                List.of("B1", "B2"),
                generalSeats
        );

        assertFalse(vipSeats.contains("B1"));
        assertFalse(generalSeats.contains("A1"));

        assertFalse(vipSeats.contains("C1"));
        assertFalse(generalSeats.contains("C1"));
    }

    @Test
    void shouldPreserveSeatCodesExactlyAsReceived() {

        EventMetadata metadata = createEventMetadata(
                UUID.randomUUID(),
                List.of(
                        new EventMetadata.Sector("PREMIUM", new BigDecimal("300.00"))
                ),
                List.of(
                        new EventMetadata.Seat("PRE-A01", "PREMIUM"),
                        new EventMetadata.Seat("PRE-A02", "PREMIUM"),
                        new EventMetadata.Seat("PRE-B15", "PREMIUM")
                )
        );

        EventUpdated result = mapper.toEventUpdated(metadata);

        List<String> mappedSeatCodes = result.sectors()
                .getFirst()
                .seats()
                .stream()
                .map(EventUpdated.Seat::number)
                .toList();

        assertIterableEquals(
                List.of("PRE-A01", "PRE-A02", "PRE-B15"),
                mappedSeatCodes
        );
    }

    private EventMetadata createEventMetadata(
            UUID eventId,
            List<EventMetadata.Sector> sectors,
            List<EventMetadata.Seat> seats) {

        return new EventMetadata(
                null,
                eventId,
                "Test event",
                Map.of(),
                sectors,
                seats,
                null,
                null
        );
    }
}