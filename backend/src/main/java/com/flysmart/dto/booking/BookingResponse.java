package com.flysmart.dto.booking;

import com.flysmart.dto.flight.FlightResponse;
import com.flysmart.entity.Booking;
import com.flysmart.entity.BookingStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Full booking ticket summary including PNR, preserved seat price, flight snapshot, and passengers.
 */
public record BookingResponse(
        Long id,
        String pnr,
        BookingStatus status,
        int passengerCount,
        BigDecimal pricePerSeat,
        BigDecimal totalAmount,
        LocalDateTime bookedAt,
        LocalDateTime cancelledAt,
        FlightResponse flight,
        List<PassengerResponse> passengers
) {
    public static BookingResponse from(Booking booking) {
        return new BookingResponse(
                booking.getId(),
                booking.getPnr(),
                booking.getStatus(),
                booking.getPassengerCount(),
                booking.getPricePerSeat(),
                booking.getTotalAmount(),
                booking.getBookedAt(),
                booking.getCancelledAt(),
                FlightResponse.from(booking.getFlight()),
                booking.getPassengers().stream()
                        .map(PassengerResponse::from)
                        .toList()
        );
    }
}
