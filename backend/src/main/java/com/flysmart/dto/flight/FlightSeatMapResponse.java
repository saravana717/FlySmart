package com.flysmart.dto.flight;

import java.util.List;

/**
 * Seat map metadata and occupied seat codes for a flight.
 */
public record FlightSeatMapResponse(
        Long flightId,
        String flightNumber,
        int totalSeats,
        int availableSeats,
        int seatsPerRow,
        List<String> occupiedSeats
) {
}
