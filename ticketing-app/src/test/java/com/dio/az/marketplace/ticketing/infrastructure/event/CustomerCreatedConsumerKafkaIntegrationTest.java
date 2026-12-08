package com.dio.az.marketplace.ticketing.infrastructure.event;

import com.dio.az.marketplace.contracts.event.dto.CustomerCreated;
import com.dio.az.marketplace.ticketing.application.CreateCustomerUsecase;
import com.dio.az.marketplace.ticketing.application.command.CreateCustomerCommand;
import com.dio.az.marketplace.ticketing.infrastructure.event.mapper.CustomerCreatedCommandMapper;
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
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.serializer.JacksonJsonDeserializer;
import org.springframework.kafka.support.serializer.JacksonJsonSerializer;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.timeout;

@SpringJUnitConfig(
        classes = CustomerCreatedConsumerKafkaIntegrationTest.KafkaTestConfiguration.class
)
@EmbeddedKafka(
        partitions = 1,
        topics = "customer-created",
        bootstrapServersProperty = "spring.kafka.bootstrap-servers"
)
@TestPropertySource(properties =
        "spring.kafka.consumer.group-id=customer-created-integration-test"
)
@DirtiesContext
class CustomerCreatedConsumerKafkaIntegrationTest {

    @Autowired
    private KafkaTemplate<String, CustomerCreated> kafkaTemplate;

    @MockitoBean
    private CreateCustomerUsecase createCustomerUsecase;

    @Test
    void shouldRetryMessageWhenProcessingFailsTemporarily() throws Exception {

        UUID customerId = UUID.randomUUID();

        CustomerCreated event = new CustomerCreated(
                customerId.toString(),
                "Customer Integration Test"
        );

        doThrow(new IllegalStateException("Simulated temporary failure"))
                .doNothing()
                .when(createCustomerUsecase)
                .execute(any(CreateCustomerCommand.class));

        kafkaTemplate.send(
                "customer-created",
                customerId.toString(),
                event
        ).get(10, TimeUnit.SECONDS);

        verify(createCustomerUsecase, timeout(10_000).times(2))
                .execute(any(CreateCustomerCommand.class));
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
                ConsumerFactory<String, CustomerCreated> consumerFactory) {

            var factory =
                    new ConcurrentKafkaListenerContainerFactory<String, CustomerCreated>();

            factory.setConsumerFactory(consumerFactory);

            factory.setCommonErrorHandler(new DefaultErrorHandler());

            return factory;
        }
    }
}