package com.dio.az.marketplace.ticketing.infrastructure.event;

import com.dio.az.marketplace.contracts.event.dto.EventUpdated;
import com.dio.az.marketplace.ticketing.application.CreateEventUseCase;
import com.dio.az.marketplace.ticketing.application.command.UpdateEventCommand;
import com.dio.az.marketplace.ticketing.infrastructure.event.mapper.EventUpdatedCommandMapper;
import com.dio.az.marketplace.ticketing.infrastructure.kafka.TicketingKafkaRetryPolicy;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.kafka.support.serializer.JacksonJsonDeserializer;
import org.springframework.kafka.support.serializer.JacksonJsonSerializer;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

@SpringJUnitConfig(
        classes = TicketEventConsumerKafkaIntegrationTest.KafkaTestConfiguration.class
)
@EmbeddedKafka(
        partitions = 1,
        topics = {
                "event-updated",
                "event-updated-dlt"
        },
        bootstrapServersProperty = "spring.kafka.bootstrap-servers"
)
@TestPropertySource(properties =
        "spring.kafka.consumer.group-id=event-updated-integration-test"
)
@DirtiesContext
class TicketEventConsumerKafkaIntegrationTest {

    @Autowired
    private KafkaTemplate<String, EventUpdated> kafkaTemplate;

    @Autowired
    private EmbeddedKafkaBroker embeddedKafka;

    @MockitoBean
    private CreateEventUseCase createEventUseCase;

    @Test
    void shouldRetryMessageWhenProcessingFailsTemporarily() throws Exception {

        UUID eventId = UUID.randomUUID();

        EventUpdated event = new EventUpdated(
                eventId.toString(),
                List.of(
                        new EventUpdated.Sector(
                                "VIP",
                                new BigDecimal("250.00"),
                                List.of(
                                        new EventUpdated.Seat("A01"),
                                        new EventUpdated.Seat("A02")
                                )
                        )
                )
        );

        doThrow(new IllegalStateException("Simulated temporary failure"))
                .doNothing()
                .when(createEventUseCase)
                .execute(any(UpdateEventCommand.class));

        kafkaTemplate.send(
                "event-updated",
                eventId.toString(),
                event
        ).get(10, TimeUnit.SECONDS);

        verify(createEventUseCase, timeout(10_000).times(2))
                .execute(any(UpdateEventCommand.class));
    }

    @Test
    void shouldSendPoisonMessageToDltAndProcessNextMessage()
            throws Exception {

        UUID failingEventId = UUID.randomUUID();
        UUID nextEventId = UUID.randomUUID();

        EventUpdated failingEvent = new EventUpdated(
                failingEventId.toString(),
                List.of(
                        new EventUpdated.Sector(
                                "VIP",
                                new BigDecimal("250.00"),
                                List.of(
                                        new EventUpdated.Seat("A01")
                                )
                        )
                )
        );

        EventUpdated nextEvent = new EventUpdated(
                nextEventId.toString(),
                List.of(
                        new EventUpdated.Sector(
                                "GENERAL",
                                new BigDecimal("100.00"),
                                List.of(
                                        new EventUpdated.Seat("B01")
                                )
                        )
                )
        );

        /*
         * The first event always fails.
         * The next event succeeds.
         *
         * The failing event must be attempted four times:
         * 1 initial delivery + 3 retries.
         */
        doAnswer(invocation -> {

            UpdateEventCommand command = invocation.getArgument(0);

            if (command.eventId().equals(failingEventId)) {
                throw new IllegalStateException(
                        "Simulated permanent event processing failure"
                );
            }

            return null;

        }).when(createEventUseCase)
                .execute(any(UpdateEventCommand.class));

        Map<String, Object> consumerProperties =
                KafkaTestUtils.consumerProps(
                        embeddedKafka,
                        "event-updated-dlt-verification",
                        false
                );

        var dltConsumerFactory =
                new DefaultKafkaConsumerFactory<>(
                        consumerProperties,
                        new StringDeserializer(),
                        new JacksonJsonDeserializer<>(EventUpdated.class)
                                .trustedPackages(
                                        "com.dio.az.marketplace.contracts.event.dto"
                                )
                );

        try (Consumer<String, EventUpdated> dltConsumer =
                     dltConsumerFactory.createConsumer()) {

            embeddedKafka.consumeFromAnEmbeddedTopic(
                    dltConsumer,
                    "event-updated-dlt"
            );

            kafkaTemplate.send(
                    "event-updated",
                    failingEventId.toString(),
                    failingEvent
            ).get(10, TimeUnit.SECONDS);

            kafkaTemplate.send(
                    "event-updated",
                    nextEventId.toString(),
                    nextEvent
            ).get(10, TimeUnit.SECONDS);

            // The poison message must be delivered four times.
            verify(createEventUseCase, timeout(15_000).times(4))
                    .execute(argThat(command ->
                            command.eventId().equals(failingEventId)
                    ));

            // The message after the poison message must still be processed.
            verify(createEventUseCase, timeout(15_000).times(1))
                    .execute(argThat(command ->
                            command.eventId().equals(nextEventId)
                    ));

            ConsumerRecord<String, EventUpdated> deadLetterRecord =
                    KafkaTestUtils.getSingleRecord(
                            dltConsumer,
                            "event-updated-dlt"
                    );

            assertEquals(
                    failingEventId.toString(),
                    deadLetterRecord.key()
            );

            assertEquals(
                    failingEvent,
                    deadLetterRecord.value()
            );

            assertNotNull(
                    deadLetterRecord.headers().lastHeader(
                            KafkaHeaders.DLT_EXCEPTION_MESSAGE
                    )
            );
        }
    }

