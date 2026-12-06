package com.dio.az.marketplace.ticketing.application;

import com.dio.az.marketplace.ticketing.application.command.UpdateEventCommand;
import com.dio.az.marketplace.ticketing.domain.event_domain.Event;
import com.dio.az.marketplace.ticketing.domain.event_domain.EventId;
import com.dio.az.marketplace.ticketing.domain.event_domain.EventRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CreateEventUseCaseTest {

    @Mock
    private EventRepository eventRepository;

    @InjectMocks
    private CreateEventUseCase createEventUseCase;

    @Test
    void shouldCreateEventUsingCommandData() {

        UUID eventUUID = UUID.randomUUID();

        UpdateEventCommand command = new UpdateEventCommand(
                eventUUID,
                List.of(
                        new UpdateEventCommand.SectorSnapshot(
                                "VIP",
                                new BigDecimal("250.00"),
                                List.of("VIP-A1", "VIP-A2")
                        )
                )
        );

        createEventUseCase.execute(command);

        ArgumentCaptor<Event> eventCaptor =
                ArgumentCaptor.forClass(Event.class);

        verify(eventRepository).save(eventCaptor.capture());

        Event savedEvent = eventCaptor.getValue();

        assertNotNull(savedEvent.getId());
        assertEquals(
                new EventId(eventUUID),
                savedEvent.getCorrelationId()
        );

        assertEquals(1, savedEvent.getSeats().size());

        var sectorEntry = savedEvent.getSeats()
                .entrySet()
                .iterator()
                .next();

        assertEquals(
                "VIP",
                sectorEntry.getKey().getCorrelationId().id()
        );

        assertEquals(
                new BigDecimal("250.00"),
                sectorEntry.getKey().getPrice()
        );

        assertEquals(
                List.of("VIP-A1", "VIP-A2"),
                sectorEntry.getValue().stream()
                        .map(seat -> seat.getCorrelationId().id())
                        .toList()
        );

        verifyNoMoreInteractions(eventRepository);
    }
}