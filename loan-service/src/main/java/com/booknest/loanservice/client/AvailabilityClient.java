package com.booknest.loanservice.client;

import com.booknest.loanservice.dto.AvailabilityResponseDto;
import com.booknest.loanservice.dto.LoanLineItemsDto;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class AvailabilityClient {

    private static final Duration TIMEOUT = Duration.ofSeconds(3);

    private final WebClient.Builder webClientBuilder;

    @Retry(name = "availability", fallbackMethod = "availabilityDown")
    @CircuitBreaker(name = "availability")
    public boolean allAvailable(List<LoanLineItemsDto> items) {
        AvailabilityResponseDto[] responses = webClientBuilder.build().post()
                .uri("http://availability-service/api/availability")
                .bodyValue(items)
                .retrieve()
                .bodyToMono(AvailabilityResponseDto[].class)
                .timeout(TIMEOUT)
                .block();

        return responses != null && responses.length > 0
                && Arrays.stream(responses).allMatch(AvailabilityResponseDto::isAvailable);
    }

    @SuppressWarnings("unused")
    private boolean availabilityDown(List<LoanLineItemsDto> items, Throwable t) {
        log.error("Availability check failed after retries: {}", t.toString(), t);
        throw new AvailabilityUnavailableException(t);
    }
}
