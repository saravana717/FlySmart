package com.flysmart.dto.flight;

import com.flysmart.entity.FlightStatus;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Admin request payload for creating or updating a scheduled flight.
 */
public record FlightRequest(
        @NotBlank(message = "Flight number is required.")
        @Size(max = 20, message = "Flight number must not exceed 20 characters.")
        String flightNumber,

        @NotBlank(message = "Airline name is required.")
        @Size(max = 80, message = "Airline name must not exceed 80 characters.")
        String airlineName,

        @NotBlank(message = "Source airport code is required.")
        @Size(min = 3, max = 5, message = "Source airport code must be 3 to 5 characters.")
        String sourceCode,

        @NotBlank(message = "Source city is required.")
        @Size(max = 80, message = "Source city must not exceed 80 characters.")
        String sourceCity,

        @NotBlank(message = "Destination airport code is required.")
        @Size(min = 3, max = 5, message = "Destination airport code must be 3 to 5 characters.")
        String destinationCode,

        @NotBlank(message = "Destination city is required.")
        @Size(max = 80, message = "Destination city must not exceed 80 characters.")
        String destinationCity,

        @NotNull(message = "Departure time is required.")
        LocalDateTime departureTime,

        @NotNull(message = "Arrival time is required.")
        LocalDateTime arrivalTime,

        @Min(value = 1, message = "Total seats must be at least 1.")
        @Max(value = 900, message = "Total seats must not exceed 900.")
        int totalSeats,

        @NotNull(message = "Ticket price is required.")
        @DecimalMin(value = "0.01", message = "Ticket price must be greater than zero.")
        @Digits(integer = 8, fraction = 2, message = "Ticket price must have at most 8 integer digits and 2 decimals.")
        BigDecimal price,

        FlightStatus status
) {
}
