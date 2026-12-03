package com.flysmart.service.impl;

import com.flysmart.dto.flight.FlightRequest;
import com.flysmart.dto.flight.FlightResponse;
import com.flysmart.entity.BookingStatus;
import com.flysmart.entity.Flight;
import com.flysmart.entity.FlightStatus;
import com.flysmart.exception.BadRequestException;
import com.flysmart.exception.ConflictException;
import com.flysmart.repository.BookingRepository;
import com.flysmart.repository.FlightRepository;
import com.flysmart.service.FlightWatchService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FlightServiceImplTest {

    @Mock
    private FlightRepository flightRepository;

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private FlightWatchService flightWatchService;

    @InjectMocks
    private FlightServiceImpl flightService;

    @Test
    void shouldCreateFlightWithNormalizedCodesAndScheduledStatus() {
        LocalDateTime dep = LocalDateTime.of(2027, 4, 1, 9, 0);
        FlightRequest request = new FlightRequest(
                " fs101 ",
                "FlySmart Airways",
                "del",
                "New Delhi",
                "bom",
                "Mumbai",
                dep,
                dep.plusHours(2),
                180,
                new BigDecimal("4500.00"),
                null
        );

        when(flightRepository.existsByFlightNumberIgnoreCaseAndDepartureTime("FS101", dep)).thenReturn(false);
        when(flightRepository.save(any(Flight.class))).thenAnswer(inv -> inv.getArgument(0));

        FlightResponse response = flightService.createFlight(request);

        assertThat(response.flightNumber()).isEqualTo("FS101");
        assertThat(response.sourceCode()).isEqualTo("DEL");
        assertThat(response.destinationCode()).isEqualTo("BOM");
        assertThat(response.availableSeats()).isEqualTo(180);
        assertThat(response.durationMinutes()).isEqualTo(120);
        assertThat(response.status()).isEqualTo(FlightStatus.SCHEDULED);
    }

    @Test
    void shouldRejectCreateWhenSameRouteOrInvalidTimesOrDuplicate() {
        LocalDateTime dep = LocalDateTime.of(2027, 4, 1, 9, 0);

        FlightRequest sameRoute = new FlightRequest(
                "FS101", "FlySmart Airways", "DEL", "Delhi", "del", "Delhi",
                dep, dep.plusHours(2), 100, new BigDecimal("3000.00"), null
        );
        assertThatThrownBy(() -> flightService.createFlight(sameRoute))
                .isInstanceOf(BadRequestException.class);

        FlightRequest badTiming = new FlightRequest(
                "FS101", "FlySmart Airways", "DEL", "Delhi", "BOM", "Mumbai",
                dep, dep, 100, new BigDecimal("3000.00"), null
        );
        assertThatThrownBy(() -> flightService.createFlight(badTiming))
                .isInstanceOf(BadRequestException.class);

        FlightRequest duplicate = new FlightRequest(
                "FS101", "FlySmart Airways", "DEL", "Delhi", "BOM", "Mumbai",
                dep, dep.plusHours(2), 100, new BigDecimal("3000.00"), null
        );
        when(flightRepository.existsByFlightNumberIgnoreCaseAndDepartureTime("FS101", dep)).thenReturn(true);
        assertThatThrownBy(() -> flightService.createFlight(duplicate))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void shouldRecalculateAvailableSeatsOnUpdateAndRejectReducingBelowBookedSeats() {
        LocalDateTime dep = LocalDateTime.of(2027, 4, 2, 11, 0);
        Flight existing = new Flight(
                "FS202", "FlySmart Airways", "BLR", "Bengaluru", "DEL", "New Delhi",
                dep, dep.plusMinutes(165), 100, new BigDecimal("5200.00")
        );
        existing.setAvailableSeats(80); // 20 already booked

        when(flightRepository.findById(1L)).thenReturn(Optional.of(existing));

        FlightRequest tooSmall = new FlightRequest(
                "FS202", "FlySmart Airways", "BLR", "Bengaluru", "DEL", "New Delhi",
                dep, dep.plusMinutes(165), 15, new BigDecimal("5200.00"), FlightStatus.SCHEDULED
        );
        assertThatThrownBy(() -> flightService.updateFlight(1L, tooSmall))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("20");

        when(flightRepository.saveAndFlush(any(Flight.class))).thenAnswer(inv -> inv.getArgument(0));
        FlightRequest validIncrease = new FlightRequest(
                "FS202", "FlySmart Airways", "BLR", "Bengaluru", "DEL", "New Delhi",
                dep, dep.plusMinutes(165), 120, new BigDecimal("5500.00"), FlightStatus.SCHEDULED
        );
        FlightResponse updated = flightService.updateFlight(1L, validIncrease);

        assertThat(updated.totalSeats()).isEqualTo(120);
        assertThat(updated.availableSeats()).isEqualTo(100);
        assertThat(updated.price()).isEqualByComparingTo("5500.00");
    }

    @Test
    void shouldSafelyBlockDeleteWhenConfirmedOrHistoricalBookingsExist() {
        LocalDateTime dep = LocalDateTime.of(2027, 4, 3, 8, 0);
        Flight flight = new Flight(
                "FS303", "FlySmart Airways", "MAA", "Chennai", "HYD", "Hyderabad",
                dep, dep.plusHours(1), 60, new BigDecimal("2900.00")
        );
        when(flightRepository.findById(10L)).thenReturn(Optional.of(flight));

        when(bookingRepository.existsByFlightIdAndStatus(10L, BookingStatus.CONFIRMED)).thenReturn(true);
        assertThatThrownBy(() -> flightService.deleteFlight(10L))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("active confirmed bookings");

        when(bookingRepository.existsByFlightIdAndStatus(10L, BookingStatus.CONFIRMED)).thenReturn(false);
        when(bookingRepository.existsByFlightId(10L)).thenReturn(true);
        assertThatThrownBy(() -> flightService.deleteFlight(10L))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("booking history");

        verify(flightRepository, never()).delete(any());

        when(bookingRepository.existsByFlightId(10L)).thenReturn(false);
        flightService.deleteFlight(10L);
        verify(flightRepository).delete(flight);
    }

    @Test
    void shouldRejectInvalidSearchSortAndPaginationParameters() {
        LocalDate date = LocalDate.of(2027, 4, 5);

        assertThatThrownBy(() -> flightService.searchFlights("DEL", "BOM", date, 1, 0, 10, "unknownField", "asc"))
                .isInstanceOf(BadRequestException.class);

        assertThatThrownBy(() -> flightService.searchFlights("DEL", "BOM", date, 1, 0, 10, "price", "sideways"))
                .isInstanceOf(BadRequestException.class);

        assertThatThrownBy(() -> flightService.searchFlights("DEL", "BOM", date, 0, 0, 10, "price", "asc"))
                .isInstanceOf(BadRequestException.class);
    }
}
