package com.dev.ratelimiterservice;

import com.dev.ratelimiterservice.config.RateLimiterProperties;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
class RateLimiterPropertiesTest {

    @Autowired
    private RateLimiterProperties properties;

    @Test
    void testDefaultValues() {
        assertEquals(10, properties.getBucketCapacity());
        assertEquals(10.0, properties.getRefillRatePerMinute());
    }
}
