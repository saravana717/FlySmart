package com.flysmart.service.impl;

import com.flysmart.dto.common.PagedResponse;
import com.flysmart.dto.flight.FlightRequest;
import com.flysmart.dto.flight.FlightResponse;
import com.flysmart.dto.flight.FlightSeatMapResponse;
import com.flysmart.dto.flight.FlightSummaryResponse;
import com.flysmart.entity.BookingStatus;
import com.flysmart.entity.Flight;
import com.flysmart.entity.FlightStatus;
import com.flysmart.exception.BadRequestException;
import com.flysmart.exception.ConflictException;
import com.flysmart.exception.ResourceNotFoundException;
import com.flysmart.repository.BookingRepository;
import com.flysmart.repository.FlightRepository;
import com.flysmart.service.FlightService;
import com.flysmart.service.FlightWatchService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Set;

/**
 * Default implementation of FlightService handling paginated search and safe admin CRUD.
 */
@Service
public class FlightServiceImpl implements FlightService {

    private static final int SEATS_PER_ROW = 6;
    private static final int MAX_PAGE_SIZE = 50;
    private static final int MAX_SEARCH_PASSENGERS = 9;
    private static final Set<String> SEARCH_SORT_FIELDS = Set.of(
            "departureTime", "arrivalTime", "price", "availableSeats"
    );
    private static final Set<String> ADMIN_SORT_FIELDS = Set.of(
            "departureTime", "arrivalTime", "price", "availableSeats", "flightNumber", "status", "createdAt"
    );

    private final FlightRepository flightRepository;
    private final BookingRepository bookingRepository;
    private final FlightWatchService flightWatchService;

