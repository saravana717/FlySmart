package com.flysmart.dto.admin;

import java.math.BigDecimal;

/**
 * Aggregated route performance summary for admin analytics.
 */
public record RoutePerformanceResponse(
        String sourceCode,
        String destinationCode,
        long bookingCount,
        BigDecimal revenue
) {
}
