package com.flysmart.controller;

import com.flysmart.dto.booking.BookingNotificationResponse;
import com.flysmart.dto.booking.BookingResponse;
import com.flysmart.dto.booking.CreateBookingRequest;
import com.flysmart.service.BookingNotificationService;
import com.flysmart.service.BookingService;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Locale;

/**
 * Authenticated endpoints for creating flight bookings, viewing history, downloading tickets, and cancelling.
 */
@RestController
@RequestMapping("/api/v1/bookings")
public class BookingController {

    private final BookingService bookingService;
    private final BookingNotificationService bookingNotificationService;

    public BookingController(
            BookingService bookingService,
            BookingNotificationService bookingNotificationService
    ) {
        this.bookingService = bookingService;
        this.bookingNotificationService = bookingNotificationService;
    }

    @PostMapping
    public ResponseEntity<BookingResponse> createBooking(
            Authentication authentication,
            @Valid @RequestBody CreateBookingRequest request
    ) {
        BookingResponse response = bookingService.createBooking(authentication.getName(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/my")
    public ResponseEntity<List<BookingResponse>> getMyBookings(Authentication authentication) {
        return ResponseEntity.ok(bookingService.getMyBookings(authentication.getName()));
    }

    @GetMapping("/{pnr}")
    public ResponseEntity<BookingResponse> getBookingByPnr(
            Authentication authentication,
            @PathVariable String pnr
    ) {
        return ResponseEntity.ok(bookingService.getBookingByPnr(authentication.getName(), pnr));
    }

    @GetMapping(value = "/{pnr}/ticket.pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> downloadBoardingPass(
            Authentication authentication,
            @PathVariable String pnr
    ) {
        byte[] pdfBytes = bookingService.generateBoardingPassPdf(authentication.getName(), pnr);
        String filename = "FlySmart-Ticket-" + pnr.trim().toUpperCase(Locale.ROOT) + ".pdf";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDisposition(ContentDisposition.attachment().filename(filename).build());
        return ResponseEntity.ok().headers(headers).body(pdfBytes);
    }

    @PatchMapping("/{pnr}/cancel")
    public ResponseEntity<BookingResponse> cancelBooking(
            Authentication authentication,
            @PathVariable String pnr
    ) {
        return ResponseEntity.ok(bookingService.cancelBooking(authentication.getName(), pnr));
    }

    @GetMapping("/{pnr}/notifications")
    public ResponseEntity<List<BookingNotificationResponse>> getBookingNotifications(
            Authentication authentication,
            @PathVariable String pnr
    ) {
        return ResponseEntity.ok(
                bookingNotificationService.getNotificationsForBooking(authentication.getName(), pnr)
        );
    }

    @PostMapping("/{pnr}/notifications/resend")
    public ResponseEntity<List<BookingNotificationResponse>> resendBookingNotifications(
            Authentication authentication,
            @PathVariable String pnr
    ) {
        return ResponseEntity.ok(
                bookingNotificationService.resendNotifications(authentication.getName(), pnr)
        );
    }
}
