package com.flysmart.service;

import com.flysmart.dto.common.PagedResponse;
import com.flysmart.dto.flight.FlightRequest;
import com.flysmart.dto.flight.FlightResponse;
import com.flysmart.dto.flight.FlightSeatMapResponse;
import com.flysmart.dto.flight.FlightSummaryResponse;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Flight search and admin flight management operations.
 */
public interface FlightService {

    PagedResponse<FlightResponse> browseFlights(
            String sourceCode,
            String destinationCode,
            BigDecimal maxPrice,
            int page,
            int size,
            String sortBy,
            String sortDir
    );

    FlightSummaryResponse getFlightSummary();

    PagedResponse<FlightResponse> searchFlights(
            String sourceCode,
            String destinationCode,
            LocalDate departureDate,
            int passengers,
            int page,
            int size,
            String sortBy,
            String sortDir
    );

    FlightResponse getFlightById(Long id);

    FlightSeatMapResponse getFlightSeatMap(Long id);

    PagedResponse<FlightResponse> getAllFlights(int page, int size, String sortBy, String sortDir);

    FlightResponse createFlight(FlightRequest request);

    FlightResponse updateFlight(Long id, FlightRequest request);

    void deleteFlight(Long id);
}
