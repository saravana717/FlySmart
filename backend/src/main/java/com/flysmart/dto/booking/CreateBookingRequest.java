package com.flysmart.dto.booking;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Request payload for booking one or more seats on a scheduled flight.
 */
public record CreateBookingRequest(
        @NotNull(message = "Flight ID is required.")
        Long flightId,

        @NotEmpty(message = "At least one passenger is required.")
        @Size(min = 1, max = 9, message = "You can book between 1 and 9 passengers per transaction.")
        @Valid
        List<PassengerRequest> passengers
) {
}
