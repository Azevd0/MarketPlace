package com.dio.az.marketplace.ticketing.application.command;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public record UpdateEventCommand(
        UUID eventId,
        List<SectorSnapshot> sectors
) {
    public UpdateEventCommand {
        Objects.requireNonNull(eventId, "eventId cannot be null");
        sectors = List.copyOf(sectors);
    }

    public record SectorSnapshot(
            String name,
            BigDecimal price,
            List<String> seatCodes
    ) {
        public SectorSnapshot {
            Objects.requireNonNull(name, "Sector name cannot be null");
            Objects.requireNonNull(price, "Sector price cannot be null");
            seatCodes = List.copyOf(seatCodes);
        }
    }
}