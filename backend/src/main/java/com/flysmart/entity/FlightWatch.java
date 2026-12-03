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

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Traveler subscription for fare-drop alerts or sold-out flight seat waitlist notifications.
 */
@Entity
@Table(name = "flight_watches")
public class FlightWatch {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "flight_id", nullable = false)
    private Flight flight;

    @Enumerated(EnumType.STRING)
    @Column(name = "watch_type", nullable = false, length = 20)
    private WatchType watchType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private FlightWatchStatus status = FlightWatchStatus.ACTIVE;

    @Column(name = "baseline_price", nullable = false, precision = 10, scale = 2)
    private BigDecimal baselinePrice;

    @Column(name = "target_price", precision = 10, scale = 2)
    private BigDecimal targetPrice;

    @Column(name = "required_seats", nullable = false)
    private int requiredSeats = 1;

    @Column(name = "alert_message", length = 500)
    private String alertMessage;

    @Column(name = "action_url", length = 1500)
    private String actionUrl;

    @Column(name = "triggered_at")
    private Instant triggeredAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected FlightWatch() {
    }

    public FlightWatch(
            User user,
            Flight flight,
            WatchType watchType,
            BigDecimal baselinePrice,
            BigDecimal targetPrice,
            int requiredSeats
    ) {
        this.user = user;
        this.flight = flight;
        this.watchType = watchType;
        this.status = FlightWatchStatus.ACTIVE;
        this.baselinePrice = baselinePrice;
        this.targetPrice = targetPrice;
        this.requiredSeats = requiredSeats;
    }

    @PrePersist
    protected void onCreate() {
        this.createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public Flight getFlight() {
        return flight;
    }

    public WatchType getWatchType() {
        return watchType;
    }

    public FlightWatchStatus getStatus() {
        return status;
    }

    public void setStatus(FlightWatchStatus status) {
        this.status = status;
    }

    public BigDecimal getBaselinePrice() {
        return baselinePrice;
    }

    public BigDecimal getTargetPrice() {
        return targetPrice;
    }

    public void setTargetPrice(BigDecimal targetPrice) {
        this.targetPrice = targetPrice;
    }

    public int getRequiredSeats() {
        return requiredSeats;
    }

    public void setRequiredSeats(int requiredSeats) {
        this.requiredSeats = requiredSeats;
    }

    public String getAlertMessage() {
        return alertMessage;
    }

    public void setAlertMessage(String alertMessage) {
        this.alertMessage = alertMessage;
    }

    public String getActionUrl() {
        return actionUrl;
    }

    public void setActionUrl(String actionUrl) {
        this.actionUrl = actionUrl;
    }

    public Instant getTriggeredAt() {
        return triggeredAt;
    }

    public void setTriggeredAt(Instant triggeredAt) {
        this.triggeredAt = triggeredAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
