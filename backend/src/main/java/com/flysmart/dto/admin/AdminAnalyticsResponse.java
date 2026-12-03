package com.flysmart.dto.admin;

import java.math.BigDecimal;
import java.util.List;

/**
 * Aggregated flight, booking, revenue, and occupancy metrics for the Admin Dashboard.
 */
public record AdminAnalyticsResponse(
        long totalFlights,
        long scheduledFlights,
        long cancelledFlights,
        long totalBookings,
        long confirmedBookings,
        long cancelledBookings,
        BigDecimal totalConfirmedRevenue,
        long totalSeatCapacity,
        long bookedSeats,
        double occupancyRatePercent,
        List<RoutePerformanceResponse> topRoutes
) {
}
