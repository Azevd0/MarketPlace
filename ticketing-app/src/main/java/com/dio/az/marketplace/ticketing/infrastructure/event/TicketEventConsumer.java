package com.dio.az.marketplace.ticketing.infrastructure.event;

import com.dio.az.marketplace.contracts.event.dto.EventUpdated;
import com.dio.az.marketplace.ticketing.application.CreateEventUseCase;
import com.dio.az.marketplace.ticketing.application.port.in.UpdateEventInputPort;
import com.dio.az.marketplace.ticketing.infrastructure.event.mapper.EventUpdatedCommandMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class TicketEventConsumer {

    private static final Logger logger =
            LoggerFactory.getLogger(TicketEventConsumer.class);

    private final UpdateEventInputPort updateEventInputPort;
    private final EventUpdatedCommandMapper mapper;

    public TicketEventConsumer(UpdateEventInputPort updateEventInputPort, EventUpdatedCommandMapper mapper) {
        this.updateEventInputPort = updateEventInputPort;
        this.mapper = mapper;
    }

    @KafkaListener(
            topics = "event-updated",
            groupId = "${spring.kafka.consumer.group-id}"
    )
    public void consume(EventUpdated event) {

        logger.info(
                "EventUpdated received from Kafka. EventId: {}",
                event.id()
        );

        var command = mapper.toCommand(event);

        updateEventInputPort.execute(command);

        logger.info(
                "EventUpdated successfully processed. EventId: {}",
                event.id()
        );
    }
}