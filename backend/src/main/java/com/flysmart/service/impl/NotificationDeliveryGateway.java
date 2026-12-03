package com.flysmart.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Shared leaf gateway for delivering Email (Brevo/Resend HTTPS API or SMTP) and
 * WhatsApp (Twilio / Meta Cloud API / Webhook / wa.me) alerts.
 */
@Component
public class NotificationDeliveryGateway {

    private static final Logger log = LoggerFactory.getLogger(NotificationDeliveryGateway.class);

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final boolean emailEnabled;
    private final String mailHost;
    private final String mailFrom;
    private final String resendApiKey;
    private final String brevoApiKey;
    private final String whatsappWebhookUrl;
    private final String whatsappApiToken;
    private final String metaWhatsappPhoneNumberId;
    private final String twilioAccountSid;
    private final String twilioAuthToken;
    private final String twilioWhatsappFrom;

    public NotificationDeliveryGateway(
            ObjectProvider<JavaMailSender> mailSenderProvider,
            ObjectMapper objectMapper,
            @Value("${flysmart.notifications.email.enabled:true}") boolean emailEnabled,
            @Value("${spring.mail.host:}") String mailHost,
            @Value("${flysmart.notifications.email.from:no-reply@flysmart.app}") String mailFrom,
            @Value("${flysmart.notifications.email.resend-api-key:}") String resendApiKey,
            @Value("${flysmart.notifications.email.brevo-api-key:}") String brevoApiKey,
            @Value("${flysmart.notifications.whatsapp.webhook-url:}") String whatsappWebhookUrl,
            @Value("${flysmart.notifications.whatsapp.api-token:}") String whatsappApiToken,
            @Value("${flysmart.notifications.whatsapp.meta-phone-number-id:}") String metaWhatsappPhoneNumberId,
            @Value("${flysmart.notifications.whatsapp.twilio-account-sid:}") String twilioAccountSid,
            @Value("${flysmart.notifications.whatsapp.twilio-auth-token:}") String twilioAuthToken,
            @Value("${flysmart.notifications.whatsapp.twilio-from:}") String twilioWhatsappFrom
    ) {
        this.mailSenderProvider = mailSenderProvider;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(6))
                .build();
        this.emailEnabled = emailEnabled;
        this.mailHost = trimToEmpty(mailHost);
        this.mailFrom = trimToEmpty(mailFrom);
        this.resendApiKey = trimToEmpty(resendApiKey);
        this.brevoApiKey = trimToEmpty(brevoApiKey);
        this.whatsappWebhookUrl = trimToEmpty(whatsappWebhookUrl);
        this.whatsappApiToken = trimToEmpty(whatsappApiToken);
        this.metaWhatsappPhoneNumberId = trimToEmpty(metaWhatsappPhoneNumberId);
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
        if (!emailEnabled) {
            return NotificationStatus.SIMULATED;
        }
        if (!brevoApiKey.isBlank()) {
            return sendEmailViaBrevo(recipient, subject, plainText, htmlBody, attachmentFilename, attachmentBytes);
        }
        if (!resendApiKey.isBlank()) {
            return sendEmailViaResend(recipient, subject, plainText, htmlBody, attachmentFilename, attachmentBytes);
        }

        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null || mailHost.isBlank()) {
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
            log.warn("Failed sending SMTP email to {}: {}", recipient, ex.getMessage());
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
        if (!metaWhatsappPhoneNumberId.isBlank() && !whatsappApiToken.isBlank()) {
            return sendViaMetaCloudApi(normalizedDigits, messageText, correlationId);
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

    private NotificationStatus sendEmailViaBrevo(
            String recipient,
            String subject,
            String plainText,
            String htmlBody,
            String attachmentFilename,
            byte[] attachmentBytes
    ) {
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("sender", Map.of(
                    "name", "FlySmart Airways",
                    "email", mailFrom.isBlank() ? "no-reply@flysmart.app" : mailFrom
            ));
            payload.put("to", List.of(Map.of("email", recipient)));
            payload.put("subject", subject);
            payload.put("htmlContent", htmlBody);
            payload.put("textContent", plainText);

            if (attachmentFilename != null && attachmentBytes != null && attachmentBytes.length > 0) {
                payload.put("attachment", List.of(Map.of(
                        "name", attachmentFilename,
                        "content", Base64.getEncoder().encodeToString(attachmentBytes)
                )));
            }

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.brevo.com/v3/smtp/email"))
                    .timeout(Duration.ofSeconds(10))
                    .header("api-key", brevoApiKey)
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload)))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                return NotificationStatus.SENT;
            }
            log.warn("Brevo Email API returned {} for {}: {}", response.statusCode(), recipient, response.body());
            return NotificationStatus.FAILED;
        } catch (Exception ex) {
            log.warn("Failed sending Brevo email to {}: {}", recipient, ex.getMessage());
            return NotificationStatus.FAILED;
        }
    }

    private NotificationStatus sendEmailViaResend(
            String recipient,
            String subject,
            String plainText,
            String htmlBody,
            String attachmentFilename,
            byte[] attachmentBytes
    ) {
        try {
            String fromAddress = mailFrom.isBlank() ? "FlySmart <onboarding@resend.dev>" : mailFrom;
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("from", fromAddress);
            payload.put("to", List.of(recipient));
            payload.put("subject", subject);
            payload.put("html", htmlBody);
            payload.put("text", plainText);

            if (attachmentFilename != null && attachmentBytes != null && attachmentBytes.length > 0) {
                payload.put("attachments", List.of(Map.of(
                        "filename", attachmentFilename,
                        "content", Base64.getEncoder().encodeToString(attachmentBytes)
                )));
            }

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.resend.com/emails"))
                    .timeout(Duration.ofSeconds(10))
                    .header("Authorization", "Bearer " + resendApiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload)))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                return NotificationStatus.SENT;
            }
            log.warn("Resend Email API returned {} for {}: {}", response.statusCode(), recipient, response.body());
            return NotificationStatus.FAILED;
        } catch (Exception ex) {
            log.warn("Failed sending Resend email to {}: {}", recipient, ex.getMessage());
            return NotificationStatus.FAILED;
        }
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

    private NotificationStatus sendViaMetaCloudApi(String normalizedDigits, String messageText, String correlationId) {
        try {
            Map<String, Object> payload = Map.of(
                    "messaging_product", "whatsapp",
                    "to", normalizedDigits,
                    "type", "text",
                    "text", Map.of("body", messageText)
            );
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("https://graph.facebook.com/v21.0/" + metaWhatsappPhoneNumberId + "/messages"))
                    .timeout(Duration.ofSeconds(8))
                    .header("Authorization", "Bearer " + whatsappApiToken)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload)))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                return NotificationStatus.SENT;
            }
            log.warn("Meta WhatsApp API returned {} for {}", response.statusCode(), correlationId);
            return NotificationStatus.FAILED;
        } catch (Exception ex) {
            log.warn("Failed sending Meta WhatsApp alert for {}: {}", correlationId, ex.getMessage());
            return NotificationStatus.FAILED;
        }
    }

    private NotificationStatus sendViaWebhook(String normalizedDigits, String messageText, String correlationId) {
        try {
            Map<String, Object> payload = Map.of(
                    "to", "+" + normalizedDigits,
                    "reference", correlationId,
                    "message", messageText
            );
            HttpRequest.Builder builder = HttpRequest.newBuilder()
                    .uri(URI.create(whatsappWebhookUrl))
                    .timeout(Duration.ofSeconds(8))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload)));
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

    private String trimToEmpty(String value) {
        return value == null ? "" : value.trim();
    }
}
