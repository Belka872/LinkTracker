package backend.academy.linktracker.scrapper.metrics;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@RequiredArgsConstructor
public class MetricsWebConfiguration implements WebMvcConfigurer {
    private final ApiRequestsMetricsInterceptor apiRequestsMetricsInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(apiRequestsMetricsInterceptor).addPathPatterns("/**");
    }
}
