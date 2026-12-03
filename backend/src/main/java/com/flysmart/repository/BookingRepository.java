package com.flysmart.repository;

import com.flysmart.dto.admin.RoutePerformanceResponse;
import com.flysmart.entity.Booking;
import com.flysmart.entity.BookingStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    @EntityGraph(attributePaths = {"flight", "passengers", "user"})
    Optional<Booking> findByPnrIgnoreCase(String pnr);

    @EntityGraph(attributePaths = {"flight", "passengers", "user"})
    Optional<Booking> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"flight", "passengers"})
    List<Booking> findByUserIdOrderByBookedAtDesc(Long userId);

    boolean existsByPnrIgnoreCase(String pnr);

    boolean existsByFlightId(Long flightId);

    boolean existsByFlightIdAndStatus(Long flightId, BookingStatus status);

    @Query("""
            SELECT UPPER(p.seatNumber) FROM Passenger p
            WHERE p.booking.flight.id = :flightId
              AND p.booking.status = com.flysmart.entity.BookingStatus.CONFIRMED
              AND p.seatNumber IS NOT NULL
            """)
    List<String> findOccupiedSeatNumbersByFlightId(@Param("flightId") Long flightId);

    long countByStatus(BookingStatus status);

    @Query("""
            SELECT COALESCE(SUM(b.totalAmount), 0) FROM Booking b
            WHERE b.status = com.flysmart.entity.BookingStatus.CONFIRMED
            """)
    BigDecimal sumConfirmedRevenue();

    @Query("""
            SELECT new com.flysmart.dto.admin.RoutePerformanceResponse(
                b.flight.sourceCode,
                b.flight.destinationCode,
                COUNT(b.id),
                SUM(b.totalAmount)
            )
            FROM Booking b
            WHERE b.status = com.flysmart.entity.BookingStatus.CONFIRMED
            GROUP BY b.flight.sourceCode, b.flight.destinationCode
            ORDER BY SUM(b.totalAmount) DESC
            """)
    List<RoutePerformanceResponse> findTopRoutesByConfirmedRevenue(Pageable pageable);
}
