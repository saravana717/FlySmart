package com.flysmart.service;

import com.flysmart.dto.booking.BookingResponse;
import com.flysmart.dto.booking.CreateBookingRequest;

import java.util.List;

/**
 * Ticket booking, PNR lookup, booking history, and cancellation operations.
 */
public interface BookingService {

    BookingResponse createBooking(String userEmail, CreateBookingRequest request);

    List<BookingResponse> getMyBookings(String userEmail);

    BookingResponse getBookingByPnr(String userEmail, String pnr);

    BookingResponse cancelBooking(String userEmail, String pnr);

    byte[] generateBoardingPassPdf(String userEmail, String pnr);
}
