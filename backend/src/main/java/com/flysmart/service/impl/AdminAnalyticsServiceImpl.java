package com.flysmart.service.impl;

import com.flysmart.dto.admin.AdminAnalyticsResponse;
import com.flysmart.dto.admin.RoutePerformanceResponse;
import com.flysmart.entity.BookingStatus;
import com.flysmart.entity.FlightStatus;
import com.flysmart.repository.BookingRepository;
import com.flysmart.repository.FlightRepository;
import com.flysmart.service.AdminAnalyticsService;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * Computes flight occupancy, booking counts, revenue totals, and top routes for the Admin Dashboard.
 */
@Service
public class AdminAnalyticsServiceImpl implements AdminAnalyticsService {

    private static final int TOP_ROUTES_LIMIT = 5;

    private final FlightRepository flightRepository;
    private final BookingRepository bookingRepository;

    public AdminAnalyticsServiceImpl(FlightRepository flightRepository, BookingRepository bookingRepository) {
        this.flightRepository = flightRepository;
        this.bookingRepository = bookingRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public AdminAnalyticsResponse getAnalytics() {
        long totalFlights = flightRepository.count();
        long scheduledFlights = flightRepository.countByStatus(FlightStatus.SCHEDULED);
        long cancelledFlights = flightRepository.countByStatus(FlightStatus.CANCELLED);

        long totalBookings = bookingRepository.count();
        long confirmedBookings = bookingRepository.countByStatus(BookingStatus.CONFIRMED);
        long cancelledBookings = bookingRepository.countByStatus(BookingStatus.CANCELLED);

        BigDecimal totalConfirmedRevenue = bookingRepository.sumConfirmedRevenue();
        long totalSeatCapacity = flightRepository.sumTotalSeatsByStatus(FlightStatus.SCHEDULED);
        long availableScheduledSeats = flightRepository.sumAvailableSeatsByStatus(FlightStatus.SCHEDULED);
        long bookedSeats = Math.max(0L, totalSeatCapacity - availableScheduledSeats);

        double occupancyRatePercent = totalSeatCapacity > 0
                ? Math.round((bookedSeats * 1000.0) / totalSeatCapacity) / 10.0
                : 0.0;

        List<RoutePerformanceResponse> topRoutes = bookingRepository.findTopRoutesByConfirmedRevenue(
                PageRequest.of(0, TOP_ROUTES_LIMIT)
        );

        return new AdminAnalyticsResponse(
                totalFlights,
                scheduledFlights,
                cancelledFlights,
                totalBookings,
                confirmedBookings,
                cancelledBookings,
                totalConfirmedRevenue,
                totalSeatCapacity,
                bookedSeats,
                occupancyRatePercent,
                topRoutes
        );
    }
}
