package com.flysmart.repository;

import com.flysmart.entity.BookingNotification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BookingNotificationRepository extends JpaRepository<BookingNotification, Long> {

    List<BookingNotification> findByBookingIdOrderByCreatedAtDesc(Long bookingId);
}
