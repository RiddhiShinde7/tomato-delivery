package com.tomato.dispatch;

import com.tomato.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;

import java.time.Duration;
import java.util.Optional;

/** Reads the dispatch queue on background threads, never inside an HTTP request. */
@Configuration
@EnableScheduling
@EnableAsync
public class DispatchWorker implements SchedulingConfigurer {

    private static final Logger log = LoggerFactory.getLogger(DispatchWorker.class);
    private static final Duration POLL_INTERVAL = Duration.ofMillis(200);

    private final DispatchQueue queue;
    private final DispatchService dispatchService;
    private final int workers;

    public DispatchWorker(DispatchQueue queue, DispatchService dispatchService, AppProperties properties) {
        this.queue = queue;
        this.dispatchService = dispatchService;
        this.workers = properties.dispatch().workers();
    }

    @Override
    public void configureTasks(ScheduledTaskRegistrar registrar) {
        for (int i = 0; i < workers; i++) {
            registrar.addFixedDelayTask(this::processDueJobs, POLL_INTERVAL);
        }
    }

    void processDueJobs() {
        Optional<Long> orderId = queue.claimNext();
        while (orderId.isPresent()) {
            try {
                dispatchService.process(orderId.get());
            } catch (RuntimeException e) {
                // The job stays in the queue and is retried when its lease runs out.
                log.error("Could not dispatch order {}", orderId.get(), e);
            }
            orderId = queue.claimNext();
        }
    }
}
