package com.dio.az.marketplace.ticketing.infrastructure.event.mapper;

import com.dio.az.marketplace.commom.infrastructure.event.dto.EventUpdated;
import com.dio.az.marketplace.ticketing.application.command.UpdateEventCommand;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class EventUpdatedCommandMapper {

    public UpdateEventCommand toCommand(EventUpdated event) {

        return new UpdateEventCommand(
                UUID.fromString(event.id()),
                event.sectors().stream()
                        .map(sector -> new UpdateEventCommand.SectorSnapshot(
                                sector.id(),
                                sector.price(),
                                sector.seats().stream()
                                        .map(EventUpdated.Seat::number)
                                        .toList()
                        ))
                        .toList()
        );
    }
}