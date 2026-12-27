package backend.academy.linktracker.scrapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadRequest;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import backend.academy.linktracker.scrapper.configuration.HttpClientFactory;
import backend.academy.linktracker.scrapper.configuration.ResilienceConfiguration;
import backend.academy.linktracker.scrapper.configuration.RestClientTimeoutConfiguration;
import backend.academy.linktracker.scrapper.properties.HttpClientReliabilityProperties;
import com.sun.net.httpserver.HttpServer;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

class HttpClientReliabilityTest {
    private static final String BASE_URL = "https://service.test";

    @Test
    void shouldFailFastOnReadTimeout() throws IOException {
        HttpServer server = delayedServer(Duration.ofMillis(500));
        try {
            HttpClientReliabilityProperties properties = defaultProperties();
            properties.setReadTimeout(Duration.ofMillis(100));
            properties.getRetry().setMaxAttempts(1);
            String baseUrl = "http://localhost:" + server.getAddress().getPort();
            RestClient restClient = RestClient.builder()
                    .baseUrl(baseUrl)
                    .requestFactory(new RestClientTimeoutConfiguration(properties).clientHttpRequestFactory())
                    .build();
            TestHttpClient client = httpClientFactory(properties).create(restClient, TestHttpClient.class);

            long startedAt = System.nanoTime();

            assertThatThrownBy(client::getValue).isInstanceOf(RestClientException.class);
            assertThat(Duration.ofNanos(System.nanoTime() - startedAt)).isLessThan(Duration.ofMillis(500));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void shouldRetryRetryableStatusUntilSuccess() {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        TestHttpClient client = client(builder, defaultProperties());

        server.expect(requestTo(BASE_URL + "/value"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withServerError());
        server.expect(requestTo(BASE_URL + "/value"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withServerError());
        server.expect(requestTo(BASE_URL + "/value"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("ok", MediaType.TEXT_PLAIN));

        assertThat(client.getValue()).isEqualTo("ok");
        server.verify();
    }

    @Test
    void shouldNotRetryNonRetryableStatus() {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        TestHttpClient client = client(builder, defaultProperties());

        server.expect(requestTo(BASE_URL + "/value"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withBadRequest());

        assertThatThrownBy(client::getValue).isInstanceOf(RestClientResponseException.class);
        server.verify();
    }

    @Test
    void shouldConfigureConstantBackoffByDefault() {
        HttpClientReliabilityProperties properties = defaultProperties();
        properties.getRetry().setWaitDuration(Duration.ofMillis(50));

        var retryConfig = new ResilienceConfiguration(properties).retryConfig();

        assertThat(retryConfig.getIntervalFunction().apply(1)).isEqualTo(50L);
        assertThat(retryConfig.getIntervalFunction().apply(2)).isEqualTo(50L);
    }

    @Test
    void shouldConfigureExponentialBackoffWhenEnabled() {
        HttpClientReliabilityProperties properties = defaultProperties();
        properties.getRetry().setWaitDuration(Duration.ofMillis(50));
        properties.getRetry().setBackoffStrategy(HttpClientReliabilityProperties.BackoffStrategy.EXPONENTIAL);
        properties.getRetry().setExponentialMultiplier(2.0);

        var retryConfig = new ResilienceConfiguration(properties).retryConfig();

        assertThat(retryConfig.getIntervalFunction().apply(1)).isEqualTo(50L);
        assertThat(retryConfig.getIntervalFunction().apply(2)).isEqualTo(100L);
        assertThat(retryConfig.getIntervalFunction().apply(3)).isEqualTo(200L);
    }

    @Test
    void shouldOpenCircuitBreakerAndSkipExternalCall() {
        HttpClientReliabilityProperties properties = circuitBreakerProperties();
        properties.getRetry().setMaxAttempts(1);
        ResilienceConfiguration configuration = new ResilienceConfiguration(properties);
        CircuitBreakerRegistry circuitBreakerRegistry = configuration.circuitBreakerRegistry();

        RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        TestHttpClient client = new HttpClientFactory(configuration.retryRegistry(), circuitBreakerRegistry)
                .create(builder.build(), TestHttpClient.class);

        server.expect(requestTo(BASE_URL + "/value")).andRespond(withServerError());
        server.expect(requestTo(BASE_URL + "/value")).andRespond(withServerError());

        assertThatThrownBy(client::getValue).isInstanceOf(RestClientResponseException.class);
        assertThatThrownBy(client::getValue).isInstanceOf(RestClientResponseException.class);
        CircuitBreaker circuitBreaker = circuitBreakerRegistry.circuitBreaker(TestHttpClient.class.getSimpleName());

        assertThat(circuitBreaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);
        assertThatThrownBy(client::getValue).isInstanceOf(CallNotPermittedException.class);
        server.verify();
    }

    @Test
    void shouldCloseCircuitBreakerAfterSuccessfulHalfOpenCalls() {
        HttpClientReliabilityProperties properties = circuitBreakerProperties();
        properties.getRetry().setMaxAttempts(1);
        ResilienceConfiguration configuration = new ResilienceConfiguration(properties);
        CircuitBreakerRegistry circuitBreakerRegistry = configuration.circuitBreakerRegistry();

        RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        TestHttpClient client = new HttpClientFactory(configuration.retryRegistry(), circuitBreakerRegistry)
                .create(builder.build(), TestHttpClient.class);
        CircuitBreaker circuitBreaker = circuitBreakerRegistry.circuitBreaker(TestHttpClient.class.getSimpleName());

        server.expect(requestTo(BASE_URL + "/value")).andRespond(withServerError());
        server.expect(requestTo(BASE_URL + "/value")).andRespond(withServerError());
        server.expect(requestTo(BASE_URL + "/value")).andRespond(withSuccess("ok", MediaType.TEXT_PLAIN));
        server.expect(requestTo(BASE_URL + "/value")).andRespond(withSuccess("ok", MediaType.TEXT_PLAIN));
        assertThatThrownBy(client::getValue).isInstanceOf(RestClientResponseException.class);
        assertThatThrownBy(client::getValue).isInstanceOf(RestClientResponseException.class);
        assertThat(circuitBreaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);

        await().atMost(Duration.ofSeconds(1))
                .untilAsserted(() -> assertThatCode(client::getValue).doesNotThrowAnyException());
        assertThatCode(client::getValue).doesNotThrowAnyException();

        assertThat(circuitBreaker.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
        server.verify();
    }

    @Test
    void shouldReopenCircuitBreakerAfterFailedHalfOpenCall() {
        HttpClientReliabilityProperties properties = circuitBreakerProperties();
        properties.getRetry().setMaxAttempts(1);
        properties.getCircuitBreaker().setPermittedNumberOfCallsInHalfOpenState(1);
        ResilienceConfiguration configuration = new ResilienceConfiguration(properties);
        CircuitBreakerRegistry circuitBreakerRegistry = configuration.circuitBreakerRegistry();

        RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        TestHttpClient client = new HttpClientFactory(configuration.retryRegistry(), circuitBreakerRegistry)
                .create(builder.build(), TestHttpClient.class);
        CircuitBreaker circuitBreaker = circuitBreakerRegistry.circuitBreaker(TestHttpClient.class.getSimpleName());

        server.expect(requestTo(BASE_URL + "/value")).andRespond(withServerError());
        server.expect(requestTo(BASE_URL + "/value")).andRespond(withServerError());
        server.expect(requestTo(BASE_URL + "/value")).andRespond(withServerError());
        assertThatThrownBy(client::getValue).isInstanceOf(RestClientResponseException.class);
        assertThatThrownBy(client::getValue).isInstanceOf(RestClientResponseException.class);
        assertThat(circuitBreaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);

        await().atMost(Duration.ofSeconds(1)).untilAsserted(() -> assertThatThrownBy(client::getValue)
                .isInstanceOf(RestClientResponseException.class));

        assertThat(circuitBreaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);
        server.verify();
    }

    private static TestHttpClient client(RestClient.Builder builder, HttpClientReliabilityProperties properties) {
        return httpClientFactory(properties).create(builder.build(), TestHttpClient.class);
    }

    private static HttpClientFactory httpClientFactory(HttpClientReliabilityProperties properties) {
        ResilienceConfiguration configuration = new ResilienceConfiguration(properties);
        return new HttpClientFactory(configuration.retryRegistry(), configuration.circuitBreakerRegistry());
    }

    private static HttpClientReliabilityProperties defaultProperties() {
        HttpClientReliabilityProperties properties = new HttpClientReliabilityProperties();
        properties.getRetry().setWaitDuration(Duration.ofMillis(10));
        return properties;
    }

    private static HttpClientReliabilityProperties circuitBreakerProperties() {
        HttpClientReliabilityProperties properties = defaultProperties();
        properties.getCircuitBreaker().setSlidingWindowSize(2);
        properties.getCircuitBreaker().setMinimumNumberOfCalls(2);
        properties.getCircuitBreaker().setFailureRateThreshold(50);
        properties.getCircuitBreaker().setPermittedNumberOfCallsInHalfOpenState(2);
        properties.getCircuitBreaker().setWaitDurationInOpenState(Duration.ofMillis(50));
        return properties;
    }

    private static HttpServer delayedServer(Duration delay) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext("/value", exchange -> {
            try {
                Thread.sleep(delay.toMillis());
                byte[] response = "ok".getBytes();
                exchange.sendResponseHeaders(200, response.length);
                exchange.getResponseBody().write(response);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } finally {
                exchange.close();
            }
        });
        server.start();
        return server;
    }

    @HttpExchange
    private interface TestHttpClient {
        @GetExchange("/value")
        String getValue();
    }
}