    public FlightServiceImpl(
            FlightRepository flightRepository,
            BookingRepository bookingRepository,
            FlightWatchService flightWatchService
    ) {
        this.flightRepository = flightRepository;
        this.bookingRepository = bookingRepository;
        this.flightWatchService = flightWatchService;
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<FlightResponse> browseFlights(
            String sourceCode,
            String destinationCode,
            BigDecimal maxPrice,
            int page,
            int size,
            String sortBy,
            String sortDir
    ) {
        String normalizedSource = (sourceCode != null && !sourceCode.isBlank()) ? normalizeCode(sourceCode) : null;
        String normalizedDestination = (destinationCode != null && !destinationCode.isBlank())
                ? normalizeCode(destinationCode)
                : null;
        if (normalizedSource != null && normalizedSource.equals(normalizedDestination)) {
            throw new BadRequestException("Source and destination airports must be different.");
        }
        if (maxPrice != null && maxPrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Maximum price filter must be greater than zero.");
        }

        Pageable pageable = buildPageRequest(page, size, sortBy, sortDir, SEARCH_SORT_FIELDS);
        Page<FlightResponse> result = flightRepository
                .browseScheduledFlights(
                        FlightStatus.SCHEDULED,
                        LocalDateTime.now(),
                        normalizedSource,
                        normalizedDestination,
                        maxPrice,
                        pageable
                )
                .map(FlightResponse::from);
        return PagedResponse.from(result);
    }

    @Override
    @Transactional(readOnly = true)
    public FlightSummaryResponse getFlightSummary() {
        LocalDateTime now = LocalDateTime.now();
        long totalScheduledFlights = flightRepository.countUpcomingFlights(FlightStatus.SCHEDULED, now);
        long uniqueRoutes = flightRepository.countDistinctUpcomingRoutes(FlightStatus.SCHEDULED, now);
        long totalAvailableSeats = flightRepository.sumUpcomingAvailableSeats(FlightStatus.SCHEDULED, now);

        BigDecimal minPrice = flightRepository.findMinUpcomingPrice(FlightStatus.SCHEDULED, now);
        BigDecimal maxPrice = flightRepository.findMaxUpcomingPrice(FlightStatus.SCHEDULED, now);
        Double avgRaw = flightRepository.findAverageUpcomingPrice(FlightStatus.SCHEDULED, now);

        BigDecimal resolvedMin = minPrice != null ? minPrice : BigDecimal.ZERO;
        BigDecimal resolvedMax = maxPrice != null ? maxPrice : BigDecimal.ZERO;
        BigDecimal resolvedAvg = avgRaw != null
                ? BigDecimal.valueOf(avgRaw).setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        return new FlightSummaryResponse(
                totalScheduledFlights,
                uniqueRoutes,
                totalAvailableSeats,
                resolvedMin,
                resolvedMax,
                resolvedAvg
        );
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<FlightResponse> searchFlights(
            String sourceCode,
            String destinationCode,
            LocalDate departureDate,
            int passengers,
            int page,
            int size,
            String sortBy,
            String sortDir
    ) {
        if (sourceCode == null || sourceCode.isBlank() || destinationCode == null || destinationCode.isBlank()) {
            throw new BadRequestException("Source and destination airport codes are required.");
        }
        String normalizedSource = normalizeCode(sourceCode);
        String normalizedDestination = normalizeCode(destinationCode);
        if (normalizedSource.equals(normalizedDestination)) {
            throw new BadRequestException("Source and destination airports must be different.");
        }
        if (departureDate == null) {
            throw new BadRequestException("Departure date is required.");
        }
        if (passengers < 1 || passengers > MAX_SEARCH_PASSENGERS) {
            throw new BadRequestException("Passenger count must be between 1 and " + MAX_SEARCH_PASSENGERS + ".");
        }

        Pageable pageable = buildPageRequest(page, size, sortBy, sortDir, SEARCH_SORT_FIELDS);
        LocalDateTime dayStart = departureDate.atStartOfDay();
        LocalDateTime dayEnd = departureDate.plusDays(1).atStartOfDay();

        Page<FlightResponse> result = flightRepository
                .searchAvailableFlights(
                        normalizedSource,
                        normalizedDestination,
                        dayStart,
                        dayEnd,
                        passengers,
                        FlightStatus.SCHEDULED,
                        pageable
                )
                .map(FlightResponse::from);

        return PagedResponse.from(result);
    }

    @Override
    @Transactional(readOnly = true)
    public FlightResponse getFlightById(Long id) {
        return FlightResponse.from(findFlightOrThrow(id));
    }

    @Override
    @Transactional(readOnly = true)
    public FlightSeatMapResponse getFlightSeatMap(Long id) {
        Flight flight = findFlightOrThrow(id);
        var occupiedSeats = bookingRepository.findOccupiedSeatNumbersByFlightId(flight.getId());
        return new FlightSeatMapResponse(
                flight.getId(),
                flight.getFlightNumber(),
                flight.getTotalSeats(),
                flight.getAvailableSeats(),
                SEATS_PER_ROW,
                occupiedSeats
        );
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<FlightResponse> getAllFlights(int page, int size, String sortBy, String sortDir) {
        Pageable pageable = buildPageRequest(page, size, sortBy, sortDir, ADMIN_SORT_FIELDS);
        Page<FlightResponse> result = flightRepository.findAll(pageable).map(FlightResponse::from);
        return PagedResponse.from(result);
    }

    @Override
    @Transactional
    public FlightResponse createFlight(FlightRequest request) {
        validateFlightScheduleAndRoute(request);

        String normalizedFlightNumber = normalizeCode(request.flightNumber());
        if (flightRepository.existsByFlightNumberIgnoreCaseAndDepartureTime(
                normalizedFlightNumber,
                request.departureTime()
        )) {
            throw new ConflictException("A flight with this flight number and departure time already exists.");
        }

        Flight flight = new Flight(
                normalizedFlightNumber,
                request.airlineName().trim(),
                normalizeCode(request.sourceCode()),
                request.sourceCity().trim(),
                normalizeCode(request.destinationCode()),
                request.destinationCity().trim(),
                request.departureTime(),
                request.arrivalTime(),
                request.totalSeats(),
                request.price()
        );
        if (request.status() != null) {
            flight.setStatus(request.status());
        }

        return FlightResponse.from(flightRepository.save(flight));
    }

    @Override
    @Transactional
    public FlightResponse updateFlight(Long id, FlightRequest request) {
        Flight flight = findFlightOrThrow(id);
        validateFlightScheduleAndRoute(request);

        String normalizedFlightNumber = normalizeCode(request.flightNumber());
        boolean scheduleIdentityChanged = !flight.getFlightNumber().equalsIgnoreCase(normalizedFlightNumber)
                || !flight.getDepartureTime().equals(request.departureTime());

        if (scheduleIdentityChanged
                && flightRepository.existsByFlightNumberIgnoreCaseAndDepartureTime(
                normalizedFlightNumber,
                request.departureTime()
        )) {
            throw new ConflictException("Another flight with this flight number and departure time already exists.");
        }

        int bookedSeats = flight.getTotalSeats() - flight.getAvailableSeats();
        if (request.totalSeats() < bookedSeats) {
            throw new BadRequestException(
                    "Total seats cannot be less than already booked seats (" + bookedSeats + ")."
            );
        }

        BigDecimal previousPrice = flight.getPrice();
        int previousAvailableSeats = flight.getAvailableSeats();

        flight.setFlightNumber(normalizedFlightNumber);
        flight.setAirlineName(request.airlineName().trim());
        flight.setSourceCode(normalizeCode(request.sourceCode()));
        flight.setSourceCity(request.sourceCity().trim());
        flight.setDestinationCode(normalizeCode(request.destinationCode()));
        flight.setDestinationCity(request.destinationCity().trim());
        flight.setDepartureTime(request.departureTime());
        flight.setArrivalTime(request.arrivalTime());
        flight.setTotalSeats(request.totalSeats());
        flight.setAvailableSeats(request.totalSeats() - bookedSeats);
        flight.setPrice(request.price());
        if (request.status() != null) {
            flight.setStatus(request.status());
        }

        Flight saved = flightRepository.saveAndFlush(flight);
        flightWatchService.evaluateFlightWatches(saved.getId(), previousPrice, previousAvailableSeats);
        return FlightResponse.from(saved);
    }

    @Override
    @Transactional
    public void deleteFlight(Long id) {
        Flight flight = findFlightOrThrow(id);

        if (bookingRepository.existsByFlightIdAndStatus(id, BookingStatus.CONFIRMED)) {
            throw new ConflictException(
                    "Cannot delete flight with active confirmed bookings. Cancel the flight instead."
            );
        }
        if (bookingRepository.existsByFlightId(id)) {
            throw new ConflictException(
                    "Cannot delete flight referenced by existing booking history. Cancel the flight instead."
            );
        }

        flightRepository.delete(flight);
    }

    private Flight findFlightOrThrow(Long id) {
        return flightRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Flight not found with id: " + id));
    }

    private void validateFlightScheduleAndRoute(FlightRequest request) {
        String source = normalizeCode(request.sourceCode());
        String destination = normalizeCode(request.destinationCode());
        if (source.equals(destination)) {
            throw new BadRequestException("Source and destination airports must be different.");
        }
        if (!request.arrivalTime().isAfter(request.departureTime())) {
            throw new BadRequestException("Arrival time must be after departure time.");
        }
    }

    private Pageable buildPageRequest(
            int page,
            int size,
            String sortBy,
            String sortDir,
            Set<String> allowedSortFields
    ) {
        if (page < 0) {
            throw new BadRequestException("Page index must be zero or greater.");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new BadRequestException("Page size must be between 1 and " + MAX_PAGE_SIZE + ".");
        }

        String resolvedSortBy = (sortBy == null || sortBy.isBlank()) ? "departureTime" : sortBy.trim();
        if (!allowedSortFields.contains(resolvedSortBy)) {
            throw new BadRequestException("Invalid sort field: " + resolvedSortBy);
        }

        Sort.Direction direction;
        if (sortDir == null || sortDir.isBlank() || sortDir.equalsIgnoreCase("asc")) {
            direction = Sort.Direction.ASC;
        } else if (sortDir.equalsIgnoreCase("desc")) {
            direction = Sort.Direction.DESC;
        } else {
            throw new BadRequestException("Sort direction must be 'asc' or 'desc'.");
        }

        return PageRequest.of(page, size, Sort.by(direction, resolvedSortBy));
    }

    private String normalizeCode(String value) {
        return value.trim().toUpperCase(Locale.ROOT);
    }
}
