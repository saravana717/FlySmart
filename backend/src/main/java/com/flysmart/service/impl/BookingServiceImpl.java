package com.flysmart.service.impl;

import com.flysmart.dto.booking.BookingResponse;
import com.flysmart.dto.booking.CreateBookingRequest;
import com.flysmart.entity.Booking;
import com.flysmart.entity.BookingStatus;
import com.flysmart.entity.User;
import com.flysmart.exception.BadRequestException;
import com.flysmart.repository.BookingRepository;
import com.flysmart.service.BookingService;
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

    private static final int MAX_OPTIMISTIC_LOCK_ATTEMPTS = 3;

    private final BookingTransactionalService transactionalService;
    private final BookingRepository bookingRepository;
    private final BoardingPassPdfService boardingPassPdfService;

    public BookingServiceImpl(
            BookingTransactionalService transactionalService,
            BookingRepository bookingRepository,
            BoardingPassPdfService boardingPassPdfService
    ) {
        this.transactionalService = transactionalService;
        this.bookingRepository = bookingRepository;
        this.boardingPassPdfService = boardingPassPdfService;
    }

    @Override
    public BookingResponse createBooking(String userEmail, CreateBookingRequest request) {
        return executeWithOptimisticLockRetry(
                () -> transactionalService.createBookingAttempt(userEmail, request)
        );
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
        return executeWithOptimisticLockRetry(
                () -> transactionalService.cancelBookingAttempt(userEmail, pnr)
        );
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
