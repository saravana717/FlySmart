package com.flysmart.dto.flight;

import com.flysmart.entity.WatchType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/**
 * Request payload to subscribe to a fare-drop alert or sold-out flight waitlist.
 */
public record CreateFlightWatchRequest(
        @NotNull(message = "Flight ID is required.")
        Long flightId,

        @NotNull(message = "Watch type is required.")
        WatchType watchType,

        @DecimalMin(value = "1.00", message = "Target price must be at least 1.00.")
        BigDecimal targetPrice,

        @Min(value = 1, message = "Required seats must be at least 1.")
        @Max(value = 9, message = "Required seats cannot exceed 9.")
        Integer requiredSeats
) {
}
