package com.raghav.commerceflow.configserver;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.HttpClientErrorException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ConfigServerApplicationTests {

    private static final ParameterizedTypeReference<Map<String, Object>> JSON_OBJECT =
            new ParameterizedTypeReference<>() { };

    @LocalServerPort
    private int port;

    @TempDir
    static Path repository;

    @DynamicPropertySource
    static void repositoryLocation(DynamicPropertyRegistry registry) {
        GitConfigTestRepository.create(repository, true);
        registry.add("spring.cloud.config.server.git.uri", () -> repository.toUri().toString());
    }

    @Test
    void servesSharedDefaultsAndApplicationOverrides() {
        Map<String, Object> environment = get("/product-service/default");

        assertThat(environment).containsEntry("name", "product-service");
        assertThat(environment.get("profiles")).isEqualTo(List.of("default"));
        assertThat(environment.get("version")).asString().matches("[0-9a-f]{40}");
        assertThat(property(environment, "commerceflow.platform.name")).isEqualTo("CommerceFlow");
        assertThat(property(environment, "commerceflow.config.message")).isEqualTo("Product configuration loaded");
        assertThat(property(environment, "commerceflow.product.page-size")).isEqualTo("20");
        assertThat(property(environment, "spring.application.name")).isNull();
    }

    @Test
    void profileOverridesApplicationAndSharedDefaults() {
        Map<String, Object> environment = get("/product-service/dev");

        assertThat(property(environment, "commerceflow.config.message"))
                .isEqualTo("Product development configuration loaded");
        assertThat(property(environment, "commerceflow.product.page-size")).isEqualTo("5");
        assertThat(property(environment, "commerceflow.platform.name")).isEqualTo("CommerceFlow");
    }

    @Test
    void unknownApplicationStillReceivesSharedDefaults() {
        Map<String, Object> environment = get("/unknown-service/default");

        assertThat(property(environment, "commerceflow.platform.name")).isEqualTo("CommerceFlow");
        assertThat(property(environment, "commerceflow.product.page-size")).isNull();
    }

    @Test
    void exposesHealthEndpoint() {
        assertThat(get("/actuator/health")).containsEntry("status", "UP");
    }

    @Test
    void selectsConfigurationByBranch() {
        Map<String, Object> release = get("/product-service/default/release");

        assertThat(release).containsEntry("label", "release");
        assertThat(property(release, "commerceflow.product.page-size")).isEqualTo("50");
        assertThat(property(get("/product-service/default/main"), "commerceflow.product.page-size"))
                .isEqualTo("20");
    }

    @Test
    void selectsConfigurationByTagAndCommit() {
        Map<String, Object> tagged = get("/product-service/default/v1");
        Map<String, Object> byCommit = get("/product-service/default/" + tagged.get("version"));

        assertThat(tagged).containsEntry("label", "v1");
        assertThat(property(tagged, "commerceflow.product.page-size")).isEqualTo("20");
        assertThat(byCommit.get("version")).isEqualTo(tagged.get("version"));
        assertThat(property(byCommit, "commerceflow.product.page-size")).isEqualTo("20");
    }

    @Test
    void returnsNotFoundForMissingLabel() {
        assertThatThrownBy(() -> get("/product-service/default/missing-branch"))
                .isInstanceOf(HttpClientErrorException.NotFound.class);
    }

    private Map<String, Object> get(String path) {
        return RestClient.create("http://localhost:" + port).get().uri(path)
                .retrieve().body(JSON_OBJECT);
    }

    private Object property(Map<String, Object> environment, String key) {
        // Config Server returns property sources in descending priority order.
        List<?> sources = (List<?>) environment.get("propertySources");
        for (Object source : sources) {
            Map<?, ?> values = (Map<?, ?>) ((Map<?, ?>) source).get("source");
            if (values.containsKey(key)) {
                return values.get(key);
            }
        }
        return null;
    }
}
