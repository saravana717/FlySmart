package com.flysmart.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.flysmart.dto.auth.RegisterRequest;
import com.flysmart.dto.booking.CreateBookingRequest;
import com.flysmart.dto.booking.PassengerRequest;
import com.flysmart.dto.flight.CreateFlightWatchRequest;
import com.flysmart.dto.flight.FlightRequest;
import com.flysmart.entity.Flight;
import com.flysmart.entity.FlightStatus;
import com.flysmart.entity.Gender;
import com.flysmart.entity.Role;
import com.flysmart.entity.User;
import com.flysmart.entity.WatchType;
import com.flysmart.repository.BookingNotificationRepository;
import com.flysmart.repository.BookingRepository;
import com.flysmart.repository.FlightRepository;
import com.flysmart.repository.FlightWatchRepository;
import com.flysmart.repository.UserRepository;
import com.flysmart.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FlightWatchIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private FlightWatchRepository flightWatchRepository;

    @Autowired
    private BookingNotificationRepository notificationRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private FlightRepository flightRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private String adminToken;
    private Flight singleSeatFlight;

    @BeforeEach
    void setUp() {
        flightWatchRepository.deleteAll();
        notificationRepository.deleteAll();
        bookingRepository.deleteAll();
        flightRepository.deleteAll();
        userRepository.deleteAll();

        User admin = userRepository.save(new User(
                "Admin FlySmart",
                "admin@flysmart.com",
                passwordEncoder.encode("AdminPass123"),
                "+91 9000000001",
                Role.ADMIN
        ));
        UserDetails adminDetails = new org.springframework.security.core.userdetails.User(
                admin.getEmail(),
                admin.getPasswordHash(),
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))
        );
        adminToken = jwtService.generateToken(adminDetails);

        LocalDateTime departure = LocalDateTime.now().plusDays(4).withHour(14).withMinute(0).withSecond(0).withNano(0);
        singleSeatFlight = flightRepository.save(new Flight(
                "FS606",
                "FlySmart Airways",
                "BOM",
                "Mumbai",
                "BLR",
                "Bengaluru",
                departure,
                departure.plusMinutes(110),
                1,
                new BigDecimal("5200.00")
        ));
    }

    @Test
    void shouldTriggerFareDropAndWaitlistAlertsOnPriceCutAndSeatRelease() throws Exception {
        String userAToken = registerTraveler("Kavya Rao", "kavya@flysmart.com", "Password123", "+91 9811111111");
        String userBToken = registerTraveler("Vikram Sen", "vikram@flysmart.com", "Password123", "+91 9822222222");

        // User B creates a Fare Drop watch below 4500
        MvcResult fareWatchResult = mockMvc.perform(post("/api/v1/watches")
                        .header("Authorization", "Bearer " + userBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateFlightWatchRequest(
                                singleSeatFlight.getId(),
                                WatchType.FARE_DROP,
                                new BigDecimal("4500.00"),
                                1
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andReturn();
        long fareWatchId = objectMapper.readTree(fareWatchResult.getResponse().getContentAsString()).get("id").asLong();

        // User A books the only available seat -> flight is now sold out (0 seats left)
        MvcResult bookingRes = mockMvc.perform(post("/api/v1/bookings")
                        .header("Authorization", "Bearer " + userAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateBookingRequest(
                                singleSeatFlight.getId(),
                                List.of(new PassengerRequest("Kavya Rao", 28, Gender.FEMALE))
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        String pnr = objectMapper.readTree(bookingRes.getResponse().getContentAsString()).get("pnr").asText();

        // User B joins the sold-out Waitlist for 1 seat
        mockMvc.perform(post("/api/v1/watches")
                        .header("Authorization", "Bearer " + userBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateFlightWatchRequest(
                                singleSeatFlight.getId(),
                                WatchType.WAITLIST,
                                null,
                                1
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.watchType").value("WAITLIST"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        // Admin drops fare from 5200 -> 4200 (below User B's 4500 target)
        FlightRequest fareDropUpdate = new FlightRequest(
                singleSeatFlight.getFlightNumber(),
                singleSeatFlight.getAirlineName(),
                singleSeatFlight.getSourceCode(),
                singleSeatFlight.getSourceCity(),
                singleSeatFlight.getDestinationCode(),
                singleSeatFlight.getDestinationCity(),
                singleSeatFlight.getDepartureTime(),
                singleSeatFlight.getArrivalTime(),
                singleSeatFlight.getTotalSeats(),
                new BigDecimal("4200.00"),
                FlightStatus.SCHEDULED
        );
        mockMvc.perform(put("/api/v1/admin/flights/{id}", singleSeatFlight.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(fareDropUpdate)))
                .andExpect(status().isOk());

        // User A cancels booking -> 1 seat reopens, automatically triggering User B's WAITLIST watch
        mockMvc.perform(patch("/api/v1/bookings/{pnr}/cancel", pnr)
                        .header("Authorization", "Bearer " + userAToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/watches/my")
                        .header("Authorization", "Bearer " + userBToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].status").value("TRIGGERED"))
                .andExpect(jsonPath("$[1].status").value("TRIGGERED"))
                .andExpect(jsonPath("$[0].actionUrl", containsString("https://wa.me/")))
                .andExpect(jsonPath("$[1].alertMessage", containsString("4200.00")));

        // User A cannot delete User B's watch
        mockMvc.perform(delete("/api/v1/watches/{id}", fareWatchId)
                        .header("Authorization", "Bearer " + userAToken))
                .andExpect(status().isForbidden());

        // User B can delete their own watch
        mockMvc.perform(delete("/api/v1/watches/{id}", fareWatchId)
                        .header("Authorization", "Bearer " + userBToken))
                .andExpect(status().isNoContent());
    }

    private String registerTraveler(String name, String email, String password, String phone) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RegisterRequest(name, email, password, phone))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("accessToken").asText();
    }
}
