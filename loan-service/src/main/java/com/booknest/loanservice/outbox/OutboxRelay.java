package com.booknest.loanservice.outbox;

import com.booknest.loanservice.event.LoanPlacedEvent;
import com.booknest.loanservice.model.OutboxEvent;
import com.booknest.loanservice.repository.OutboxEventRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Component
@RequiredArgsConstructor
@Slf4j
public class OutboxRelay {

    private static final long SEND_TIMEOUT_SECONDS = 10;

    private final OutboxEventRepository outboxEventRepository;
    private final KafkaTemplate<String, LoanPlacedEvent> kafkaTemplate;
    private final ObjectMapper objectMapper;

    @Scheduled(fixedDelay = 1000)
    public void publishPending() {
        List<OutboxEvent> pending = outboxEventRepository.findTop50BySentAtIsNullOrderByIdAsc();
        for (OutboxEvent row : pending) {
            try {
                LoanPlacedEvent event = objectMapper.readValue(row.getPayload(), LoanPlacedEvent.class);
                kafkaTemplate.send(row.getTopic(), row.getAggregateId(), event)
                        .get(SEND_TIMEOUT_SECONDS, TimeUnit.SECONDS);
                row.setSentAt(Instant.now());
                outboxEventRepository.save(row);
                log.info("LoanPlacedEvent published for loan {}", row.getAggregateId());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                log.warn("Outbox publish interrupted for loan {}", row.getAggregateId(), e);
                break;
            } catch (Exception e) {
                log.warn("Outbox publish failed for loan {}, will retry next run", row.getAggregateId(), e);
                break;
            }
        }
    }
}

//How Kafka's idempotent producer works

//spring.kafka.producer.properties.enable.idempotence=true

//1. When the producer starts, the broker gives it a producer ID (PID).
//2. For each topic partition, the producer numbers every record it sends: 0, 1, 2, and so on. This is the sequence number.
//3. The broker remembers the last sequence number it accepted for each PID and partition.
//4. If the producer retries a record on its own, for example because the acknowledgement was lost in a network blip, the broker sees the same PID and sequence number again. It drops the duplicate and returns a normal acknowledgement.
