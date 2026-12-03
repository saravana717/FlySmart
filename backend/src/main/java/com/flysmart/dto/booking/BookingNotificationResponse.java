package com.flysmart.dto.booking;

import com.flysmart.entity.BookingNotification;
import com.flysmart.entity.NotificationChannel;
import com.flysmart.entity.NotificationStatus;

import java.time.Instant;

/**
 * Public notification status receipt returned for Email and WhatsApp booking alerts.
 */
public record BookingNotificationResponse(
        Long id,
        NotificationChannel channel,
        NotificationStatus status,
        String recipient,
        String subject,
        String messagePreview,
        String actionUrl,
        Instant createdAt
) {
    public static BookingNotificationResponse from(BookingNotification notification) {
        return new BookingNotificationResponse(
                notification.getId(),
                notification.getChannel(),
                notification.getStatus(),
                notification.getRecipient(),
                notification.getSubject(),
                notification.getMessagePreview(),
                notification.getActionUrl(),
                notification.getCreatedAt()
        );
    }
}
