package com.flysmart.service.impl;

import com.flysmart.dto.flight.CreateFlightWatchRequest;
import com.flysmart.dto.flight.FlightWatchResponse;
import com.flysmart.entity.Flight;
import com.flysmart.entity.FlightStatus;
import com.flysmart.entity.FlightWatch;
import com.flysmart.entity.FlightWatchStatus;
import com.flysmart.entity.Role;
import com.flysmart.entity.User;
import com.flysmart.entity.WatchType;
import com.flysmart.exception.BadRequestException;
import com.flysmart.exception.ResourceNotFoundException;
import com.flysmart.exception.UnauthorizedActionException;
import com.flysmart.repository.FlightRepository;
import com.flysmart.repository.FlightWatchRepository;
import com.flysmart.repository.UserRepository;
import com.flysmart.service.FlightWatchService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * Manages traveler fare-drop watches and sold-out flight waitlists, automatically triggering
 * Email and WhatsApp alerts when fares fall or seats reopen.
 */
@Service
public class FlightWatchServiceImpl implements FlightWatchService {

    private static final DateTimeFormatter DISPLAY_FORMATTER =
            DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a");

    private final FlightWatchRepository flightWatchRepository;
    private final FlightRepository flightRepository;
    private final UserRepository userRepository;
    private final NotificationDeliveryGateway deliveryGateway;

    public FlightWatchServiceImpl(
            FlightWatchRepository flightWatchRepository,
            FlightRepository flightRepository,
            UserRepository userRepository,
            NotificationDeliveryGateway deliveryGateway
    ) {
        this.flightWatchRepository = flightWatchRepository;
        this.flightRepository = flightRepository;
        this.userRepository = userRepository;
        this.deliveryGateway = deliveryGateway;
    }

