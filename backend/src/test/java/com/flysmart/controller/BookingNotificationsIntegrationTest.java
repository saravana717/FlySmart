package com.flysmart.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.flysmart.dto.auth.RegisterRequest;
import com.flysmart.dto.booking.CreateBookingRequest;
import com.flysmart.dto.booking.PassengerRequest;
import com.flysmart.entity.Flight;
import com.flysmart.entity.Gender;
import com.flysmart.repository.BookingNotificationRepository;
import com.flysmart.repository.BookingRepository;
import com.flysmart.repository.FlightRepository;
import com.flysmart.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BookingNotificationsIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private BookingNotificationRepository notificationRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private FlightRepository flightRepository;

    @Autowired
    private UserRepository userRepository;

    private Flight sampleFlight;

    @BeforeEach
    void setUp() {
        notificationRepository.deleteAll();
        bookingRepository.deleteAll();
        flightRepository.deleteAll();
        userRepository.deleteAll();

        LocalDateTime departure = LocalDateTime.now().plusDays(3).withHour(10).withMinute(15).withSecond(0).withNano(0);
        sampleFlight = flightRepository.save(new Flight(
                "FS505",
                "FlySmart Airways",
                "DEL",
                "New Delhi",
                "BOM",
                "Mumbai",
                departure,
                departure.plusMinutes(135),
                180,
                new BigDecimal("4750.00")
        ));
    }

    @Test
    void shouldCreateAndServeEmailAndWhatsappNotificationsForConfirmedAndCancelledBookings() throws Exception {
        String travelerToken = registerUser("Rohan Verma", "rohan@flysmart.com", "Password123", "+91 9876543210");
        String otherToken = registerUser("Other Traveler", "other@flysmart.com", "Password123", "+91 9998887776");

        CreateBookingRequest bookingRequest = new CreateBookingRequest(
                sampleFlight.getId(),
                List.of(new PassengerRequest("Rohan Verma", 26, Gender.MALE, "3A"))
        );

        MvcResult bookingResult = mockMvc.perform(post("/api/v1/bookings")
                        .header("Authorization", "Bearer " + travelerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(bookingRequest)))
                .andExpect(status().isCreated())
                .andReturn();

        String pnr = objectMapper.readTree(bookingResult.getResponse().getContentAsString()).get("pnr").asText();

        mockMvc.perform(get("/api/v1/bookings/{pnr}/notifications", pnr)
                        .header("Authorization", "Bearer " + travelerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].channel", hasItem("EMAIL")))
                .andExpect(jsonPath("$[*].channel", hasItem("WHATSAPP")))
                .andExpect(jsonPath("$[*].recipient", hasItem("rohan@flysmart.com")))
                .andExpect(jsonPath("$[?(@.channel=='WHATSAPP')].actionUrl", hasItem(containsString("https://wa.me/919876543210?text="))));

        // Unauthorized traveler cannot view someone else's notifications
        mockMvc.perform(get("/api/v1/bookings/{pnr}/notifications", pnr)
                        .header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isForbidden());

        // Resend confirmation notifications
        mockMvc.perform(post("/api/v1/bookings/{pnr}/notifications/resend", pnr)
                        .header("Authorization", "Bearer " + travelerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)));

        // Cancel booking also generates cancellation alerts
        mockMvc.perform(patch("/api/v1/bookings/{pnr}/cancel", pnr)
                        .header("Authorization", "Bearer " + travelerToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/bookings/{pnr}/notifications", pnr)
                        .header("Authorization", "Bearer " + travelerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(6)));
    }

    private String registerUser(String name, String email, String password, String phone) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RegisterRequest(name, email, password, phone))))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("accessToken").asText();
    }
}
