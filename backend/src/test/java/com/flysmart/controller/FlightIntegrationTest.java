package com.flysmart.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.flysmart.dto.auth.LoginRequest;
import com.flysmart.dto.flight.FlightRequest;
import com.flysmart.entity.Booking;
import com.flysmart.entity.BookingStatus;
import com.flysmart.entity.Flight;
import com.flysmart.entity.FlightStatus;
import com.flysmart.entity.Gender;
import com.flysmart.entity.Passenger;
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
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FlightIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private FlightRepository flightRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private User standardUser;
    private String userToken;
    private String adminToken;

    @BeforeEach
    void setUp() throws Exception {
        bookingRepository.deleteAll();
        flightRepository.deleteAll();
        userRepository.deleteAll();

        standardUser = userRepository.save(new User(
                "Traveler User",
                "traveler@flysmart.com",
                passwordEncoder.encode("UserPass123"),
                "9876543210",
                Role.USER
        ));
        userRepository.save(new User(
                "Flight Admin",
                "admin@flysmart.com",
                passwordEncoder.encode("AdminPass123"),
                null,
                Role.ADMIN
        ));

        userToken = loginAndGetToken("traveler@flysmart.com", "UserPass123");
        adminToken = loginAndGetToken("admin@flysmart.com", "AdminPass123");
    }

    @Test
    void shouldSearchFlightsPubliclyWithPaginationAndSorting() throws Exception {
        LocalDate searchDate = LocalDate.of(2027, 5, 20);

        flightRepository.save(createFlight("FS401", "DEL", "BOM", searchDate.atTime(7, 30), 100, new BigDecimal("4200.00")));
        flightRepository.save(createFlight("FS402", "DEL", "BOM", searchDate.atTime(12, 15), 50, new BigDecimal("6500.00")));
        flightRepository.save(createFlight("FS403", "DEL", "BOM", searchDate.atTime(18, 45), 80, new BigDecimal("5100.00")));

        Flight cancelled = createFlight("FS404", "DEL", "BOM", searchDate.atTime(15, 0), 80, new BigDecimal("3000.00"));
        cancelled.setStatus(FlightStatus.CANCELLED);
        flightRepository.save(cancelled);

        Flight lowSeats = createFlight("FS405", "DEL", "BOM", searchDate.atTime(21, 0), 1, new BigDecimal("3100.00"));
        flightRepository.save(lowSeats);

        mockMvc.perform(get("/api/v1/flights/search")
                        .param("source", "del")
                        .param("destination", "bom")
                        .param("date", "2027-05-20")
                        .param("passengers", "2")
                        .param("page", "0")
                        .param("size", "2")
                        .param("sortBy", "price")
                        .param("sortDir", "desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].flightNumber").value("FS402"))
                .andExpect(jsonPath("$.content[1].flightNumber").value("FS403"))
                .andExpect(jsonPath("$.content[0].durationMinutes").value(135));
    }

    @Test
    void shouldRejectInvalidSearchQueryParamsWithBadRequest() throws Exception {
        mockMvc.perform(get("/api/v1/flights/search")
                        .param("source", "DEL")
                        .param("destination", "DEL")
                        .param("date", "2027-05-20"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/v1/flights/search")
                        .param("source", "DEL")
                        .param("destination", "BOM")
                        .param("date", "invalid-date"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldGetPublicFlightByIdAndReturn404WhenMissing() throws Exception {
        Flight flight = flightRepository.save(createFlight(
                "FS501", "BLR", "HYD", LocalDateTime.of(2027, 6, 1, 8, 0), 90, new BigDecimal("3100.00")
        ));

        mockMvc.perform(get("/api/v1/flights/" + flight.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.flightNumber").value("FS501"));

        mockMvc.perform(get("/api/v1/flights/999999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldRestrictAdminFlightEndpointsToAdminRoleAndAllowFullCrudForAdmin() throws Exception {
        LocalDateTime dep = LocalDateTime.of(2027, 6, 10, 9, 30);
        FlightRequest createReq = new FlightRequest(
                "FS601", "FlySmart Airways", "del", "New Delhi", "blr", "Bengaluru",
                dep, dep.plusMinutes(160), 150, new BigDecimal("5400.00"), null
        );

        mockMvc.perform(post("/api/v1/admin/flights")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/admin/flights")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isForbidden());

        MvcResult createdResult = mockMvc.perform(post("/api/v1/admin/flights")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.flightNumber").value("FS601"))
                .andExpect(jsonPath("$.sourceCode").value("DEL"))
                .andExpect(jsonPath("$.availableSeats").value(150))
                .andReturn();

        Long flightId = objectMapper.readTree(createdResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/v1/admin/flights")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));

        FlightRequest updateReq = new FlightRequest(
                "FS601", "FlySmart Airways", "DEL", "New Delhi", "BLR", "Bengaluru",
                dep, dep.plusMinutes(160), 180, new BigDecimal("5900.00"), FlightStatus.SCHEDULED
        );

        mockMvc.perform(put("/api/v1/admin/flights/" + flightId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalSeats").value(180))
                .andExpect(jsonPath("$.availableSeats").value(180))
                .andExpect(jsonPath("$.price").value(5900.00));

        mockMvc.perform(delete("/api/v1/admin/flights/" + flightId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        assertThat(flightRepository.findById(flightId)).isEmpty();
    }

    @Test
    void shouldPreventDeletingFlightWhenActiveOrHistoricalBookingsExist() throws Exception {
        Flight confirmedFlight = flightRepository.save(createFlight(
                "FS701", "DEL", "MAA", LocalDateTime.of(2027, 7, 1, 10, 0), 100, new BigDecimal("4800.00")
        ));
        Booking activeBooking = new Booking(
                "FS111AAA", standardUser, confirmedFlight, 1, confirmedFlight.getPrice(), confirmedFlight.getPrice()
        );
        activeBooking.addPassenger(new Passenger("Traveler User", 25, Gender.MALE, "1A"));
        bookingRepository.save(activeBooking);

        mockMvc.perform(delete("/api/v1/admin/flights/" + confirmedFlight.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Cannot delete flight with active confirmed bookings. Cancel the flight instead."));
        assertThat(flightRepository.findById(confirmedFlight.getId())).isPresent();

        Flight cancelledBookingFlight = flightRepository.save(createFlight(
                "FS702", "BOM", "BLR", LocalDateTime.of(2027, 7, 2, 14, 0), 100, new BigDecimal("4100.00")
        ));
        Booking cancelledBooking = new Booking(
                "FS222BBB", standardUser, cancelledBookingFlight, 1, cancelledBookingFlight.getPrice(), cancelledBookingFlight.getPrice()
        );
        cancelledBooking.setStatus(BookingStatus.CANCELLED);
        cancelledBooking.setCancelledAt(LocalDateTime.now());
        cancelledBooking.addPassenger(new Passenger("Traveler User", 25, Gender.MALE, "2A"));
        bookingRepository.save(cancelledBooking);

        mockMvc.perform(delete("/api/v1/admin/flights/" + cancelledBookingFlight.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Cannot delete flight referenced by existing booking history. Cancel the flight instead."));
        assertThat(flightRepository.findById(cancelledBookingFlight.getId())).isPresent();
    }

    private Flight createFlight(
            String number,
            String sourceCode,
            String destinationCode,
            LocalDateTime departureTime,
            int seats,
            BigDecimal price
    ) {
        return new Flight(
                number,
                "FlySmart Airways",
                sourceCode,
                sourceCode + " City",
                destinationCode,
                destinationCode + " City",
                departureTime,
                departureTime.plusMinutes(135),
                seats,
                price
        );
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
