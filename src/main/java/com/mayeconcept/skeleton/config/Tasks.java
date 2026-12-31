package com.mayeconcept.skeleton.config;

import java.util.concurrent.ThreadPoolExecutor;
import org.slf4j.MDC;
import org.springframework.context.annotation.*;
import org.springframework.scheduling.annotation.*;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
@EnableAsync
@EnableScheduling
public class Tasks {
    @Bean
    ThreadPoolTaskExecutor emailExecutor() {
        var pool = new ThreadPoolTaskExecutor();
        pool.setTaskDecorator(task -> {
            String requestId = MDC.get("requestId");
            return () -> {
                String previous = MDC.get("requestId");
                try {
                    setRequestId(requestId);
                    task.run();
                } finally {
                    setRequestId(previous);
                }
            };
        });
        pool.setCorePoolSize(2);
        pool.setMaxPoolSize(4);
        pool.setQueueCapacity(100);
        pool.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        pool.setWaitForTasksToCompleteOnShutdown(true);
        pool.setAwaitTerminationSeconds(30);
        return pool;
    }

    private static void setRequestId(String id) {
        if (id == null) MDC.remove("requestId");
        else MDC.put("requestId", id);
    }
}
