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
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Dispatches and records Email (with PDF boarding pass attachment) and WhatsApp notifications
 * for ticket confirmations and cancellations. Falls back gracefully to audit preview / wa.me links
 * when external SMTP or WhatsApp provider credentials are not configured.
 */
@Service
public class BookingNotificationServiceImpl implements BookingNotificationService {

    private static final Logger log = LoggerFactory.getLogger(BookingNotificationServiceImpl.class);
    private static final DateTimeFormatter DISPLAY_FORMATTER =
            DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a");

    private final BookingNotificationRepository notificationRepository;
    private final BookingRepository bookingRepository;
    private final BookingTransactionalService transactionalService;
    private final BoardingPassPdfService boardingPassPdfService;
    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final HttpClient httpClient;

    private final boolean emailEnabled;
    private final String mailHost;
    private final String mailFrom;
    private final String whatsappWebhookUrl;
    private final String whatsappApiToken;
    private final String twilioAccountSid;
    private final String twilioAuthToken;
    private final String twilioWhatsappFrom;

    public BookingNotificationServiceImpl(
            BookingNotificationRepository notificationRepository,
            BookingRepository bookingRepository,
            BookingTransactionalService transactionalService,
            BoardingPassPdfService boardingPassPdfService,
            ObjectProvider<JavaMailSender> mailSenderProvider,
            @Value("${flysmart.notifications.email.enabled:true}") boolean emailEnabled,
            @Value("${spring.mail.host:}") String mailHost,
            @Value("${flysmart.notifications.email.from:no-reply@flysmart.app}") String mailFrom,
            @Value("${flysmart.notifications.whatsapp.webhook-url:}") String whatsappWebhookUrl,
            @Value("${flysmart.notifications.whatsapp.api-token:}") String whatsappApiToken,
            @Value("${flysmart.notifications.whatsapp.twilio-account-sid:}") String twilioAccountSid,
            @Value("${flysmart.notifications.whatsapp.twilio-auth-token:}") String twilioAuthToken,
            @Value("${flysmart.notifications.whatsapp.twilio-from:}") String twilioWhatsappFrom
    ) {
        this.notificationRepository = notificationRepository;
        this.bookingRepository = bookingRepository;
        this.transactionalService = transactionalService;
        this.boardingPassPdfService = boardingPassPdfService;
        this.mailSenderProvider = mailSenderProvider;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(6))
                .build();
        this.emailEnabled = emailEnabled;
        this.mailHost = trimToEmpty(mailHost);
        this.mailFrom = trimToEmpty(mailFrom);
        this.whatsappWebhookUrl = trimToEmpty(whatsappWebhookUrl);
        this.whatsappApiToken = trimToEmpty(whatsappApiToken);
        this.twilioAccountSid = trimToEmpty(twilioAccountSid);
        this.twilioAuthToken = trimToEmpty(twilioAuthToken);
        this.twilioWhatsappFrom = trimToEmpty(twilioWhatsappFrom);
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
                ? String.format("FlySmart E-Ticket Confirmed · PNR %s (%s → %s)",
                        booking.getPnr(), flight.getSourceCode(), flight.getDestinationCode())
                : String.format("FlySmart Booking Cancelled · PNR %s", booking.getPnr());

