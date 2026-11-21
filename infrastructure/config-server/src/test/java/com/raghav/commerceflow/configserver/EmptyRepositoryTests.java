package com.raghav.commerceflow.configserver;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class EmptyRepositoryTests {

    @TempDir
    static Path repository;

    @LocalServerPort
    private int port;

    @DynamicPropertySource
    static void repositoryLocation(DynamicPropertyRegistry registry) {
        GitConfigTestRepository.create(repository, false);
        registry.add("spring.cloud.config.server.git.uri", () -> repository.toUri().toString());
    }

    @Test
    void returnsNotFoundWhenNoConfigurationExists() {
        assertThatThrownBy(() -> RestClient.create("http://localhost:" + port)
                .get().uri("/missing-service/default").retrieve().toBodilessEntity())
                .isInstanceOf(HttpClientErrorException.NotFound.class);
    }
}
