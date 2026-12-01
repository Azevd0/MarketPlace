package com.dio.az.marketplace.catalog.infrastructure.kafka;

import com.dio.az.marketplace.commom.infrastructure.event.dto.EventUpdated;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class EventUpdatedProducer {

    private static final Logger logger =
            LoggerFactory.getLogger(EventUpdatedProducer.class);

    private static final String TOPIC = "event-updated";

    private final KafkaTemplate<String, EventUpdated> kafkaTemplate;

    public EventUpdatedProducer(
            KafkaTemplate<String, EventUpdated> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void publish(EventUpdated event) {

        kafkaTemplate.send(TOPIC, event.id(), event)
                .whenComplete((result, exception) -> {

                    if (exception != null) {
                        logger.error(
                                "Failed to publish EventUpdated. EventId: {}",
                                event.id(),
                                exception
                        );
                        return;
                    }

                    logger.info(
                            "EventUpdated published. EventId: {}, Topic: {}, Partition: {}, Offset: {}",
                            event.id(),
                            result.getRecordMetadata().topic(),
                            result.getRecordMetadata().partition(),
                            result.getRecordMetadata().offset()
                    );
                });
    }
}