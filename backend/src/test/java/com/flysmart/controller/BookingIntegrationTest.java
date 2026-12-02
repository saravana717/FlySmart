package com.flysmart.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.flysmart.dto.auth.LoginRequest;
import com.flysmart.dto.booking.BookingResponse;
import com.flysmart.dto.booking.CreateBookingRequest;
import com.flysmart.dto.booking.PassengerRequest;
import com.flysmart.dto.flight.FlightRequest;
import com.flysmart.entity.Flight;
import com.flysmart.entity.FlightStatus;
import com.flysmart.entity.Gender;
import com.flysmart.entity.Role;
import com.flysmart.entity.User;
import com.flysmart.exception.InsufficientSeatsException;
import com.flysmart.repository.BookingRepository;
import com.flysmart.repository.FlightRepository;
import com.flysmart.repository.UserRepository;
import com.flysmart.service.BookingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BookingIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private BookingService bookingService;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private FlightRepository flightRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private User travelerOne;
    private User travelerTwo;
    private String travelerOneToken;
    private String travelerTwoToken;
    private String adminToken;

    @BeforeEach
    void setUp() throws Exception {
        bookingRepository.deleteAll();
        flightRepository.deleteAll();
        userRepository.deleteAll();

        travelerOne = userRepository.save(new User(
                "Arjun Rao", "arjun@flysmart.com", passwordEncoder.encode("UserPass123"), "9876543210", Role.USER
        ));
        travelerTwo = userRepository.save(new User(
                "Priya Nair", "priya@flysmart.com", passwordEncoder.encode("UserPass123"), "9876543211", Role.USER
        ));
        userRepository.save(new User(
                "Admin User", "admin@flysmart.com", passwordEncoder.encode("AdminPass123"), null, Role.ADMIN
        ));

        travelerOneToken = loginAndGetToken("arjun@flysmart.com", "UserPass123");
        travelerTwoToken = loginAndGetToken("priya@flysmart.com", "UserPass123");
        adminToken = loginAndGetToken("admin@flysmart.com", "AdminPass123");
    }

    @Test
    void shouldCreateBookingGeneratePnrPreservePricePerSeatAndSupportHistory() throws Exception {
        LocalDateTime dep = LocalDateTime.of(2027, 8, 15, 10, 0);
        Flight flight = flightRepository.save(new Flight(
                "FS801", "FlySmart Airways", "DEL", "New Delhi", "BOM", "Mumbai",
                dep, dep.plusHours(2), 50, new BigDecimal("4500.00")
        ));

        CreateBookingRequest request = new CreateBookingRequest(
                flight.getId(),
                List.of(
                        new PassengerRequest("Arjun Rao", 29, Gender.MALE),
                        new PassengerRequest("Kavya Rao", 27, Gender.FEMALE)
                )
        );

        MvcResult createResult = mockMvc.perform(post("/api/v1/bookings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + travelerOneToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.pnr").isNotEmpty())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.passengerCount").value(2))
                .andExpect(jsonPath("$.pricePerSeat").value(4500.00))
                .andExpect(jsonPath("$.totalAmount").value(9000.00))
                .andExpect(jsonPath("$.passengers[0].seatNumber").value("1A"))
                .andExpect(jsonPath("$.passengers[1].seatNumber").value("1B"))
                .andReturn();

        String pnr = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("pnr").asText();
        assertThat(pnr).matches("^FS[A-Z0-9]{6}$");

        Flight updatedFlight = flightRepository.findById(flight.getId()).orElseThrow();
        assertThat(updatedFlight.getAvailableSeats()).isEqualTo(48);

        // Admin raises the flight price later; existing booking must retain its original pricePerSeat
        FlightRequest priceUpdate = new FlightRequest(
                "FS801", "FlySmart Airways", "DEL", "New Delhi", "BOM", "Mumbai",
                dep, dep.plusHours(2), 50, new BigDecimal("6800.00"), FlightStatus.SCHEDULED
        );
        mockMvc.perform(put("/api/v1/admin/flights/" + flight.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(priceUpdate)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/bookings/" + pnr)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + travelerOneToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pricePerSeat").value(4500.00))
                .andExpect(jsonPath("$.totalAmount").value(9000.00));

        mockMvc.perform(get("/api/v1/bookings/my")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + travelerOneToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].pnr").value(pnr));

        mockMvc.perform(get("/api/v1/bookings/my")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + travelerTwoToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void shouldCancelBookingRestoreSeatsOnceAndPreventDuplicateCancellation() throws Exception {
        LocalDateTime dep = LocalDateTime.of(2027, 9, 1, 14, 0);
        Flight flight = flightRepository.save(new Flight(
                "FS802", "FlySmart Airways", "BLR", "Bengaluru", "HYD", "Hyderabad",
                dep, dep.plusHours(1), 10, new BigDecimal("3200.00")
        ));

        CreateBookingRequest request = new CreateBookingRequest(
                flight.getId(),
                List.of(
                        new PassengerRequest("Arjun Rao", 29, Gender.MALE),
                        new PassengerRequest("Rohan Rao", 24, Gender.MALE),
                        new PassengerRequest("Meera Rao", 52, Gender.FEMALE)
                )
        );

        MvcResult created = mockMvc.perform(post("/api/v1/bookings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + travelerOneToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn();

        String pnr = objectMapper.readTree(created.getResponse().getContentAsString()).get("pnr").asText();
        assertThat(flightRepository.findById(flight.getId()).orElseThrow().getAvailableSeats()).isEqualTo(7);

        mockMvc.perform(patch("/api/v1/bookings/" + pnr + "/cancel")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + travelerOneToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.cancelledAt").isNotEmpty());

        assertThat(flightRepository.findById(flight.getId()).orElseThrow().getAvailableSeats()).isEqualTo(10);

        // Second cancellation must return 409 Conflict and NOT double-restore seats
        mockMvc.perform(patch("/api/v1/bookings/" + pnr + "/cancel")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + travelerOneToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Booking " + pnr + " is already cancelled."));

        assertThat(flightRepository.findById(flight.getId()).orElseThrow().getAvailableSeats()).isEqualTo(10);
    }

    @Test
    void shouldEnforceBookingOwnershipAndRejectUnauthorizedAccess() throws Exception {
        LocalDateTime dep = LocalDateTime.of(2027, 9, 10, 9, 0);
        Flight flight = flightRepository.save(new Flight(
                "FS803", "FlySmart Airways", "MAA", "Chennai", "DEL", "New Delhi",
                dep, dep.plusHours(3), 20, new BigDecimal("5600.00")
        ));

        CreateBookingRequest request = new CreateBookingRequest(
                flight.getId(),
                List.of(new PassengerRequest("Arjun Rao", 29, Gender.MALE))
        );

        MvcResult created = mockMvc.perform(post("/api/v1/bookings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + travelerOneToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn();
        String pnr = objectMapper.readTree(created.getResponse().getContentAsString()).get("pnr").asText();

        mockMvc.perform(get("/api/v1/bookings/" + pnr))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/bookings/" + pnr)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + travelerTwoToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/v1/bookings/" + pnr + "/cancel")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + travelerTwoToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/bookings/" + pnr)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pnr").value(pnr));
    }

    @Test
    void shouldRejectBookingWhenSeatsInsufficientOrFlightCancelledOrDeparted() throws Exception {
        LocalDateTime futureDep = LocalDateTime.of(2027, 10, 5, 11, 0);
        Flight lowSeatFlight = flightRepository.save(new Flight(
                "FS804", "FlySmart Airways", "DEL", "New Delhi", "GOI", "Goa",
                futureDep, futureDep.plusHours(2), 1, new BigDecimal("4900.00")
        ));

        CreateBookingRequest tooManySeats = new CreateBookingRequest(
                lowSeatFlight.getId(),
                List.of(
                        new PassengerRequest("Arjun Rao", 29, Gender.MALE),
                        new PassengerRequest("Kavya Rao", 27, Gender.FEMALE)
                )
        );
        mockMvc.perform(post("/api/v1/bookings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + travelerOneToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(tooManySeats)))
                .andExpect(status().isConflict());

        Flight cancelledFlight = new Flight(
                "FS805", "FlySmart Airways", "DEL", "New Delhi", "GOI", "Goa",
                futureDep.plusHours(3), futureDep.plusHours(5), 20, new BigDecimal("4900.00")
        );
        cancelledFlight.setStatus(FlightStatus.CANCELLED);
        cancelledFlight = flightRepository.save(cancelledFlight);

        CreateBookingRequest cancelledReq = new CreateBookingRequest(
                cancelledFlight.getId(),
                List.of(new PassengerRequest("Arjun Rao", 29, Gender.MALE))
        );
        mockMvc.perform(post("/api/v1/bookings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + travelerOneToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(cancelledReq)))
                .andExpect(status().isBadRequest());

        LocalDateTime pastDep = LocalDateTime.now().minusDays(1);
        Flight pastFlight = flightRepository.save(new Flight(
                "FS806", "FlySmart Airways", "DEL", "New Delhi", "GOI", "Goa",
                pastDep, pastDep.plusHours(2), 20, new BigDecimal("4900.00")
        ));
        CreateBookingRequest pastReq = new CreateBookingRequest(
                pastFlight.getId(),
                List.of(new PassengerRequest("Arjun Rao", 29, Gender.MALE))
        );
        mockMvc.perform(post("/api/v1/bookings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + travelerOneToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(pastReq)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldPreventOversellingLastSeatUnderConcurrentBookingAttempts() throws Exception {
        LocalDateTime dep = LocalDateTime.of(2027, 11, 12, 16, 0);
        Flight lastSeatFlight = flightRepository.save(new Flight(
                "FS807", "FlySmart Airways", "BOM", "Mumbai", "BLR", "Bengaluru",
                dep, dep.plusMinutes(95), 1, new BigDecimal("3800.00")
        ));

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        Callable<Boolean> bookAttemptOne = () -> {
            ready.countDown();
            start.await(5, TimeUnit.SECONDS);
            try {
                BookingResponse response = bookingService.createBooking(
                        travelerOne.getEmail(),
                        new CreateBookingRequest(
                                lastSeatFlight.getId(),
                                List.of(new PassengerRequest("Arjun Rao", 29, Gender.MALE))
                        )
                );
                return response.pnr() != null;
            } catch (InsufficientSeatsException | ObjectOptimisticLockingFailureException ex) {
                return false;
            }
        };

        Callable<Boolean> bookAttemptTwo = () -> {
            ready.countDown();
            start.await(5, TimeUnit.SECONDS);
            try {
                BookingResponse response = bookingService.createBooking(
                        travelerTwo.getEmail(),
                        new CreateBookingRequest(
                                lastSeatFlight.getId(),
                                List.of(new PassengerRequest("Priya Nair", 26, Gender.FEMALE))
                        )
                );
                return response.pnr() != null;
            } catch (InsufficientSeatsException | ObjectOptimisticLockingFailureException ex) {
                return false;
            }
        };

        Future<Boolean> f1 = executor.submit(bookAttemptOne);
        Future<Boolean> f2 = executor.submit(bookAttemptTwo);
        assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
        start.countDown();

        boolean r1 = f1.get(10, TimeUnit.SECONDS);
        boolean r2 = f2.get(10, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(r1 ^ r2).isTrue();
        Flight reloaded = flightRepository.findById(lastSeatFlight.getId()).orElseThrow();
        assertThat(reloaded.getAvailableSeats()).isZero();
        assertThat(bookingRepository.count()).isEqualTo(1);
    }

    private String loginAndGetToken(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest(email, password))))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
        return root.get("accessToken").asText();
    }
}