        String textPreview = buildEmailTextPreview(booking, confirmed);
        NotificationStatus status;

        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (emailEnabled && mailSender != null && !mailHost.isBlank()) {
            try {
                MimeMessage mimeMessage = mailSender.createMimeMessage();
                MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, StandardCharsets.UTF_8.name());
                helper.setFrom(mailFrom.isBlank() ? "no-reply@flysmart.app" : mailFrom);
                helper.setTo(recipient);
                helper.setSubject(subject);
                helper.setText(textPreview, buildEmailHtmlBody(booking, confirmed));

                if (confirmed) {
                    byte[] pdfBytes = boardingPassPdfService.generate(booking);
                    helper.addAttachment(
                            "FlySmart-Ticket-" + booking.getPnr() + ".pdf",
                            new ByteArrayResource(pdfBytes),
                            "application/pdf"
                    );
                }

                mailSender.send(mimeMessage);
                status = NotificationStatus.SENT;
            } catch (Exception ex) {
                log.warn("Failed sending Email notification for PNR {}: {}", booking.getPnr(), ex.getMessage());
                status = NotificationStatus.FAILED;
            }
        } else {
            log.info("Email notification recorded in preview mode for PNR {} -> {}", booking.getPnr(), recipient);
            status = NotificationStatus.SIMULATED;
        }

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
        String rawPhone = trimToEmpty(user.getPhone());
        String normalizedDigits = normalizeWhatsappDigits(rawPhone);
        String recipientLabel = rawPhone.isBlank() ? "WhatsApp Share Link" : rawPhone;
        String subject = confirmed
                ? String.format("WhatsApp E-Ticket Alert · %s", booking.getPnr())
                : String.format("WhatsApp Cancellation Alert · %s", booking.getPnr());

        String messageText = buildWhatsappMessage(booking, confirmed);
        String waDeepLink = buildWaMeLink(normalizedDigits, messageText);
        NotificationStatus status = NotificationStatus.READY_LINK;

        if (!normalizedDigits.isBlank() && isTwilioConfigured()) {
            status = sendViaTwilio(normalizedDigits, messageText, booking.getPnr());
        } else if (!normalizedDigits.isBlank() && !whatsappWebhookUrl.isBlank()) {
            status = sendViaWebhook(normalizedDigits, messageText, booking.getPnr());
        } else {
            log.info("WhatsApp notification prepared with instant wa.me link for PNR {} -> {}",
                    booking.getPnr(), recipientLabel);
        }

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

    private NotificationStatus sendViaTwilio(String normalizedDigits, String messageText, String pnr) {
        try {
            String fromAddress = twilioWhatsappFrom.startsWith("whatsapp:")
                    ? twilioWhatsappFrom
                    : "whatsapp:" + twilioWhatsappFrom;
            String toAddress = "whatsapp:+" + normalizedDigits;
            String formBody = "From=" + encodeUrlComponent(fromAddress)
                    + "&To=" + encodeUrlComponent(toAddress)
                    + "&Body=" + encodeUrlComponent(messageText);

            String basicAuth = Base64.getEncoder().encodeToString(
                    (twilioAccountSid + ":" + twilioAuthToken).getBytes(StandardCharsets.UTF_8)
            );
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.twilio.com/2010-04-01/Accounts/" + twilioAccountSid + "/Messages.json"))
                    .timeout(Duration.ofSeconds(8))
                    .header("Authorization", "Basic " + basicAuth)
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(formBody))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                return NotificationStatus.SENT;
            }
            log.warn("Twilio WhatsApp API returned {} for PNR {}", response.statusCode(), pnr);
            return NotificationStatus.FAILED;
        } catch (Exception ex) {
            log.warn("Failed sending Twilio WhatsApp notification for PNR {}: {}", pnr, ex.getMessage());
            return NotificationStatus.FAILED;
        }
    }

    private NotificationStatus sendViaWebhook(String normalizedDigits, String messageText, String pnr) {
        try {
            String jsonPayload = String.format(
                    "{\"to\":\"+%s\",\"pnr\":\"%s\",\"message\":\"%s\"}",
                    normalizedDigits,
                    escapeJson(pnr),
                    escapeJson(messageText)
            );
            HttpRequest.Builder builder = HttpRequest.newBuilder()
                    .uri(URI.create(whatsappWebhookUrl))
                    .timeout(Duration.ofSeconds(8))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(jsonPayload));
            if (!whatsappApiToken.isBlank()) {
                builder.header("Authorization", "Bearer " + whatsappApiToken);
            }
            HttpResponse<String> response = httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                return NotificationStatus.SENT;
            }
            log.warn("WhatsApp webhook returned {} for PNR {}", response.statusCode(), pnr);
            return NotificationStatus.FAILED;
        } catch (Exception ex) {
            log.warn("Failed calling WhatsApp webhook for PNR {}: {}", pnr, ex.getMessage());
            return NotificationStatus.FAILED;
        }
    }

    private Booking findBookingWithDetails(Long bookingId) {
        return bookingRepository.findWithDetailsById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with id: " + bookingId));
    }

    private boolean isTwilioConfigured() {
        return !twilioAccountSid.isBlank() && !twilioAuthToken.isBlank() && !twilioWhatsappFrom.isBlank();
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
                + "<p style=\"margin:6px 0 0;color:#CBD5E1\">PNR: <strong>" + escapeHtml(booking.getPnr()) + "</strong></p>"
                + "</div>"
                + "<div style=\"padding:20px 22px;color:#0F172A\">"
                + "<p>Hello " + escapeHtml(user.getFullName()) + ",</p>"
                + "<div style=\"background:#F8FAFC;border-left:4px solid " + accent + ";padding:12px 14px;margin:14px 0\">"
                + "<strong>" + escapeHtml(flight.getAirlineName()) + " · " + escapeHtml(flight.getFlightNumber()) + "</strong><br/>"
                + escapeHtml(flight.getSourceCode()) + " (" + escapeHtml(flight.getSourceCity()) + ") &rarr; "
                + escapeHtml(flight.getDestinationCode()) + " (" + escapeHtml(flight.getDestinationCity()) + ")<br/>"
                + "Departure: " + escapeHtml(flight.getDepartureTime().format(DISPLAY_FORMATTER)) + "<br/>"
                + "Arrival: " + escapeHtml(flight.getArrivalTime().format(DISPLAY_FORMATTER)) + "<br/>"
                + "Total Amount: INR " + escapeHtml(booking.getTotalAmount().toPlainString())
                + "</div>"
                + "<h3 style=\"font-size:15px;margin-bottom:8px\">Passengers</h3>"
                + "<ul style=\"padding-left:18px;margin-top:0\">" + passengerRows + "</ul>"
                + "</div></div>";
    }

    private String renderPassengerHtmlItem(Passenger p) {
        String seat = p.getSeatNumber() != null ? p.getSeatNumber() : "TBD";
        return "<li>" + escapeHtml(p.getFullName()) + " (Age " + p.getAge() + ") — Seat <strong>"
                + escapeHtml(seat) + "</strong></li>";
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

    private String buildWaMeLink(String normalizedDigits, String messageText) {
        String encodedText = encodeUrlComponent(messageText);
        if (normalizedDigits.isBlank()) {
            return "https://wa.me/?text=" + encodedText;
        }
        return "https://wa.me/" + normalizedDigits + "?text=" + encodedText;
    }

    private String normalizeWhatsappDigits(String phone) {
        String digits = phone.replaceAll("[^0-9]", "");
        if (digits.length() == 10) {
            return "91" + digits;
        }
        return digits;
    }

    private String encodeUrlComponent(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private String escapeHtml(String value) {
        if (value == null) {
            return "";
        }
        return value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private String escapeJson(String value) {
        if (value == null) {
            return "";
        }
        return value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "");
    }

    private String trimToEmpty(String value) {
        return value == null ? "" : value.trim();
    }

    private String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength - 3) + "...";
    }
}
