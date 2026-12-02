package com.flysmart.dto.flight;

import com.flysmart.entity.Flight;
import com.flysmart.entity.FlightStatus;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;

/**
 * Flight details returned by public search and admin management APIs.
 */
public record FlightResponse(
        Long id,
        String flightNumber,
        String airlineName,
        String sourceCode,
        String sourceCity,
        String destinationCode,
        String destinationCity,
        LocalDateTime departureTime,
        LocalDateTime arrivalTime,
        long durationMinutes,
        int totalSeats,
        int availableSeats,
        BigDecimal price,
        FlightStatus status,
        Instant createdAt,
        Instant updatedAt
) {
    public static FlightResponse from(Flight flight) {
        long duration = Duration.between(flight.getDepartureTime(), flight.getArrivalTime()).toMinutes();
        return new FlightResponse(
                flight.getId(),
                flight.getFlightNumber(),
                flight.getAirlineName(),
                flight.getSourceCode(),
                flight.getSourceCity(),
                flight.getDestinationCode(),
                flight.getDestinationCity(),
                flight.getDepartureTime(),
                flight.getArrivalTime(),
                duration,
                flight.getTotalSeats(),
                flight.getAvailableSeats(),
                flight.getPrice(),
                flight.getStatus(),
                flight.getCreatedAt(),
                flight.getUpdatedAt()
        );
    }
}
