package com.flysmart.repository;

import com.flysmart.entity.Booking;
import com.flysmart.entity.BookingStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    @EntityGraph(attributePaths = {"flight", "passengers", "user"})
    Optional<Booking> findByPnrIgnoreCase(String pnr);

    @EntityGraph(attributePaths = {"flight", "passengers"})
    List<Booking> findByUserIdOrderByBookedAtDesc(Long userId);

    boolean existsByPnrIgnoreCase(String pnr);

    boolean existsByFlightId(Long flightId);

    boolean existsByFlightIdAndStatus(Long flightId, BookingStatus status);
}
