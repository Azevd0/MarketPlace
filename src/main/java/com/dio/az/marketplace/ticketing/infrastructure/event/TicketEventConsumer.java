package com.dio.az.marketplace.ticketing.infrastructure.event;

import com.dio.az.marketplace.commom.infrastructure.event.dto.EventUpdated;
import com.dio.az.marketplace.ticketing.application.CreateEventUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class TicketEventConsumer {

    private static final Logger logger =
            LoggerFactory.getLogger(TicketEventConsumer.class);

    private final CreateEventUseCase createEventUseCase;

    public TicketEventConsumer(CreateEventUseCase createEventUseCase) {
        this.createEventUseCase = createEventUseCase;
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

        createEventUseCase.execute(event);

        logger.info(
                "EventUpdated successfully processed. EventId: {}",
                event.id()
        );
    }
}