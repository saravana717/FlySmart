package com.flysmart.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * Persisted Email and WhatsApp notification audit record linked to a booking.
 */
@Entity
@Table(name = "booking_notifications")
public class BookingNotification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "booking_id", nullable = false)
    private Booking booking;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NotificationChannel channel;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NotificationStatus status;

    @Column(nullable = false, length = 160)
    private String recipient;

    @Column(nullable = false, length = 200)
    private String subject;

    @Column(name = "message_preview", nullable = false, length = 2000)
    private String messagePreview;

    @Column(name = "action_url", length = 1500)
    private String actionUrl;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected BookingNotification() {
    }

    public BookingNotification(
            Booking booking,
            NotificationChannel channel,
            NotificationStatus status,
            String recipient,
            String subject,
            String messagePreview,
            String actionUrl
    ) {
        this.booking = booking;
        this.channel = channel;
        this.status = status;
        this.recipient = recipient;
        this.subject = subject;
        this.messagePreview = messagePreview;
        this.actionUrl = actionUrl;
    }

    @PrePersist
    protected void onCreate() {
        this.createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Booking getBooking() {
        return booking;
    }

    public NotificationChannel getChannel() {
        return channel;
    }

    public NotificationStatus getStatus() {
        return status;
    }

    public String getRecipient() {
        return recipient;
    }

    public String getSubject() {
        return subject;
    }

    public String getMessagePreview() {
        return messagePreview;
    }

    public String getActionUrl() {
        return actionUrl;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
