package backend.academy.linktracker.scrapper.metrics;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
@RequiredArgsConstructor
public class ApiRequestsMetricsInterceptor implements HandlerInterceptor {
    private final ScrapperMetrics metrics;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!isTechnicalPath(request.getRequestURI())) {
            metrics.incrementApiRequest(source(request));
        }
        return true;
    }

    private static boolean isTechnicalPath(String path) {
        return path.startsWith("/metrics")
                || path.startsWith("/health")
                || path.startsWith("/actuator")
                || path.startsWith("/swagger-ui")
                || path.startsWith("/v3/api-docs");
    }

    private static String source(HttpServletRequest request) {
        String source = request.getHeader("X-Source");
        if ("bot".equalsIgnoreCase(source)) {
            return "bot";
        }
        return "unknown";
    }
}
