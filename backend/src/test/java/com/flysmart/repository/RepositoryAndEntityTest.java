package com.flysmart.repository;

import com.flysmart.entity.Booking;
import com.flysmart.entity.BookingStatus;
import com.flysmart.entity.Flight;
import com.flysmart.entity.FlightStatus;
import com.flysmart.entity.Gender;
import com.flysmart.entity.Passenger;
import com.flysmart.entity.Role;
import com.flysmart.entity.User;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@ActiveProfiles("test")
class RepositoryAndEntityTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private FlightRepository flightRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void shouldSearchAvailableFlightsWithPaginationAndSorting() {
        LocalDate targetDate = LocalDate.of(2027, 1, 15);
        LocalDateTime dayStart = targetDate.atStartOfDay();
        LocalDateTime dayEnd = targetDate.plusDays(1).atStartOfDay();

        flightRepository.save(createFlight("FS101", "DEL", "BOM", targetDate.atTime(9, 0), 100, new BigDecimal("5400.00")));
        flightRepository.save(createFlight("FS102", "DEL", "BOM", targetDate.atTime(14, 0), 50, new BigDecimal("4200.00")));
        flightRepository.save(createFlight("FS103", "DEL", "BOM", targetDate.atTime(20, 0), 20, new BigDecimal("6100.00")));

        Flight cancelledFlight = createFlight("FS104", "DEL", "BOM", targetDate.atTime(16, 0), 30, new BigDecimal("3500.00"));
        cancelledFlight.setStatus(FlightStatus.CANCELLED);
        flightRepository.save(cancelledFlight);

        Flight fullFlight = createFlight("FS105", "DEL", "BOM", targetDate.atTime(18, 0), 1, new BigDecimal("3900.00"));
        flightRepository.save(fullFlight);

        Page<Flight> page = flightRepository.searchAvailableFlights(
                "del",
                "bom",
                dayStart,
                dayEnd,
                2,
                FlightStatus.SCHEDULED,
                PageRequest.of(0, 2, Sort.by("price").ascending())
        );

        assertThat(page.getTotalElements()).isEqualTo(3);
        assertThat(page.getTotalPages()).isEqualTo(2);
        assertThat(page.getContent()).hasSize(2);
        assertThat(page.getContent().get(0).getFlightNumber()).isEqualTo("FS102");
        assertThat(page.getContent().get(1).getFlightNumber()).isEqualTo("FS101");
    }

    @Test
    void shouldPersistBookingWithPricePerSeatAndPassengers() {
        User user = userRepository.save(new User(
                "Aarav Sharma",
                "aarav@flysmart.com",
                "$2a$10$hashedpasswordplaceholder",
                "9876543210",
                Role.USER
        ));

        Flight flight = flightRepository.save(createFlight(
                "FS201",
                "BLR",
                "DEL",
                LocalDateTime.of(2027, 2, 10, 10, 30),
                120,
                new BigDecimal("4999.00")
        ));

        Booking booking = new Booking(
                "FS8K4M2P",
                user,
                flight,
                2,
                flight.getPrice(),
                flight.getPrice().multiply(BigDecimal.valueOf(2))
        );
        booking.addPassenger(new Passenger("Aarav Sharma", 28, Gender.MALE, "12A"));
        booking.addPassenger(new Passenger("Meera Sharma", 26, Gender.FEMALE, "12B"));

        bookingRepository.saveAndFlush(booking);
        entityManager.clear();

        Booking loaded = bookingRepository.findByPnrIgnoreCase("fs8k4m2p").orElseThrow();
        assertThat(loaded.getPricePerSeat()).isEqualByComparingTo("4999.00");
        assertThat(loaded.getTotalAmount()).isEqualByComparingTo("9998.00");
        assertThat(loaded.getPassengers()).hasSize(2);
        assertThat(bookingRepository.existsByFlightId(flight.getId())).isTrue();
        assertThat(bookingRepository.existsByFlightIdAndStatus(flight.getId(), BookingStatus.CONFIRMED)).isTrue();
    }

    @Test
    void shouldDetectOptimisticLockingConflictOnConcurrentSeatUpdate() {
        Flight saved = flightRepository.saveAndFlush(createFlight(
                "FS301",
                "MAA",
                "HYD",
                LocalDateTime.of(2027, 3, 5, 7, 15),
                10,
                new BigDecimal("3200.00")
        ));

        entityManager.detach(saved);
        Flight staleCopy = saved;

        Flight freshCopy = flightRepository.findById(saved.getId()).orElseThrow();
        freshCopy.setAvailableSeats(8);
        flightRepository.saveAndFlush(freshCopy);
        entityManager.clear();

        staleCopy.setAvailableSeats(7);
        assertThatThrownBy(() -> flightRepository.saveAndFlush(staleCopy))
                .isInstanceOf(ObjectOptimisticLockingFailureException.class);
    }

    private Flight createFlight(
            String flightNumber,
            String sourceCode,
            String destinationCode,
            LocalDateTime departureTime,
            int seats,
            BigDecimal price
    ) {
        return new Flight(
                flightNumber,
                "FlySmart Airways",
                sourceCode,
                sourceCode + " City",
                destinationCode,
                destinationCode + " City",
                departureTime,
                departureTime.plusHours(2),
                seats,
                price
        );
    }
}
