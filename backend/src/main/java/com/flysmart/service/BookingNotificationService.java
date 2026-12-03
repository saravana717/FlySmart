package com.flysmart.service;

import com.flysmart.dto.booking.BookingNotificationResponse;

import java.util.List;

public interface BookingNotificationService {

    void sendBookingConfirmedNotifications(Long bookingId);

    void sendBookingCancelledNotifications(Long bookingId);

    List<BookingNotificationResponse> getNotificationsForBooking(String userEmail, String pnr);

    List<BookingNotificationResponse> resendNotifications(String userEmail, String pnr);
}
