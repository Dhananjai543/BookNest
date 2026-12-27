package com.booknest.loanservice.controller;

import com.booknest.loanservice.client.AvailabilityUnavailableException;
import com.booknest.loanservice.dto.LoanRequestDto;
import com.booknest.loanservice.dto.LoanResponseDto;
import com.booknest.loanservice.service.LoanService;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/loan")
@RequiredArgsConstructor
@Slf4j
public class LoanController {

    private final LoanService loanService;

    @PostMapping
    public ResponseEntity<String> placeLoan(@RequestBody LoanRequestDto request) {
        return loanService.placeLoan(request)
                .map(loanNumber -> ResponseEntity.status(HttpStatus.CREATED).body("Loan placed successfully: " + loanNumber))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Book not available!"));
    }

    @ExceptionHandler({AvailabilityUnavailableException.class, CallNotPermittedException.class})
    public ResponseEntity<String> handleAvailabilityUnavailable(Exception e) {
        log.error("Availability service unavailable: {}", e.toString(), e);
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body("Oops! Availability service is unavailable, please try again later.");
    }

    @GetMapping("/getLoans")
    @ResponseStatus(HttpStatus.OK)
    public List<LoanResponseDto> getAllLoans() {
        return loanService.getAllLoans();
    }
}