    @Configuration(proxyBeanMethods = false)
    @EnableKafka
    @Import({
            TicketEventConsumer.class,
            EventUpdatedCommandMapper.class
    })
    static class KafkaTestConfiguration {

        @Bean
        ConsumerFactory<String, EventUpdated> eventUpdatedConsumerFactory(
                @Value("${spring.kafka.bootstrap-servers}")
                String bootstrapServers) {

            Map<String, Object> properties = new HashMap<>();

            properties.put(
                    ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG,
                    bootstrapServers
            );

            properties.put(
                    ConsumerConfig.AUTO_OFFSET_RESET_CONFIG,
                    "earliest"
            );

            properties.put(
                    ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG,
                    false
            );

            var deserializer =
                    new JacksonJsonDeserializer<>(EventUpdated.class)
                            .trustedPackages(
                                    "com.dio.az.marketplace.contracts.event.dto"
                            );

            return new DefaultKafkaConsumerFactory<>(
                    properties,
                    new StringDeserializer(),
                    deserializer
            );
        }

        @Bean
        ProducerFactory<String, EventUpdated> eventUpdatedProducerFactory(
                @Value("${spring.kafka.bootstrap-servers}")
                String bootstrapServers) {

            Map<String, Object> properties = Map.of(
                    ProducerConfig.BOOTSTRAP_SERVERS_CONFIG,
                    bootstrapServers
            );

            return new DefaultKafkaProducerFactory<>(
                    properties,
                    new StringSerializer(),
                    new JacksonJsonSerializer<>()
            );
        }

        @Bean
        KafkaTemplate<String, EventUpdated> kafkaTemplate(
                ProducerFactory<String, EventUpdated> producerFactory) {

            return new KafkaTemplate<>(producerFactory);
        }

        @Bean(name = "kafkaListenerContainerFactory")
        ConcurrentKafkaListenerContainerFactory<String, EventUpdated>
        kafkaListenerContainerFactory(
                ConsumerFactory<String, EventUpdated> consumerFactory,
                KafkaTemplate<String, EventUpdated> kafkaTemplate) {

            var factory =
                    new ConcurrentKafkaListenerContainerFactory<String, EventUpdated>();

            factory.setConsumerFactory(consumerFactory);

            var recoverer = new DeadLetterPublishingRecoverer(kafkaTemplate);

            recoverer.setFailIfSendResultIsError(true);

            var errorHandler = new DefaultErrorHandler(
                    recoverer,
                    TicketingKafkaRetryPolicy.createBackOff()
            );

            factory.setCommonErrorHandler(errorHandler);

            return factory;
        }
    }
}