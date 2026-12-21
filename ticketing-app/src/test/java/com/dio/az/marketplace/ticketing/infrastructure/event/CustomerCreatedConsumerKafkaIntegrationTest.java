package com.dio.az.marketplace.ticketing.infrastructure.event;

import com.dio.az.marketplace.contracts.event.dto.CustomerCreated;
import com.dio.az.marketplace.ticketing.application.port.in.CreateCustomerInputPort;
import com.dio.az.marketplace.ticketing.application.command.CreateCustomerCommand;
import com.dio.az.marketplace.ticketing.infrastructure.event.mapper.CustomerCreatedCommandMapper;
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
import com.dio.az.marketplace.ticketing.infrastructure.kafka.TicketingKafkaRetryPolicy;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@SpringJUnitConfig(
        classes = CustomerCreatedConsumerKafkaIntegrationTest.KafkaTestConfiguration.class
)
@EmbeddedKafka(
        partitions = 1,
        topics = {
                "customer-created",
                "customer-created-dlt"
        },
        bootstrapServersProperty = "spring.kafka.bootstrap-servers"
)
@TestPropertySource(properties =
        "spring.kafka.consumer.group-id=customer-created-integration-test"
)
@DirtiesContext
class CustomerCreatedConsumerKafkaIntegrationTest {

    @Autowired
    private KafkaTemplate<String, CustomerCreated> kafkaTemplate;

    @Autowired
    private EmbeddedKafkaBroker embeddedKafka;

    @MockitoBean
    private CreateCustomerInputPort createCustomerInputPort;

    @Test
    void shouldRetryMessageWhenProcessingFailsTemporarily() throws Exception {

        UUID customerId = UUID.randomUUID();

        CustomerCreated event = new CustomerCreated(
                customerId.toString(),
                "Customer Integration Test"
        );

        doThrow(new IllegalStateException("Simulated temporary failure"))
                .doNothing()
                .when(createCustomerInputPort)
                .execute(any(CreateCustomerCommand.class));

        kafkaTemplate.send(
                "customer-created",
                customerId.toString(),
                event
        ).get(10, TimeUnit.SECONDS);

        verify(createCustomerInputPort, timeout(10_000).times(2))
                .execute(any(CreateCustomerCommand.class));
    }
    @Test
    void shouldSendPoisonMessageToDltAndProcessNextMessage()
            throws Exception {

        UUID failingCustomerId = UUID.randomUUID();
        UUID nextCustomerId = UUID.randomUUID();

        CustomerCreated failingEvent = new CustomerCreated(
                failingCustomerId.toString(),
                "Customer With Permanent Failure"
        );

        CustomerCreated nextEvent = new CustomerCreated(
                nextCustomerId.toString(),
                "Customer After Permanent Failure"
        );

        doAnswer(invocation -> {

            CreateCustomerCommand command = invocation.getArgument(0);

            if (command.customerId().equals(failingCustomerId)) {
                throw new IllegalStateException(
                        "Simulated permanent processing failure"
                );
            }

            return null;

        }).when(createCustomerInputPort)
                .execute(any(CreateCustomerCommand.class));

        Map<String, Object> consumerProperties =
                KafkaTestUtils.consumerProps(
                        embeddedKafka,
                        "dlt-verification",
                        false
                );

        var dltConsumerFactory =
                new DefaultKafkaConsumerFactory<>(
                        consumerProperties,
                        new StringDeserializer(),
                        new JacksonJsonDeserializer<>(CustomerCreated.class)
                                .trustedPackages(
                                        "com.dio.az.marketplace.contracts.event.dto"
                                )
                );

        try (org.apache.kafka.clients.consumer.Consumer<String, CustomerCreated> dltConsumer =
                     dltConsumerFactory.createConsumer()) {

            embeddedKafka.consumeFromAnEmbeddedTopic(
                    dltConsumer,
                    "customer-created-dlt"
            );

            kafkaTemplate.send(
                    "customer-created",
                    failingCustomerId.toString(),
                    failingEvent
            ).get(10, TimeUnit.SECONDS);

            kafkaTemplate.send(
                    "customer-created",
                    nextCustomerId.toString(),
                    nextEvent
            ).get(10, TimeUnit.SECONDS);

            verify(createCustomerInputPort, timeout(15_000).times(4))
                    .execute(argThat(command ->
                            command.customerId().equals(failingCustomerId)
                    ));

            verify(createCustomerInputPort, timeout(15_000).times(1))
                    .execute(argThat(command ->
                            command.customerId().equals(nextCustomerId)
                    ));

            ConsumerRecord<String, CustomerCreated> deadLetterRecord =
                    KafkaTestUtils.getSingleRecord(
                            dltConsumer,
                            "customer-created-dlt"
                    );

            assertEquals(
                    failingCustomerId.toString(),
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
            CustomerCreatedConsumer.class,
            CustomerCreatedCommandMapper.class
    })
    static class KafkaTestConfiguration {

        @Bean
        ConsumerFactory<String, CustomerCreated> customerCreatedConsumerFactory(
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
                    new JacksonJsonDeserializer<>(CustomerCreated.class)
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
        ProducerFactory<String, CustomerCreated> customerCreatedProducerFactory(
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
        KafkaTemplate<String, CustomerCreated> kafkaTemplate(
                ProducerFactory<String, CustomerCreated> producerFactory) {

            return new KafkaTemplate<>(producerFactory);
        }

        @Bean(name = "kafkaListenerContainerFactory")
        ConcurrentKafkaListenerContainerFactory<String, CustomerCreated>
        kafkaListenerContainerFactory(
                ConsumerFactory<String, CustomerCreated> consumerFactory,
                KafkaTemplate<String, CustomerCreated> kafkaTemplate) {

            var factory =
                    new ConcurrentKafkaListenerContainerFactory<String, CustomerCreated>();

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