package com.flysmart.service.impl;

import com.flysmart.dto.booking.BookingNotificationResponse;
import com.flysmart.entity.Booking;
import com.flysmart.entity.BookingNotification;
import com.flysmart.entity.BookingStatus;
import com.flysmart.entity.Flight;
import com.flysmart.entity.NotificationChannel;
import com.flysmart.entity.NotificationStatus;
import com.flysmart.entity.Passenger;
import com.flysmart.entity.User;
import com.flysmart.exception.ResourceNotFoundException;
import com.flysmart.repository.BookingNotificationRepository;
import com.flysmart.repository.BookingRepository;
import com.flysmart.service.BookingNotificationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Dispatches and records Email (with PDF boarding pass attachment) and WhatsApp notifications
 * for ticket confirmations and cancellations.
 */
@Service
public class BookingNotificationServiceImpl implements BookingNotificationService {

    private static final DateTimeFormatter DISPLAY_FORMATTER =
            DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a");

    private final BookingNotificationRepository notificationRepository;
    private final BookingRepository bookingRepository;
    private final BookingTransactionalService transactionalService;
    private final BoardingPassPdfService boardingPassPdfService;
    private final NotificationDeliveryGateway deliveryGateway;

    public BookingNotificationServiceImpl(
            BookingNotificationRepository notificationRepository,
            BookingRepository bookingRepository,
            BookingTransactionalService transactionalService,
            BoardingPassPdfService boardingPassPdfService,
            NotificationDeliveryGateway deliveryGateway
    ) {
        this.notificationRepository = notificationRepository;
        this.bookingRepository = bookingRepository;
        this.transactionalService = transactionalService;
        this.boardingPassPdfService = boardingPassPdfService;
        this.deliveryGateway = deliveryGateway;
    }

    @Override
    @Transactional
    public void sendBookingConfirmedNotifications(Long bookingId) {
        Booking booking = findBookingWithDetails(bookingId);
        dispatchEmailNotification(booking, true);
        dispatchWhatsappNotification(booking, true);
    }

