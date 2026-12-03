package com.flysmart.dto.flight;

import java.math.BigDecimal;

/**
 * Aggregated schedule and fare statistics across upcoming scheduled flights.
 */
public record FlightSummaryResponse(
        long totalScheduledFlights,
        long uniqueRoutes,
        long totalAvailableSeats,
        BigDecimal minPrice,
        BigDecimal maxPrice,
        BigDecimal averagePrice
) {
}
