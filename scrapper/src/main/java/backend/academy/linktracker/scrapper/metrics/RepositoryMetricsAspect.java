package backend.academy.linktracker.scrapper.metrics;

import lombok.RequiredArgsConstructor;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;

@Aspect
@Component
@RequiredArgsConstructor
public class RepositoryMetricsAspect {
    private final ScrapperMetrics metrics;

    @Around(
            "within(backend.academy.linktracker.scrapper.repository..*) && @within(org.springframework.stereotype.Repository)")
    public Object measureRepositoryCall(ProceedingJoinPoint joinPoint) throws Throwable {
        long startedAt = System.nanoTime();
        try {
            return joinPoint.proceed();
        } finally {
            String repository = joinPoint.getSignature().getDeclaringType().getSimpleName();
            metrics.recordDuration("database", repository, (System.nanoTime() - startedAt) / 1_000_000.0);
        }
    }
}
