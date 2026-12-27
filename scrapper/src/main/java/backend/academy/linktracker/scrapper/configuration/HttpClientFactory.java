package backend.academy.linktracker.scrapper.configuration;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.retry.RetryRegistry;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.util.function.Supplier;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

@Component
@Slf4j
public class HttpClientFactory {
    private final RetryRegistry retryRegistry;
    private final CircuitBreakerRegistry circuitBreakerRegistry;

    public HttpClientFactory() {
        this(RetryRegistry.of(disabledRetryConfig()), CircuitBreakerRegistry.of(CircuitBreakerConfig.ofDefaults()));
    }

    public HttpClientFactory(RetryRegistry retryRegistry, CircuitBreakerRegistry circuitBreakerRegistry) {
        this.retryRegistry = retryRegistry;
        this.circuitBreakerRegistry = circuitBreakerRegistry;
    }

    public <T> T create(RestClient restClient, Class<T> clientClass) {
        T target = HttpServiceProxyFactory.builderFor(RestClientAdapter.create(restClient))
                .build()
                .createClient(clientClass);
        return resilienceProxy(target, clientClass);
    }

    private <T> T resilienceProxy(T target, Class<T> clientClass) {
        Retry retry = retryRegistry.retry(clientClass.getSimpleName());
        CircuitBreaker circuitBreaker = circuitBreakerRegistry.circuitBreaker(clientClass.getSimpleName());
        circuitBreaker
                .getEventPublisher()
                .onStateTransition(event -> log.info("HTTP client circuit breaker state changed: {}", event));

        Object proxy = Proxy.newProxyInstance(
                clientClass.getClassLoader(), new Class<?>[] {clientClass}, (ignoredProxy, method, args) -> {
                    if (method.getDeclaringClass() == Object.class) {
                        return method.invoke(target, args);
                    }

                    Supplier<Object> call = () -> invokeTarget(target, method, args);
                    Supplier<Object> decorated =
                            Retry.decorateSupplier(retry, CircuitBreaker.decorateSupplier(circuitBreaker, call));
                    return decorated.get();
                });
        return clientClass.cast(proxy);
    }

    private static Object invokeTarget(Object target, java.lang.reflect.Method method, Object[] args) {
        try {
            if (!method.canAccess(target)) {
                method.setAccessible(true);
            }
            return method.invoke(target, args);
        } catch (InvocationTargetException e) {
            throw propagate(e.getCause());
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("Failed to invoke HTTP client method", e);
        }
    }

    private static RuntimeException propagate(Throwable throwable) {
        if (throwable instanceof RuntimeException runtimeException) {
            return runtimeException;
        }
        if (throwable instanceof Error error) {
            throw error;
        }
        return new IllegalStateException("HTTP client invocation failed", throwable);
    }

    private static RetryConfig disabledRetryConfig() {
        return RetryConfig.custom()
                .maxAttempts(1)
                .retryOnException(ignored -> false)
                .build();
    }
}
