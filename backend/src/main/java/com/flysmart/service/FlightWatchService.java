package com.flysmart.service;

import com.flysmart.dto.flight.CreateFlightWatchRequest;
import com.flysmart.dto.flight.FlightWatchResponse;

import java.math.BigDecimal;
import java.util.List;

public interface FlightWatchService {

    FlightWatchResponse createOrUpdateWatch(String userEmail, CreateFlightWatchRequest request);

    List<FlightWatchResponse> getMyWatches(String userEmail);

    void removeWatch(String userEmail, Long watchId);

    void evaluateFlightWatches(Long flightId, BigDecimal previousPrice, int previousAvailableSeats);

    void evaluateWaitlistOnSeatsRestored(Long flightId);
}
