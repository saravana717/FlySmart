package com.flysmart.repository;

import com.flysmart.entity.Flight;
import com.flysmart.entity.FlightStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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

    boolean existsByFlightNumberIgnoreCaseAndDepartureTime(String flightNumber, LocalDateTime departureTime);
}
