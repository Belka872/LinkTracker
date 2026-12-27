package backend.academy.linktracker.scrapper.configuration;

import backend.academy.linktracker.scrapper.properties.SchedulerProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
public class ExecutorConfiguration {

    @Bean
    @Primary
    public AsyncTaskExecutor linkUpdateExecutor(SchedulerProperties schedulerProperties) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(schedulerProperties.getThreadCount());
        executor.setMaxPoolSize(schedulerProperties.getThreadCount());
        executor.setQueueCapacity(schedulerProperties.getThreadCount());
        executor.setThreadNamePrefix("link-update-worker-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.initialize();
        return executor;
    }
}
