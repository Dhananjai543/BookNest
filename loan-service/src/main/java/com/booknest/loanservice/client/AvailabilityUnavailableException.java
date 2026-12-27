package com.booknest.loanservice.client;

public class AvailabilityUnavailableException extends RuntimeException {

    public AvailabilityUnavailableException(Throwable cause) {
        super("Availability service is unavailable", cause);
    }
}
