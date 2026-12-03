package com.flysmart.service.impl;

import com.flysmart.entity.NotificationStatus;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;

/**
 * Shared leaf gateway for delivering Email (SMTP) and WhatsApp (Twilio / Webhook / wa.me) alerts.
 */
@Component
public class NotificationDeliveryGateway {

    private static final Logger log = LoggerFactory.getLogger(NotificationDeliveryGateway.class);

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

    public NotificationDeliveryGateway(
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

    public NotificationStatus sendEmail(
            String recipient,
            String subject,
            String plainText,
            String htmlBody,
            String attachmentFilename,
            byte[] attachmentBytes
    ) {
        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (!emailEnabled || mailSender == null || mailHost.isBlank()) {
            log.info("Email recorded in preview mode for {} ({})", recipient, subject);
            return NotificationStatus.SIMULATED;
        }

        try {
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, StandardCharsets.UTF_8.name());
            helper.setFrom(mailFrom.isBlank() ? "no-reply@flysmart.app" : mailFrom);
            helper.setTo(recipient);
            helper.setSubject(subject);
            helper.setText(plainText, htmlBody);

            if (attachmentFilename != null && attachmentBytes != null && attachmentBytes.length > 0) {
                helper.addAttachment(attachmentFilename, new ByteArrayResource(attachmentBytes), "application/pdf");
            }

            mailSender.send(mimeMessage);
            return NotificationStatus.SENT;
        } catch (Exception ex) {
            log.warn("Failed sending email to {}: {}", recipient, ex.getMessage());
            return NotificationStatus.FAILED;
        }
    }

    public NotificationStatus sendWhatsapp(String rawPhone, String messageText, String correlationId) {
        String normalizedDigits = normalizeWhatsappDigits(trimToEmpty(rawPhone));
        if (normalizedDigits.isBlank()) {
            return NotificationStatus.READY_LINK;
        }
        if (isTwilioConfigured()) {
            return sendViaTwilio(normalizedDigits, messageText, correlationId);
        }
        if (!whatsappWebhookUrl.isBlank()) {
            return sendViaWebhook(normalizedDigits, messageText, correlationId);
        }
        log.info("WhatsApp alert ready via wa.me link for {} ({})", rawPhone, correlationId);
        return NotificationStatus.READY_LINK;
    }

    public String buildWhatsappLink(String rawPhone, String messageText) {
        String normalizedDigits = normalizeWhatsappDigits(trimToEmpty(rawPhone));
        String encodedText = encodeUrlComponent(messageText);
        if (normalizedDigits.isBlank()) {
            return "https://wa.me/?text=" + encodedText;
        }
        return "https://wa.me/" + normalizedDigits + "?text=" + encodedText;
    }

    public String escapeHtml(String value) {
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

    private NotificationStatus sendViaTwilio(String normalizedDigits, String messageText, String correlationId) {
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
            log.warn("Twilio WhatsApp API returned {} for {}", response.statusCode(), correlationId);
            return NotificationStatus.FAILED;
        } catch (Exception ex) {
            log.warn("Failed sending Twilio WhatsApp alert for {}: {}", correlationId, ex.getMessage());
            return NotificationStatus.FAILED;
        }
    }

    private NotificationStatus sendViaWebhook(String normalizedDigits, String messageText, String correlationId) {
        try {
            String jsonPayload = String.format(
                    "{\"to\":\"+%s\",\"reference\":\"%s\",\"message\":\"%s\"}",
                    normalizedDigits,
                    escapeJson(correlationId),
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
            log.warn("WhatsApp webhook returned {} for {}", response.statusCode(), correlationId);
            return NotificationStatus.FAILED;
        } catch (Exception ex) {
            log.warn("Failed calling WhatsApp webhook for {}: {}", correlationId, ex.getMessage());
            return NotificationStatus.FAILED;
        }
    }

    private boolean isTwilioConfigured() {
        return !twilioAccountSid.isBlank() && !twilioAuthToken.isBlank() && !twilioWhatsappFrom.isBlank();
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
}
