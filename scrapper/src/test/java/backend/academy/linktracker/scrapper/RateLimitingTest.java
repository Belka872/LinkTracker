package backend.academy.linktracker.scrapper;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import backend.academy.linktracker.scrapper.controller.GlobalExceptionHandler;
import backend.academy.linktracker.scrapper.properties.RateLimitingProperties;
import backend.academy.linktracker.scrapper.web.IpRateLimitingInterceptor;
import com.google.common.cache.Cache;
import java.time.Duration;
import java.util.Map;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

class RateLimitingTest {

    @Test
    void shouldReturn429WhenRequestLimitFromSameIpIsExceeded() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new TestController())
                .addInterceptors(new IpRateLimitingInterceptor(rateLimitingProperties()))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        mockMvc.perform(get("/limited").header("X-Forwarded-For", "10.0.0.1")).andExpect(status().isOk());
        mockMvc.perform(get("/limited").header("X-Forwarded-For", "10.0.0.1")).andExpect(status().isOk());
        mockMvc.perform(get("/limited").header("X-Forwarded-For", "10.0.0.1")).andExpect(status().isTooManyRequests());
        mockMvc.perform(get("/limited").header("X-Forwarded-For", "10.0.0.2")).andExpect(status().isOk());
    }

    @Test
    void shouldEvictInactiveIpRateLimiters() throws Exception {
        RateLimitingProperties properties = rateLimitingProperties();
        properties.setLimitRefreshPeriod(Duration.ofMillis(20));
        IpRateLimitingInterceptor interceptor = new IpRateLimitingInterceptor(properties);
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new TestController())
                .addInterceptors(interceptor)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        mockMvc.perform(get("/limited").header("X-Forwarded-For", "10.0.0.1")).andExpect(status().isOk());
        mockMvc.perform(get("/limited").header("X-Forwarded-For", "10.0.0.2")).andExpect(status().isOk());
        mockMvc.perform(get("/limited").header("X-Forwarded-For", "10.0.0.3")).andExpect(status().isOk());

        Thread.sleep(50);

        mockMvc.perform(get("/limited").header("X-Forwarded-For", "10.0.0.4")).andExpect(status().isOk());

        Assertions.assertThat(rateLimiterCount(interceptor)).isLessThanOrEqualTo(1);
    }

    private static RateLimitingProperties rateLimitingProperties() {
        RateLimitingProperties properties = new RateLimitingProperties();
        properties.setLimitForPeriod(2);
        properties.setLimitRefreshPeriod(Duration.ofSeconds(1));
        properties.setTimeoutDuration(Duration.ZERO);
        return properties;
    }

    private static long rateLimiterCount(IpRateLimitingInterceptor interceptor) {
        Object rateLimiters = ReflectionTestUtils.getField(interceptor, "rateLimiters");
        if (rateLimiters instanceof Cache<?, ?> cache) {
            cache.cleanUp();
            return cache.size();
        }
        return ((Map<?, ?>) rateLimiters).size();
    }

    @RestController
    private static final class TestController {
        @GetMapping("/limited")
        String limited() {
            return "ok";
        }
    }
}