    @Override
    @Transactional
    public FlightWatchResponse createOrUpdateWatch(String userEmail, CreateFlightWatchRequest request) {
        User user = findUserByEmail(userEmail);
        Flight flight = flightRepository.findById(request.flightId())
                .orElseThrow(() -> new ResourceNotFoundException("Flight not found with id: " + request.flightId()));

        if (flight.getStatus() != FlightStatus.SCHEDULED) {
            throw new BadRequestException("Only scheduled flights can be watched.");
        }
        if (!flight.getDepartureTime().isAfter(LocalDateTime.now())) {
            throw new BadRequestException("Cannot watch a flight that has already departed.");
        }

        int seatsNeeded = request.requiredSeats() != null ? request.requiredSeats() : 1;
        BigDecimal resolvedTargetPrice = request.targetPrice();

        if (request.watchType() == WatchType.FARE_DROP && resolvedTargetPrice != null
                && resolvedTargetPrice.compareTo(flight.getPrice()) >= 0) {
            throw new BadRequestException(
                    "Target fare must be lower than current fare (INR " + flight.getPrice().toPlainString() + ")."
            );
        }

        if (request.watchType() == WatchType.WAITLIST && flight.getAvailableSeats() >= seatsNeeded) {
            throw new BadRequestException(
                    "Seats are already available (" + flight.getAvailableSeats()
                            + " left). You can book directly without joining a waitlist."
            );
        }

        FlightWatch watch = flightWatchRepository
                .findByUserIdAndFlightIdAndWatchTypeAndStatus(
                        user.getId(),
                        flight.getId(),
                        request.watchType(),
                        FlightWatchStatus.ACTIVE
                )
                .orElseGet(() -> new FlightWatch(
                        user,
                        flight,
                        request.watchType(),
                        flight.getPrice(),
                        resolvedTargetPrice,
                        seatsNeeded
                ));

        watch.setTargetPrice(resolvedTargetPrice);
        watch.setRequiredSeats(seatsNeeded);

        FlightWatch saved = flightWatchRepository.save(watch);
        return FlightWatchResponse.from(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<FlightWatchResponse> getMyWatches(String userEmail) {
        User user = findUserByEmail(userEmail);
        return flightWatchRepository.findByUserIdOrderByCreatedAtDesc(user.getId()).stream()
                .map(FlightWatchResponse::from)
                .toList();
    }

    @Override
    @Transactional
    public void removeWatch(String userEmail, Long watchId) {
        User caller = findUserByEmail(userEmail);
        FlightWatch watch = flightWatchRepository.findById(watchId)
                .orElseThrow(() -> new ResourceNotFoundException("Flight watch not found with id: " + watchId));

        boolean isOwner = watch.getUser().getId().equals(caller.getId());
        boolean isAdmin = caller.getRole() == Role.ADMIN;
        if (!isOwner && !isAdmin) {
            throw new UnauthorizedActionException("You do not have permission to remove this alert.");
        }

        flightWatchRepository.delete(watch);
    }

    @Override
    @Transactional
    public void evaluateFlightWatches(Long flightId, BigDecimal previousPrice, int previousAvailableSeats) {
        Flight flight = flightRepository.findById(flightId).orElse(null);
        if (flight == null || flight.getStatus() != FlightStatus.SCHEDULED) {
            return;
        }

        if (previousPrice != null && flight.getPrice().compareTo(previousPrice) < 0) {
            evaluateFareDropWatches(flight, previousPrice);
        }

        if (flight.getAvailableSeats() > previousAvailableSeats) {
            evaluateWaitlistWatches(flight);
        }
    }

    @Override
    @Transactional
    public void evaluateWaitlistOnSeatsRestored(Long flightId) {
        Flight flight = flightRepository.findById(flightId).orElse(null);
        if (flight == null || flight.getStatus() != FlightStatus.SCHEDULED || flight.getAvailableSeats() <= 0) {
            return;
        }
        evaluateWaitlistWatches(flight);
    }

    private void evaluateFareDropWatches(Flight flight, BigDecimal previousPrice) {
        List<FlightWatch> activeFareWatches = flightWatchRepository.findByFlightIdAndWatchTypeAndStatus(
                flight.getId(),
                WatchType.FARE_DROP,
                FlightWatchStatus.ACTIVE
        );

        for (FlightWatch watch : activeFareWatches) {
            BigDecimal target = watch.getTargetPrice();
            boolean priceThresholdMet = target == null || flight.getPrice().compareTo(target) <= 0;
            if (!priceThresholdMet) {
                continue;
            }

            BigDecimal baseline = watch.getBaselinePrice() != null ? watch.getBaselinePrice() : previousPrice;
            String message = String.format(
                    "Fare dropped on %s (%s -> %s) from INR %s to INR %s! Departure: %s.",
                    flight.getFlightNumber(),
                    flight.getSourceCode(),
                    flight.getDestinationCode(),
                    baseline.toPlainString(),
                    flight.getPrice().toPlainString(),
                    flight.getDepartureTime().format(DISPLAY_FORMATTER)
            );
            triggerWatchNotification(
                    watch,
                    "FlySmart Fare Drop Alert · " + flight.getFlightNumber()
                            + " (" + flight.getSourceCode() + " -> " + flight.getDestinationCode() + ")",
                    message
            );
        }
    }

    private void evaluateWaitlistWatches(Flight flight) {
        List<FlightWatch> activeWaitlists = flightWatchRepository.findByFlightIdAndWatchTypeAndStatus(
                flight.getId(),
                WatchType.WAITLIST,
                FlightWatchStatus.ACTIVE
        );

        for (FlightWatch watch : activeWaitlists) {
            if (flight.getAvailableSeats() < watch.getRequiredSeats()) {
                continue;
            }

            String message = String.format(
                    "Seats reopened on %s (%s -> %s)! %d seat(s) now available at INR %s. Departure: %s.",
                    flight.getFlightNumber(),
                    flight.getSourceCode(),
                    flight.getDestinationCode(),
                    flight.getAvailableSeats(),
                    flight.getPrice().toPlainString(),
                    flight.getDepartureTime().format(DISPLAY_FORMATTER)
            );
            triggerWatchNotification(
                    watch,
                    "FlySmart Seat Available Alert · " + flight.getFlightNumber()
                            + " (" + flight.getSourceCode() + " -> " + flight.getDestinationCode() + ")",
                    message
            );
        }
    }

    private void triggerWatchNotification(FlightWatch watch, String subject, String message) {
        User watcher = watch.getUser();
        String waLink = deliveryGateway.buildWhatsappLink(watcher.getPhone(), message);

        watch.setStatus(FlightWatchStatus.TRIGGERED);
        watch.setAlertMessage(message);
        watch.setActionUrl(waLink);
        watch.setTriggeredAt(Instant.now());
        flightWatchRepository.save(watch);

        String html = "<div style=\"font-family:Arial,sans-serif;max-width:560px;margin:auto;border:1px solid #E2E8F0;border-radius:10px;padding:20px\">"
                + "<h2 style=\"color:#0B1F3A;margin-top:0\">" + deliveryGateway.escapeHtml(subject) + "</h2>"
                + "<p>Hello " + deliveryGateway.escapeHtml(watcher.getFullName()) + ",</p>"
                + "<p>" + deliveryGateway.escapeHtml(message) + "</p>"
                + "</div>";

        deliveryGateway.sendEmail(watcher.getEmail(), subject, message, html, null, null);
        deliveryGateway.sendWhatsapp(watcher.getPhone(), message, "WATCH-" + watch.getId());
    }

    private User findUserByEmail(String email) {
        return userRepository.findByEmailIgnoreCase(email.trim().toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
    }
}
