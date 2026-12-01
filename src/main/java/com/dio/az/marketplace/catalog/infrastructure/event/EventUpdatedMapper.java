package com.dio.az.marketplace.catalog.infrastructure.event;

import com.dio.az.marketplace.catalog.infrastructure.persistence.entity.EventMetadata;
import com.dio.az.marketplace.commom.infrastructure.event.dto.EventUpdated;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;

@Component
public class EventUpdatedMapper {

    public EventUpdated toEventUpdated(EventMetadata event) {

        List<EventUpdated.Sector> sectors = event.getSectors().stream()
                .map(sector -> {

                    List<EventUpdated.Seat> seats = event.getSeats().stream()
                            .filter(seat -> Objects.equals(
                                    seat.getSectorName(),
                                    sector.getName()
                            ))
                            .map(seat -> new EventUpdated.Seat(
                                    seat.getCode()
                            ))
                            .toList();

                    return new EventUpdated.Sector(
                            sector.getName(),
                            sector.getPrice(),
                            seats
                    );
                })
                .toList();

        return new EventUpdated(
                event.getEventId().toString(),
                sectors
        );
    }
}