package com.dio.az.marketplace.ticketing.infrastructure.event;

import com.dio.az.marketplace.contracts.event.dto.EventUpdated;
import com.dio.az.marketplace.ticketing.application.CreateEventUseCase;
import com.dio.az.marketplace.ticketing.application.command.UpdateEventCommand;
import com.dio.az.marketplace.ticketing.infrastructure.event.mapper.EventUpdatedCommandMapper;
import org.apache.kafka.clients.consumer.ConsumerConfig;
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
import org.springframework.kafka.support.ExponentialBackOffWithMaxRetries;
import org.springframework.kafka.support.serializer.JacksonJsonDeserializer;
import org.springframework.kafka.support.serializer.JacksonJsonSerializer;
import org.springframework.kafka.test.context.EmbeddedKafka;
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

import static org.mockito.ArgumentMatchers.any;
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

            var backOff = new ExponentialBackOffWithMaxRetries(3);

            backOff.setInitialInterval(1_000L);
            backOff.setMultiplier(2.0);
            backOff.setMaxInterval(4_000L);

            var errorHandler = new DefaultErrorHandler(recoverer, backOff);

            factory.setCommonErrorHandler(errorHandler);

            return factory;
        }
    }
}