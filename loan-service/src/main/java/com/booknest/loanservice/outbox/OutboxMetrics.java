package com.booknest.loanservice.outbox;

import com.booknest.loanservice.repository.OutboxEventRepository;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

@Component
public class OutboxMetrics {

    public OutboxMetrics(MeterRegistry registry, OutboxEventRepository outboxEventRepository) {
        // Evaluated on each Prometheus scrape: number of outbox rows not yet sent to Kafka.
        Gauge.builder("outbox_pending_events", outboxEventRepository, OutboxEventRepository::countBySentAtIsNull)
                .description("Outbox events saved in Postgres but not yet published to Kafka (sentAt IS NULL)")
                .register(registry);
    }
}
