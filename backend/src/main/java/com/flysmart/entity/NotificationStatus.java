package com.flysmart.entity;

/**
 * Delivery outcome recorded for each booking notification attempt.
 */
public enum NotificationStatus {
    SENT,
    SIMULATED,
    READY_LINK,
    FAILED
}
