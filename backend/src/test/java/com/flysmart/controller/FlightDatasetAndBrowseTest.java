package com.flysmart.controller;

import com.flysmart.config.FlightDataSeeder;
import com.flysmart.entity.Flight;
import com.flysmart.repository.BookingRepository;
import com.flysmart.repository.FlightRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FlightDatasetAndBrowseTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private FlightRepository flightRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @BeforeEach
    void setUp() {
        bookingRepository.deleteAll();
        flightRepository.deleteAll();
    }

    @Test
    void shouldSeed15FlightsIdempotentlyAndExposeBrowseAndSummaryEndpoints() throws Exception {
        FlightDataSeeder seeder = new FlightDataSeeder(flightRepository, true);
        seeder.run(new DefaultApplicationArguments());
        assertThat(flightRepository.count()).isEqualTo(15);

        // Running seeder a second time must not duplicate records
        seeder.run(new DefaultApplicationArguments());
        assertThat(flightRepository.count()).isEqualTo(15);

        mockMvc.perform(get("/api/v1/flights/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalScheduledFlights").value(15))
                .andExpect(jsonPath("$.uniqueRoutes").value(12))
                .andExpect(jsonPath("$.minPrice").value(2850.00))
                .andExpect(jsonPath("$.maxPrice").value(6490.00));

        mockMvc.perform(get("/api/v1/flights")
                        .param("page", "0")
                        .param("size", "5")
                        .param("sortBy", "price")
                        .param("sortDir", "asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(15))
                .andExpect(jsonPath("$.totalPages").value(3))
                .andExpect(jsonPath("$.content[0].flightNumber").value("FS401"))
                .andExpect(jsonPath("$.content[0].price").value(2850.00));

        mockMvc.perform(get("/api/v1/flights")
                        .param("source", "DEL")
                        .param("maxPrice", "5000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    void shouldReturnZeroSummaryWhenNoFlightsExist() throws Exception {
        mockMvc.perform(get("/api/v1/flights/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalScheduledFlights").value(0))
                .andExpect(jsonPath("$.minPrice").value(0))
                .andExpect(jsonPath("$.maxPrice").value(0));
    }
}
