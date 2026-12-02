package com.flysmart.service;

import com.flysmart.dto.common.PagedResponse;
import com.flysmart.dto.flight.FlightRequest;
import com.flysmart.dto.flight.FlightResponse;

import java.time.LocalDate;

/**
 * Flight search and admin flight management operations.
 */
public interface FlightService {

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

    PagedResponse<FlightResponse> getAllFlights(int page, int size, String sortBy, String sortDir);

    FlightResponse createFlight(FlightRequest request);

    FlightResponse updateFlight(Long id, FlightRequest request);

    void deleteFlight(Long id);
}
