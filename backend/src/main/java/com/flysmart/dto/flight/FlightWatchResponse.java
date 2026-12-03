package com.flysmart.dto.flight;

import com.flysmart.entity.FlightWatch;
import com.flysmart.entity.FlightWatchStatus;
import com.flysmart.entity.WatchType;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Flight watch / waitlist entry returned to the authenticated traveler.
 */
public record FlightWatchResponse(
        Long id,
        WatchType watchType,
        FlightWatchStatus status,
        BigDecimal baselinePrice,
        BigDecimal targetPrice,
        int requiredSeats,
        String alertMessage,
        String actionUrl,
        Instant triggeredAt,
        Instant createdAt,
        FlightResponse flight
) {
    public static FlightWatchResponse from(FlightWatch watch) {
        return new FlightWatchResponse(
                watch.getId(),
                watch.getWatchType(),
                watch.getStatus(),
                watch.getBaselinePrice(),
                watch.getTargetPrice(),
                watch.getRequiredSeats(),
                watch.getAlertMessage(),
                watch.getActionUrl(),
                watch.getTriggeredAt(),
                watch.getCreatedAt(),
                FlightResponse.from(watch.getFlight())
        );
    }
}