    @Override
    @Transactional
    public void sendBookingCancelledNotifications(Long bookingId) {
        Booking booking = findBookingWithDetails(bookingId);
        dispatchEmailNotification(booking, false);
        dispatchWhatsappNotification(booking, false);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BookingNotificationResponse> getNotificationsForBooking(String userEmail, String pnr) {
        User caller = transactionalService.findUserByEmail(userEmail);
        Booking booking = transactionalService.findBookingByPnr(pnr);
        transactionalService.verifyAccess(caller, booking);

        return notificationRepository.findByBookingIdOrderByCreatedAtDesc(booking.getId()).stream()
                .map(BookingNotificationResponse::from)
                .toList();
    }

    @Override
    @Transactional
    public List<BookingNotificationResponse> resendNotifications(String userEmail, String pnr) {
        User caller = transactionalService.findUserByEmail(userEmail);
        Booking booking = transactionalService.findBookingByPnr(pnr);
        transactionalService.verifyAccess(caller, booking);

        boolean confirmed = booking.getStatus() == BookingStatus.CONFIRMED;
        dispatchEmailNotification(booking, confirmed);
        dispatchWhatsappNotification(booking, confirmed);

        return notificationRepository.findByBookingIdOrderByCreatedAtDesc(booking.getId()).stream()
                .map(BookingNotificationResponse::from)
                .toList();
    }

    private void dispatchEmailNotification(Booking booking, boolean confirmed) {
        User user = booking.getUser();
        Flight flight = booking.getFlight();
        String recipient = user.getEmail();
        String subject = confirmed
                ? String.format("FlySmart E-Ticket Confirmed · PNR %s (%s -> %s)",
                        booking.getPnr(), flight.getSourceCode(), flight.getDestinationCode())
                : String.format("FlySmart Booking Cancelled · PNR %s", booking.getPnr());

        String textPreview = buildEmailTextPreview(booking, confirmed);
        String htmlBody = buildEmailHtmlBody(booking, confirmed);

        String attachmentFilename = null;
        byte[] attachmentBytes = null;
        if (confirmed) {
            attachmentFilename = "FlySmart-Ticket-" + booking.getPnr() + ".pdf";
            attachmentBytes = boardingPassPdfService.generate(booking);
        }

        NotificationStatus status = deliveryGateway.sendEmail(
                recipient, subject, textPreview, htmlBody, attachmentFilename, attachmentBytes
        );

        notificationRepository.save(new BookingNotification(
                booking,
                NotificationChannel.EMAIL,
                status,
                recipient,
                subject,
                truncate(textPreview, 2000),
                null
        ));
    }

    private void dispatchWhatsappNotification(Booking booking, boolean confirmed) {
        User user = booking.getUser();
        String rawPhone = user.getPhone() == null ? "" : user.getPhone().trim();
        String recipientLabel = rawPhone.isBlank() ? "WhatsApp Share Link" : rawPhone;
        String subject = confirmed
                ? String.format("WhatsApp E-Ticket Alert · %s", booking.getPnr())
                : String.format("WhatsApp Cancellation Alert · %s", booking.getPnr());

        String messageText = buildWhatsappMessage(booking, confirmed);
        String waDeepLink = deliveryGateway.buildWhatsappLink(rawPhone, messageText);
        NotificationStatus status = deliveryGateway.sendWhatsapp(rawPhone, messageText, booking.getPnr());

        notificationRepository.save(new BookingNotification(
                booking,
                NotificationChannel.WHATSAPP,
                status,
                recipientLabel,
                subject,
                truncate(messageText, 2000),
                truncate(waDeepLink, 1500)
        ));
    }

    private Booking findBookingWithDetails(Long bookingId) {
        return bookingRepository.findWithDetailsById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with id: " + bookingId));
    }

    private String buildEmailTextPreview(Booking booking, boolean confirmed) {
        Flight flight = booking.getFlight();
        User user = booking.getUser();
        String passengerSummary = booking.getPassengers().stream()
                .map(p -> String.format("- %s (Age %d, Seat %s)", p.getFullName(), p.getAge(),
                        p.getSeatNumber() != null ? p.getSeatNumber() : "TBD"))
                .collect(Collectors.joining("\n"));

        if (confirmed) {
            return String.format(
                    "Hello %s,\n\nYour FlySmart reservation is CONFIRMED!\nPNR: %s\nFlight: %s (%s)\nRoute: %s (%s) -> %s (%s)\nDeparture: %s\nArrival: %s\nTotal Paid: INR %s\n\nPassengers:\n%s\n\nYour PDF boarding pass is ready to download.",
                    user.getFullName(),
                    booking.getPnr(),
                    flight.getFlightNumber(),
                    flight.getAirlineName(),
                    flight.getSourceCode(),
                    flight.getSourceCity(),
                    flight.getDestinationCode(),
                    flight.getDestinationCity(),
                    flight.getDepartureTime().format(DISPLAY_FORMATTER),
                    flight.getArrivalTime().format(DISPLAY_FORMATTER),
                    booking.getTotalAmount().toPlainString(),
                    passengerSummary
            );
        }

        return String.format(
                "Hello %s,\n\nYour FlySmart booking %s for flight %s (%s -> %s) has been CANCELLED and seats have been released.",
                user.getFullName(),
                booking.getPnr(),
                flight.getFlightNumber(),
                flight.getSourceCode(),
                flight.getDestinationCode()
        );
    }

    private String buildEmailHtmlBody(Booking booking, boolean confirmed) {
        Flight flight = booking.getFlight();
        User user = booking.getUser();
        String passengerRows = booking.getPassengers().stream()
                .map(this::renderPassengerHtmlItem)
                .collect(Collectors.joining());

        String statusHeadline = confirmed ? "Reservation Confirmed" : "Reservation Cancelled";
        String accent = confirmed ? "#0284C7" : "#DC2626";

        return "<div style=\"font-family:Arial,sans-serif;max-width:600px;margin:auto;border:1px solid #E2E8F0;border-radius:10px;overflow:hidden\">"
                + "<div style=\"background:#0B1F3A;color:#FFFFFF;padding:18px 22px\">"
                + "<h2 style=\"margin:0;font-size:20px\">FlySmart · " + statusHeadline + "</h2>"
                + "<p style=\"margin:6px 0 0;color:#CBD5E1\">PNR: <strong>" + deliveryGateway.escapeHtml(booking.getPnr()) + "</strong></p>"
                + "</div>"
                + "<div style=\"padding:20px 22px;color:#0F172A\">"
                + "<p>Hello " + deliveryGateway.escapeHtml(user.getFullName()) + ",</p>"
                + "<div style=\"background:#F8FAFC;border-left:4px solid " + accent + ";padding:12px 14px;margin:14px 0\">"
                + "<strong>" + deliveryGateway.escapeHtml(flight.getAirlineName()) + " · "
                + deliveryGateway.escapeHtml(flight.getFlightNumber()) + "</strong><br/>"
                + deliveryGateway.escapeHtml(flight.getSourceCode()) + " (" + deliveryGateway.escapeHtml(flight.getSourceCity()) + ") &rarr; "
                + deliveryGateway.escapeHtml(flight.getDestinationCode()) + " (" + deliveryGateway.escapeHtml(flight.getDestinationCity()) + ")<br/>"
                + "Departure: " + deliveryGateway.escapeHtml(flight.getDepartureTime().format(DISPLAY_FORMATTER)) + "<br/>"
                + "Arrival: " + deliveryGateway.escapeHtml(flight.getArrivalTime().format(DISPLAY_FORMATTER)) + "<br/>"
                + "Total Amount: INR " + deliveryGateway.escapeHtml(booking.getTotalAmount().toPlainString())
                + "</div>"
                + "<h3 style=\"font-size:15px;margin-bottom:8px\">Passengers</h3>"
                + "<ul style=\"padding-left:18px;margin-top:0\">" + passengerRows + "</ul>"
                + "</div></div>";
    }

    private String renderPassengerHtmlItem(Passenger p) {
        String seat = p.getSeatNumber() != null ? p.getSeatNumber() : "TBD";
        return "<li>" + deliveryGateway.escapeHtml(p.getFullName()) + " (Age " + p.getAge() + ") — Seat <strong>"
                + deliveryGateway.escapeHtml(seat) + "</strong></li>";
    }

    private String buildWhatsappMessage(Booking booking, boolean confirmed) {
        Flight flight = booking.getFlight();
        String seats = booking.getPassengers().stream()
                .map(p -> p.getFullName() + " [" + (p.getSeatNumber() != null ? p.getSeatNumber() : "TBD") + "]")
                .collect(Collectors.joining(", "));

        if (confirmed) {
            return String.format(
                    "FlySmart Ticket Confirmed! PNR: %s | Flight: %s (%s -> %s) | Dep: %s | Passengers: %s | Total: INR %s",
                    booking.getPnr(),
                    flight.getFlightNumber(),
                    flight.getSourceCode(),
                    flight.getDestinationCode(),
                    flight.getDepartureTime().format(DISPLAY_FORMATTER),
                    seats,
                    booking.getTotalAmount().toPlainString()
            );
        }

        return String.format(
                "FlySmart Alert: Booking PNR %s (%s %s -> %s) has been CANCELLED.",
                booking.getPnr(),
                flight.getFlightNumber(),
                flight.getSourceCode(),
                flight.getDestinationCode()
        );
    }

    private String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength - 3) + "...";
    }
}
