package com.flysmart.controller;

import com.flysmart.dto.flight.CreateFlightWatchRequest;
import com.flysmart.dto.flight.FlightWatchResponse;
import com.flysmart.service.FlightWatchService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Authenticated endpoints for managing fare-drop alerts and sold-out flight waitlists.
 */
@RestController
@RequestMapping("/api/v1/watches")
public class FlightWatchController {

    private final FlightWatchService flightWatchService;

    public FlightWatchController(FlightWatchService flightWatchService) {
        this.flightWatchService = flightWatchService;
    }

    @PostMapping
    public ResponseEntity<FlightWatchResponse> createOrUpdateWatch(
            Authentication authentication,
            @Valid @RequestBody CreateFlightWatchRequest request
    ) {
        FlightWatchResponse response = flightWatchService.createOrUpdateWatch(authentication.getName(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/my")
    public ResponseEntity<List<FlightWatchResponse>> getMyWatches(Authentication authentication) {
        return ResponseEntity.ok(flightWatchService.getMyWatches(authentication.getName()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> removeWatch(
            Authentication authentication,
            @PathVariable Long id
    ) {
        flightWatchService.removeWatch(authentication.getName(), id);
        return ResponseEntity.noContent().build();
    }
}
