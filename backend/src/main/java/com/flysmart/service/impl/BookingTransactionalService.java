package com.flysmart.service.impl;

import com.flysmart.dto.booking.BookingResponse;
import com.flysmart.dto.booking.CreateBookingRequest;
import com.flysmart.dto.booking.PassengerRequest;
import com.flysmart.entity.Booking;
import com.flysmart.entity.BookingStatus;
import com.flysmart.entity.Flight;
import com.flysmart.entity.FlightStatus;
import com.flysmart.entity.Passenger;
import com.flysmart.entity.Role;
import com.flysmart.entity.User;
import com.flysmart.exception.BadRequestException;
import com.flysmart.exception.ConflictException;
import com.flysmart.exception.InsufficientSeatsException;
import com.flysmart.exception.ResourceNotFoundException;
import com.flysmart.exception.UnauthorizedActionException;
import com.flysmart.repository.BookingRepository;
import com.flysmart.repository.FlightRepository;
import com.flysmart.repository.UserRepository;
import com.flysmart.util.PnrGenerator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

/**
 * Executes single transactional attempts for booking creation and cancellation so optimistic
 * locking conflicts can be retried cleanly in fresh transactions by BookingServiceImpl.
 */
@Service
public class BookingTransactionalService {

    private static final int MAX_PNR_ATTEMPTS = 10;
    private static final char[] SEAT_LETTERS = {'A', 'B', 'C', 'D', 'E', 'F'};

    private final BookingRepository bookingRepository;
    private final FlightRepository flightRepository;
    private final UserRepository userRepository;
    private final PnrGenerator pnrGenerator;

    public BookingTransactionalService(
            BookingRepository bookingRepository,
            FlightRepository flightRepository,
            UserRepository userRepository,
            PnrGenerator pnrGenerator
    ) {
        this.bookingRepository = bookingRepository;
        this.flightRepository = flightRepository;
        this.userRepository = userRepository;
        this.pnrGenerator = pnrGenerator;
    }

    @Transactional
    public BookingResponse createBookingAttempt(String userEmail, CreateBookingRequest request) {
        User user = findUserByEmail(userEmail);
        Flight flight = flightRepository.findById(request.flightId())
                .orElseThrow(() -> new ResourceNotFoundException("Flight not found with id: " + request.flightId()));

        if (flight.getStatus() != FlightStatus.SCHEDULED) {
            throw new BadRequestException("Only scheduled flights can be booked.");
        }
        if (!flight.getDepartureTime().isAfter(LocalDateTime.now())) {
            throw new BadRequestException("Cannot book a flight that has already departed.");
        }

        List<PassengerRequest> passengerRequests = request.passengers();
        int passengerCount = passengerRequests.size();
        if (flight.getAvailableSeats() < passengerCount) {
            throw new InsufficientSeatsException(
                    "Not enough seats available. Requested: " + passengerCount
                            + ", available: " + flight.getAvailableSeats() + "."
            );
        }

        int bookedBefore = flight.getTotalSeats() - flight.getAvailableSeats();
        flight.setAvailableSeats(flight.getAvailableSeats() - passengerCount);
        flightRepository.saveAndFlush(flight);

        BigDecimal pricePerSeat = flight.getPrice();
        BigDecimal totalAmount = pricePerSeat.multiply(BigDecimal.valueOf(passengerCount));
        String pnr = generateUniquePnr();

        Booking booking = new Booking(pnr, user, flight, passengerCount, pricePerSeat, totalAmount);
        for (int i = 0; i < passengerCount; i++) {
            PassengerRequest p = passengerRequests.get(i);
            String seatNumber = formatSeatNumber(bookedBefore + i);
            booking.addPassenger(new Passenger(p.fullName().trim(), p.age(), p.gender(), seatNumber));
        }

        Booking saved = bookingRepository.saveAndFlush(booking);
        return BookingResponse.from(saved);
    }

    @Transactional
    public BookingResponse cancelBookingAttempt(String userEmail, String pnr) {
        User caller = findUserByEmail(userEmail);
        Booking booking = findBookingByPnr(pnr);
        verifyAccess(caller, booking);

        if (booking.getStatus() == BookingStatus.CANCELLED) {
            throw new ConflictException("Booking " + booking.getPnr() + " is already cancelled.");
        }

        Flight flight = booking.getFlight();
        if (!flight.getDepartureTime().isAfter(LocalDateTime.now())) {
            throw new BadRequestException("Cannot cancel a booking after flight departure.");
        }

        booking.setStatus(BookingStatus.CANCELLED);
        booking.setCancelledAt(LocalDateTime.now());

        int restoredSeats = Math.min(
                flight.getTotalSeats(),
                flight.getAvailableSeats() + booking.getPassengerCount()
        );
        flight.setAvailableSeats(restoredSeats);

        flightRepository.saveAndFlush(flight);
        Booking saved = bookingRepository.saveAndFlush(booking);
        return BookingResponse.from(saved);
    }

    public User findUserByEmail(String email) {
        return userRepository.findByEmailIgnoreCase(email.trim().toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
    }

    public Booking findBookingByPnr(String pnr) {
        if (pnr == null || pnr.isBlank()) {
            throw new BadRequestException("PNR reference is required.");
        }
        return bookingRepository.findByPnrIgnoreCase(pnr.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found for PNR: " + pnr.trim()));
    }

    public void verifyAccess(User caller, Booking booking) {
        boolean isOwner = booking.getUser().getId().equals(caller.getId());
        boolean isAdmin = caller.getRole() == Role.ADMIN;
        if (!isOwner && !isAdmin) {
            throw new UnauthorizedActionException("You do not have permission to access this booking.");
        }
    }

    private String generateUniquePnr() {
        for (int attempt = 0; attempt < MAX_PNR_ATTEMPTS; attempt++) {
            String candidate = pnrGenerator.generate();
            if (!bookingRepository.existsByPnrIgnoreCase(candidate)) {
                return candidate;
            }
        }
        throw new ConflictException("Unable to generate a unique PNR reference. Please try again.");
    }

    private String formatSeatNumber(int seatIndex) {
        int row = (seatIndex / SEAT_LETTERS.length) + 1;
        char letter = SEAT_LETTERS[seatIndex % SEAT_LETTERS.length];
        return row + String.valueOf(letter);
    }
}
