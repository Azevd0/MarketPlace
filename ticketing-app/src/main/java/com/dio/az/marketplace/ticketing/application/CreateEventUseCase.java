package com.dio.az.marketplace.ticketing.application;

import com.dio.az.marketplace.ticketing.application.command.UpdateEventCommand;
import com.dio.az.marketplace.ticketing.application.port.in.UpdateEventInputPort;
import com.dio.az.marketplace.ticketing.domain.event_domain.Event;
import com.dio.az.marketplace.ticketing.domain.event_domain.EventId;
import com.dio.az.marketplace.ticketing.domain.event_domain.EventRepository;
import com.dio.az.marketplace.ticketing.domain.seat_domain.Seat;
import com.dio.az.marketplace.ticketing.domain.sector_domain.Sector;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class CreateEventUseCase implements UpdateEventInputPort {

    private final EventRepository eventRepository;

    public CreateEventUseCase(EventRepository eventRepository) {
        this.eventRepository = eventRepository;
    }

    @Override
    public void execute(UpdateEventCommand command) {

        Map<Sector, List<Seat>> seats = command.sectors().stream()
                .collect(Collectors.toMap(
                        sector -> new Sector(
                                sector.name(),
                                sector.price()
                        ),
                        sector -> sector.seatCodes().stream()
                                .map(Seat::new)
                                .toList()
                ));

        Event event = new Event();
        event.setId(UUID.randomUUID());
        event.setCorrelationId(new EventId(command.eventId()));
        event.setSeats(seats);

        eventRepository.save(event);
    }
}