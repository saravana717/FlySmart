package com.flysmart.repository;

import com.flysmart.entity.Flight;
import com.flysmart.entity.FlightStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public interface FlightRepository extends JpaRepository<Flight, Long> {

    @Query("""
            SELECT f FROM Flight f
            WHERE UPPER(f.sourceCode) = UPPER(:sourceCode)
              AND UPPER(f.destinationCode) = UPPER(:destinationCode)
              AND f.departureTime >= :startOfDay
              AND f.departureTime < :endOfDay
              AND f.availableSeats >= :passengers
              AND f.status = :status
            """)
    Page<Flight> searchAvailableFlights(
            @Param("sourceCode") String sourceCode,
            @Param("destinationCode") String destinationCode,
            @Param("startOfDay") LocalDateTime startOfDay,
            @Param("endOfDay") LocalDateTime endOfDay,
            @Param("passengers") int passengers,
            @Param("status") FlightStatus status,
            Pageable pageable
    );

    @Query("""
            SELECT f FROM Flight f
            WHERE f.status = :status
              AND f.departureTime > :now
              AND (:sourceCode IS NULL OR UPPER(f.sourceCode) = UPPER(:sourceCode))
              AND (:destinationCode IS NULL OR UPPER(f.destinationCode) = UPPER(:destinationCode))
              AND (:maxPrice IS NULL OR f.price <= :maxPrice)
            """)
    Page<Flight> browseScheduledFlights(
            @Param("status") FlightStatus status,
            @Param("now") LocalDateTime now,
            @Param("sourceCode") String sourceCode,
            @Param("destinationCode") String destinationCode,
            @Param("maxPrice") BigDecimal maxPrice,
            Pageable pageable
    );

    @Query("SELECT COUNT(f) FROM Flight f WHERE f.status = :status AND f.departureTime > :now")
    long countUpcomingFlights(@Param("status") FlightStatus status, @Param("now") LocalDateTime now);

    @Query("""
            SELECT COUNT(DISTINCT CONCAT(f.sourceCode, '-', f.destinationCode))
            FROM Flight f
            WHERE f.status = :status AND f.departureTime > :now
            """)
    long countDistinctUpcomingRoutes(@Param("status") FlightStatus status, @Param("now") LocalDateTime now);

    @Query("SELECT COALESCE(SUM(f.availableSeats), 0) FROM Flight f WHERE f.status = :status AND f.departureTime > :now")
    long sumUpcomingAvailableSeats(@Param("status") FlightStatus status, @Param("now") LocalDateTime now);

    @Query("SELECT MIN(f.price) FROM Flight f WHERE f.status = :status AND f.departureTime > :now")
    BigDecimal findMinUpcomingPrice(@Param("status") FlightStatus status, @Param("now") LocalDateTime now);

    @Query("SELECT MAX(f.price) FROM Flight f WHERE f.status = :status AND f.departureTime > :now")
    BigDecimal findMaxUpcomingPrice(@Param("status") FlightStatus status, @Param("now") LocalDateTime now);

    @Query("SELECT AVG(f.price) FROM Flight f WHERE f.status = :status AND f.departureTime > :now")
    Double findAverageUpcomingPrice(@Param("status") FlightStatus status, @Param("now") LocalDateTime now);

    boolean existsByFlightNumberIgnoreCaseAndDepartureTime(String flightNumber, LocalDateTime departureTime);

    long countByStatus(FlightStatus status);

    @Query("SELECT COALESCE(SUM(f.totalSeats), 0) FROM Flight f WHERE f.status = :status")
    long sumTotalSeatsByStatus(@Param("status") FlightStatus status);

    @Query("SELECT COALESCE(SUM(f.availableSeats), 0) FROM Flight f WHERE f.status = :status")
    long sumAvailableSeatsByStatus(@Param("status") FlightStatus status);
}
