package com.flysmart.service.impl;

import com.flysmart.dto.booking.BookingResponse;
import com.flysmart.dto.booking.CreateBookingRequest;
import com.flysmart.dto.booking.PassengerRequest;
import com.flysmart.entity.BookingStatus;
import com.flysmart.entity.Gender;
import com.flysmart.repository.BookingRepository;
import com.flysmart.service.BookingNotificationService;
import com.flysmart.service.FlightWatchService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookingServiceImplTest {

    @Mock
    private BookingTransactionalService transactionalService;

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private BoardingPassPdfService boardingPassPdfService;

    @Mock
    private BookingNotificationService bookingNotificationService;

    @Mock
    private FlightWatchService flightWatchService;

    @InjectMocks
    private BookingServiceImpl bookingService;

    @Test
    void shouldRetryOptimisticLockingConflictAndSucceedOnNextAttempt() {
        CreateBookingRequest request = new CreateBookingRequest(
                1L,
                List.of(new PassengerRequest("Neha Gupta", 27, Gender.FEMALE))
        );
        BookingResponse expected = new BookingResponse(
                10L, "FS9A2B3C", BookingStatus.CONFIRMED, 1,
                new BigDecimal("4500.00"), new BigDecimal("4500.00"),
                LocalDateTime.now(), null, null, List.of()
        );

        when(transactionalService.createBookingAttempt("neha@flysmart.com", request))
                .thenThrow(new ObjectOptimisticLockingFailureException("Flight", 1L))
                .thenReturn(expected);

        BookingResponse actual = bookingService.createBooking("neha@flysmart.com", request);

        assertThat(actual.pnr()).isEqualTo("FS9A2B3C");
        verify(transactionalService, times(2)).createBookingAttempt("neha@flysmart.com", request);
    }

    @Test
    void shouldPropagateOptimisticLockingExceptionAfterMaxRetriesExhausted() {
        CreateBookingRequest request = new CreateBookingRequest(
                1L,
                List.of(new PassengerRequest("Neha Gupta", 27, Gender.FEMALE))
        );

        when(transactionalService.createBookingAttempt("neha@flysmart.com", request))
                .thenThrow(new ObjectOptimisticLockingFailureException("Flight", 1L));

        assertThatThrownBy(() -> bookingService.createBooking("neha@flysmart.com", request))
                .isInstanceOf(ObjectOptimisticLockingFailureException.class);

        verify(transactionalService, times(3)).createBookingAttempt("neha@flysmart.com", request);
    }

    @Test
    void shouldRetryOptimisticLockingConflictOnCancellation() {
        BookingResponse cancelled = new BookingResponse(
                10L, "FS9A2B3C", BookingStatus.CANCELLED, 1,
                new BigDecimal("4500.00"), new BigDecimal("4500.00"),
                LocalDateTime.now().minusDays(1), LocalDateTime.now(), null, List.of()
        );

        when(transactionalService.cancelBookingAttempt("neha@flysmart.com", "FS9A2B3C"))
                .thenThrow(new ObjectOptimisticLockingFailureException("Flight", 1L))
                .thenReturn(cancelled);

        BookingResponse actual = bookingService.cancelBooking("neha@flysmart.com", "FS9A2B3C");

        assertThat(actual.status()).isEqualTo(BookingStatus.CANCELLED);
        verify(transactionalService, times(2)).cancelBookingAttempt("neha@flysmart.com", "FS9A2B3C");
    }
}
