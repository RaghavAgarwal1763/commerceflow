package com.raghav.commerceflow.orderservice;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Typed binding of commerceflow.product-service.* (values such as "2s" become Durations). */
@ConfigurationProperties("commerceflow.product-service")
record ProductServiceProperties(String baseUrl, Duration connectTimeout, Duration readTimeout) {
}
