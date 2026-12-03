package com.flysmart.repository;

import com.flysmart.entity.FlightWatch;
import com.flysmart.entity.FlightWatchStatus;
import com.flysmart.entity.WatchType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FlightWatchRepository extends JpaRepository<FlightWatch, Long> {

    @EntityGraph(attributePaths = {"flight"})
    List<FlightWatch> findByUserIdOrderByCreatedAtDesc(Long userId);

    @EntityGraph(attributePaths = {"user", "flight"})
    List<FlightWatch> findByFlightIdAndWatchTypeAndStatus(
            Long flightId,
            WatchType watchType,
            FlightWatchStatus status
    );

    Optional<FlightWatch> findByUserIdAndFlightIdAndWatchTypeAndStatus(
            Long userId,
            Long flightId,
            WatchType watchType,
            FlightWatchStatus status
    );
}
