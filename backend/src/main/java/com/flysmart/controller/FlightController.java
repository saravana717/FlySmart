package com.flysmart.controller;

import com.flysmart.dto.common.PagedResponse;
import com.flysmart.dto.flight.FlightResponse;
import com.flysmart.dto.flight.FlightSeatMapResponse;
import com.flysmart.dto.flight.FlightSummaryResponse;
import com.flysmart.service.FlightService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Public endpoints for browsing, searching, summarizing, and inspecting scheduled flights.
 */
@RestController
@RequestMapping("/api/v1/flights")
public class FlightController {

    private final FlightService flightService;

    public FlightController(FlightService flightService) {
        this.flightService = flightService;
    }

    @GetMapping
    public ResponseEntity<PagedResponse<FlightResponse>> browseFlights(
            @RequestParam(required = false) String source,
            @RequestParam(required = false) String destination,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "departureTime") String sortBy,
            @RequestParam(defaultValue = "asc") String sortDir
    ) {
        return ResponseEntity.ok(
                flightService.browseFlights(source, destination, maxPrice, page, size, sortBy, sortDir)
        );
    }

    @GetMapping("/summary")
    public ResponseEntity<FlightSummaryResponse> getFlightSummary() {
        return ResponseEntity.ok(flightService.getFlightSummary());
    }

    @GetMapping("/search")
    public ResponseEntity<PagedResponse<FlightResponse>> searchFlights(
            @RequestParam String source,
            @RequestParam String destination,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(defaultValue = "1") int passengers,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "departureTime") String sortBy,
            @RequestParam(defaultValue = "asc") String sortDir
    ) {
        return ResponseEntity.ok(
                flightService.searchFlights(source, destination, date, passengers, page, size, sortBy, sortDir)
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<FlightResponse> getFlightById(@PathVariable Long id) {
        return ResponseEntity.ok(flightService.getFlightById(id));
    }

    @GetMapping("/{id}/seats")
    public ResponseEntity<FlightSeatMapResponse> getFlightSeatMap(@PathVariable Long id) {
        return ResponseEntity.ok(flightService.getFlightSeatMap(id));
    }
}
