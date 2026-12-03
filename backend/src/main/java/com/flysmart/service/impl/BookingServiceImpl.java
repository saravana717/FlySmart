package com.flysmart.service.impl;

import com.flysmart.dto.booking.BookingResponse;
import com.flysmart.dto.booking.CreateBookingRequest;
import com.flysmart.entity.Booking;
import com.flysmart.entity.BookingStatus;
import com.flysmart.entity.User;
import com.flysmart.exception.BadRequestException;
import com.flysmart.repository.BookingRepository;
import com.flysmart.service.BookingNotificationService;
import com.flysmart.service.BookingService;
import com.flysmart.service.FlightWatchService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.function.Supplier;

/**
 * Coordinates ticket bookings, history queries, boarding passes, and cancellations with bounded retries.
 */
@Service
public class BookingServiceImpl implements BookingService {

    private static final Logger log = LoggerFactory.getLogger(BookingServiceImpl.class);
    private static final int MAX_OPTIMISTIC_LOCK_ATTEMPTS = 3;

    private final BookingTransactionalService transactionalService;
    private final BookingRepository bookingRepository;
    private final BoardingPassPdfService boardingPassPdfService;
    private final BookingNotificationService bookingNotificationService;
    private final FlightWatchService flightWatchService;

    public BookingServiceImpl(
            BookingTransactionalService transactionalService,
            BookingRepository bookingRepository,
            BoardingPassPdfService boardingPassPdfService,
            BookingNotificationService bookingNotificationService,
            FlightWatchService flightWatchService
    ) {
        this.transactionalService = transactionalService;
        this.bookingRepository = bookingRepository;
        this.boardingPassPdfService = boardingPassPdfService;
        this.bookingNotificationService = bookingNotificationService;
        this.flightWatchService = flightWatchService;
    }

    @Override
    public BookingResponse createBooking(String userEmail, CreateBookingRequest request) {
        BookingResponse response = executeWithOptimisticLockRetry(
                () -> transactionalService.createBookingAttempt(userEmail, request)
        );
        dispatchSafely(() -> bookingNotificationService.sendBookingConfirmedNotifications(response.id()),
                response.pnr());
        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public List<BookingResponse> getMyBookings(String userEmail) {
        User user = transactionalService.findUserByEmail(userEmail);
        return bookingRepository.findByUserIdOrderByBookedAtDesc(user.getId()).stream()
                .map(BookingResponse::from)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public BookingResponse getBookingByPnr(String userEmail, String pnr) {
        User caller = transactionalService.findUserByEmail(userEmail);
        Booking booking = transactionalService.findBookingByPnr(pnr);
        transactionalService.verifyAccess(caller, booking);
        return BookingResponse.from(booking);
    }

    @Override
    public BookingResponse cancelBooking(String userEmail, String pnr) {
        BookingResponse response = executeWithOptimisticLockRetry(
                () -> transactionalService.cancelBookingAttempt(userEmail, pnr)
        );
        dispatchSafely(() -> bookingNotificationService.sendBookingCancelledNotifications(response.id()),
                response.pnr());
        if (response.flight() != null && response.flight().id() != null) {
            dispatchSafely(() -> flightWatchService.evaluateWaitlistOnSeatsRestored(response.flight().id()),
                    response.pnr());
        }
        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] generateBoardingPassPdf(String userEmail, String pnr) {
        User caller = transactionalService.findUserByEmail(userEmail);
        Booking booking = transactionalService.findBookingByPnr(pnr);
        transactionalService.verifyAccess(caller, booking);

        if (booking.getStatus() != BookingStatus.CONFIRMED) {
            throw new BadRequestException("Boarding pass is only available for confirmed bookings.");
        }
        return boardingPassPdfService.generate(booking);
    }

    private void dispatchSafely(Runnable action, String pnr) {
        try {
            action.run();
        } catch (Exception ex) {
            log.warn("Notification dispatch failed for PNR {}: {}", pnr, ex.getMessage());
        }
    }

    private BookingResponse executeWithOptimisticLockRetry(Supplier<BookingResponse> action) {
        int attempt = 0;
        while (true) {
            attempt++;
            try {
                return action.get();
            } catch (ObjectOptimisticLockingFailureException ex) {
                if (attempt >= MAX_OPTIMISTIC_LOCK_ATTEMPTS) {
                    throw ex;
                }
            }
        }
    }
}
