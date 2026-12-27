package backend.academy.linktracker.scrapper.configuration;

import backend.academy.linktracker.scrapper.properties.RateLimitingProperties;
import backend.academy.linktracker.scrapper.web.IpRateLimitingInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@RequiredArgsConstructor
public class RateLimitingConfiguration implements WebMvcConfigurer {
    private final RateLimitingProperties properties;
    private final IpRateLimitingInterceptor ipRateLimitingInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        if (!properties.isEnabled()) {
            return;
        }
        registry.addInterceptor(ipRateLimitingInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns(properties.getExcludedPaths());
    }
}
