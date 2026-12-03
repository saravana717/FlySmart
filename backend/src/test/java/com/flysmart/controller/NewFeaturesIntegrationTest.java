package com.flysmart.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.flysmart.dto.auth.LoginRequest;
import com.flysmart.dto.booking.CreateBookingRequest;
import com.flysmart.dto.booking.PassengerRequest;
import com.flysmart.entity.Flight;
import com.flysmart.entity.Gender;
import com.flysmart.entity.Role;
import com.flysmart.entity.User;
import com.flysmart.repository.BookingRepository;
import com.flysmart.repository.FlightRepository;
import com.flysmart.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class NewFeaturesIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private FlightRepository flightRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private String travelerOneToken;
    private String travelerTwoToken;
    private String adminToken;

    @BeforeEach
    void setUp() throws Exception {
        bookingRepository.deleteAll();
        flightRepository.deleteAll();
        userRepository.deleteAll();

        userRepository.save(new User(
                "Aarav Sharma", "aarav@flysmart.com", passwordEncoder.encode("UserPass123"), null, Role.USER
        ));
        userRepository.save(new User(
                "Neha Verma", "neha@flysmart.com", passwordEncoder.encode("UserPass123"), null, Role.USER
        ));
        userRepository.save(new User(
                "Admin User", "admin@flysmart.com", passwordEncoder.encode("AdminPass123"), null, Role.ADMIN
        ));

        travelerOneToken = loginAndGetToken("aarav@flysmart.com", "UserPass123");
        travelerTwoToken = loginAndGetToken("neha@flysmart.com", "UserPass123");
        adminToken = loginAndGetToken("admin@flysmart.com", "AdminPass123");
    }

    @Test
    void shouldExposeSeatMapEnforceSeatConflictsAndReleaseSeatsOnCancellation() throws Exception {
        LocalDateTime dep = LocalDateTime.of(2027, 8, 20, 9, 0);
        Flight flight = flightRepository.save(new Flight(
                "FS901", "FlySmart Airways", "DEL", "New Delhi", "BOM", "Mumbai",
                dep, dep.plusHours(2), 18, new BigDecimal("4500.00")
        ));

        mockMvc.perform(get("/api/v1/flights/" + flight.getId() + "/seats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalSeats").value(18))
                .andExpect(jsonPath("$.seatsPerRow").value(6))
                .andExpect(jsonPath("$.occupiedSeats.length()").value(0));

        CreateBookingRequest manualSeatReq = new CreateBookingRequest(
                flight.getId(),
                List.of(
                        new PassengerRequest("Aarav Sharma", 29, Gender.MALE, "3a"),
                        new PassengerRequest("Meera Sharma", 27, Gender.FEMALE, "3F")
                )
        );

        MvcResult booked = mockMvc.perform(post("/api/v1/bookings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + travelerOneToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(manualSeatReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.passengers[0].seatNumber").value("3A"))
                .andExpect(jsonPath("$.passengers[1].seatNumber").value("3F"))
                .andReturn();

        String pnr = objectMapper.readTree(booked.getResponse().getContentAsString()).get("pnr").asText();

        mockMvc.perform(get("/api/v1/flights/" + flight.getId() + "/seats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableSeats").value(16))
                .andExpect(jsonPath("$.occupiedSeats.length()").value(2));

        // Second traveler trying to book already occupied seat 3A must get 409 Conflict
        CreateBookingRequest duplicateSeatReq = new CreateBookingRequest(
                flight.getId(),
                List.of(new PassengerRequest("Neha Verma", 26, Gender.FEMALE, "3A"))
        );
        mockMvc.perform(post("/api/v1/bookings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + travelerTwoToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(duplicateSeatReq)))
                .andExpect(status().isConflict());

        // Seat beyond aircraft capacity (row 10 on 18-seat flight) must return 400 Bad Request
        CreateBookingRequest outOfRangeReq = new CreateBookingRequest(
                flight.getId(),
                List.of(new PassengerRequest("Neha Verma", 26, Gender.FEMALE, "10A"))
        );
        mockMvc.perform(post("/api/v1/bookings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + travelerTwoToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(outOfRangeReq)))
                .andExpect(status().isBadRequest());

        // Cancel first booking and verify seat 3A is released and bookable again
        mockMvc.perform(patch("/api/v1/bookings/" + pnr + "/cancel")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + travelerOneToken))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/bookings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + travelerTwoToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(duplicateSeatReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.passengers[0].seatNumber").value("3A"));
    }

    @Test
    void shouldGeneratePdfBoardingPassForOwnerAndRejectCancelledOrUnauthorized() throws Exception {
        LocalDateTime dep = LocalDateTime.of(2027, 9, 5, 11, 0);
        Flight flight = flightRepository.save(new Flight(
                "FS902", "FlySmart Airways", "BLR", "Bengaluru", "DEL", "New Delhi",
                dep, dep.plusMinutes(165), 60, new BigDecimal("5200.00")
        ));

        CreateBookingRequest request = new CreateBookingRequest(
                flight.getId(),
                List.of(new PassengerRequest("Aarav Sharma", 29, Gender.MALE, "2C"))
        );

        MvcResult created = mockMvc.perform(post("/api/v1/bookings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + travelerOneToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn();
        String pnr = objectMapper.readTree(created.getResponse().getContentAsString()).get("pnr").asText();

        MvcResult pdfResult = mockMvc.perform(get("/api/v1/bookings/" + pnr + "/ticket.pdf")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + travelerOneToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"FlySmart-Ticket-" + pnr + ".pdf\""))
                .andReturn();

        byte[] pdfBytes = pdfResult.getResponse().getContentAsByteArray();
        assertThat(pdfBytes.length).isGreaterThan(500);
        assertThat(new String(pdfBytes, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");

        mockMvc.perform(get("/api/v1/bookings/" + pnr + "/ticket.pdf")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + travelerTwoToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/v1/bookings/" + pnr + "/cancel")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + travelerOneToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/bookings/" + pnr + "/ticket.pdf")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + travelerOneToken))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturnAdminAnalyticsAndEnforceAdminRole() throws Exception {
        LocalDateTime dep = LocalDateTime.of(2027, 10, 12, 15, 0);
        Flight flight = flightRepository.save(new Flight(
                "FS903", "FlySmart Airways", "MAA", "Chennai", "HYD", "Hyderabad",
                dep, dep.plusHours(1), 10, new BigDecimal("3000.00")
        ));

        CreateBookingRequest bookTwo = new CreateBookingRequest(
                flight.getId(),
                List.of(
                        new PassengerRequest("Aarav Sharma", 29, Gender.MALE, "1A"),
                        new PassengerRequest("Meera Sharma", 27, Gender.FEMALE, "1B")
                )
        );
        mockMvc.perform(post("/api/v1/bookings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + travelerOneToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(bookTwo)))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/admin/analytics"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/admin/analytics")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + travelerOneToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/admin/analytics")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalFlights").value(1))
                .andExpect(jsonPath("$.scheduledFlights").value(1))
                .andExpect(jsonPath("$.confirmedBookings").value(1))
                .andExpect(jsonPath("$.totalConfirmedRevenue").value(6000.00))
                .andExpect(jsonPath("$.totalSeatCapacity").value(10))
                .andExpect(jsonPath("$.bookedSeats").value(2))
                .andExpect(jsonPath("$.occupancyRatePercent").value(20.0))
                .andExpect(jsonPath("$.topRoutes[0].sourceCode").value("MAA"))
                .andExpect(jsonPath("$.topRoutes[0].destinationCode").value("HYD"))
                .andExpect(jsonPath("$.topRoutes[0].revenue").value(6000.00));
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
