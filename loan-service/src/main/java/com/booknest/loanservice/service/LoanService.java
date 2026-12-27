package com.booknest.loanservice.service;

import com.booknest.loanservice.client.AvailabilityClient;
import com.booknest.loanservice.dto.LoanLineItemsDto;
import com.booknest.loanservice.dto.LoanRequestDto;
import com.booknest.loanservice.dto.LoanResponseDto;
import com.booknest.loanservice.event.LoanItem;
import com.booknest.loanservice.event.LoanPlacedEvent;
import com.booknest.loanservice.model.Loan;
import com.booknest.loanservice.model.LoanLineItems;
import com.booknest.loanservice.model.OutboxEvent;
import com.booknest.loanservice.repository.LoanRepository;
import com.booknest.loanservice.repository.OutboxEventRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class LoanService {

    private static final String NOTIFICATION_TOPIC = "notificationTopic";

    private final LoanRepository loanRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final AvailabilityClient availabilityClient;
    private final TransactionTemplate transactionTemplate;
    private final ObjectMapper objectMapper;

    public Optional<String> placeLoan(LoanRequestDto request) {
        if (!availabilityClient.allAvailable(request.getLoanLineItemsList())) {
            return Optional.empty();
        }

        String loanNumber = transactionTemplate.execute(status -> saveLoanWithOutbox(request));
        return Optional.ofNullable(loanNumber);
    }

    private String saveLoanWithOutbox(LoanRequestDto request) {
        Loan loan = new Loan();
        loan.setLoanNumber(UUID.randomUUID().toString());
        loan.setMemberId(request.getMemberId());
        loan.setLoanLineItemsList(
                request.getLoanLineItemsList().stream()
                        .map(this::mapToEntity)
                        .toList());
        loanRepository.save(loan);

        List<LoanItem> eventItems = loan.getLoanLineItemsList().stream()
                .map(li -> new LoanItem(li.getIsbn(), li.getQuantity()))
                .toList();
        LoanPlacedEvent event = new LoanPlacedEvent(loan.getLoanNumber(), loan.getMemberId(), eventItems);

        OutboxEvent outbox = new OutboxEvent();
        outbox.setAggregateId(loan.getLoanNumber());
        outbox.setTopic(NOTIFICATION_TOPIC);
        outbox.setPayload(toJson(event));
        outbox.setCreatedAt(Instant.now());
        outboxEventRepository.save(outbox);

        log.info("Loan {} placed for member {} (outbox event queued)", loan.getLoanNumber(), loan.getMemberId());
        return loan.getLoanNumber();
    }

    private String toJson(LoanPlacedEvent event) {
        try {
            return objectMapper.writeValueAsString(event);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize LoanPlacedEvent", e);
        }
    }

    @Transactional(readOnly = true)
    public List<LoanResponseDto> getAllLoans() {
        return loanRepository.findAll().stream()
                .map(this::mapToResponse)
                .toList();
    }

    private LoanLineItems mapToEntity(LoanLineItemsDto dto) {
        LoanLineItems item = new LoanLineItems();
        item.setIsbn(dto.getIsbn());
        item.setQuantity(dto.getQuantity());
        return item;
    }

    private LoanResponseDto mapToResponse(Loan loan) {
        return LoanResponseDto.builder()
                .loanId(loan.getLoanId())
                .loanNumber(loan.getLoanNumber())
                .memberId(loan.getMemberId())
                .loanLineItemsList(
                        loan.getLoanLineItemsList().stream()
                                .map(this::mapToLineItemDto)
                                .toList())
                .build();
    }

    private LoanLineItemsDto mapToLineItemDto(LoanLineItems item) {
        return new LoanLineItemsDto(item.getId(), item.getIsbn(), item.getQuantity());
    }
}
