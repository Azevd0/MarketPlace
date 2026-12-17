package com.dio.az.marketplace.ticketing;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.kafka.admin.auto-create=false",
                "spring.kafka.listener.auto-startup=false"
        }
)class TicketingApplicationTests {

    @Test
    void contextLoads() {
    }

}