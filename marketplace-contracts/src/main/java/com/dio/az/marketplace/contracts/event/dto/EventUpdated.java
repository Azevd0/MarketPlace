package com.dio.az.marketplace.contracts.event.dto;

import java.math.BigDecimal;
import java.util.List;

public record EventUpdated(
        String id,
        List<Sector> sectors
) {

    public record Sector(
            String id,
            BigDecimal price,
            List<Seat> seats
    ) {
    }

    public record Seat(String number) {
    }
}