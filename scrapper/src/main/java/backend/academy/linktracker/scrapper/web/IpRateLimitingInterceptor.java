package backend.academy.linktracker.scrapper.web;

import backend.academy.linktracker.scrapper.exceptions.RateLimitExceededException;
import backend.academy.linktracker.scrapper.properties.RateLimitingProperties;
import com.google.common.cache.CacheBuilder;
import com.google.common.cache.CacheLoader;
import com.google.common.cache.LoadingCache;
import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class IpRateLimitingInterceptor implements HandlerInterceptor {
    private final RateLimitingProperties properties;
    private final LoadingCache<String, RateLimiter> rateLimiters;

    public IpRateLimitingInterceptor(RateLimitingProperties properties) {
        this.properties = properties;
        this.rateLimiters = CacheBuilder.newBuilder()
                .maximumSize(properties.getMaxIpCacheSize())
                .expireAfterAccess(properties.getLimitRefreshPeriod().toNanos(), TimeUnit.NANOSECONDS)
                .build(CacheLoader.from(this::createRateLimiter));
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String clientIp = clientIp(request);
        RateLimiter rateLimiter = rateLimiters.getUnchecked(clientIp);
        if (!rateLimiter.acquirePermission()) {
            throw new RateLimitExceededException(clientIp);
        }
        return true;
    }

    private RateLimiter createRateLimiter(String clientIp) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(properties.getLimitForPeriod())
                .limitRefreshPeriod(properties.getLimitRefreshPeriod())
                .timeoutDuration(properties.getTimeoutDuration())
                .build();
        return RateLimiter.of(clientIp, config);
    }

    private static String clientIp(HttpServletRequest request) {
        String forwardedFor = request.getHeader("X-Forwarded-For");
        if (StringUtils.hasText(forwardedFor)) {
            return forwardedFor.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
