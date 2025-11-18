package com.adityachandel.booklore.service.webhook;

import com.adityachandel.booklore.model.dto.Book;
import com.adityachandel.booklore.model.dto.webhook.WebhookPayload;
import com.adityachandel.booklore.model.entity.WebhookConfigurationEntity;
import com.adityachandel.booklore.model.entity.WebhookDeliveryLogEntity;
import com.adityachandel.booklore.model.enums.WebhookEventType;
import com.adityachandel.booklore.repository.WebhookConfigurationRepository;
import com.adityachandel.booklore.repository.WebhookDeliveryLogRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.*;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;

@Slf4j
@AllArgsConstructor
@Service
public class WebhookDeliveryService {

    private final WebhookConfigurationRepository webhookConfigurationRepository;
    private final WebhookDeliveryLogRepository webhookDeliveryLogRepository;
    private final ObjectMapper objectMapper;

    @Async
    public void deliverWebhook(WebhookEventType eventType, Book book) {
        List<WebhookConfigurationEntity> webhooks = webhookConfigurationRepository
                .findByEventTypeAndEnabledTrue(eventType);

        for (WebhookConfigurationEntity webhook : webhooks) {
            deliverWebhookWithRetry(webhook, eventType, book);
        }
    }

    private void deliverWebhookWithRetry(WebhookConfigurationEntity webhook, WebhookEventType eventType, Book book) {
        int maxRetries = webhook.getRetryCount() != null ? webhook.getRetryCount() : 3;
        int attempt = 0;
        boolean success = false;
        String payload = null;
        Integer statusCode = null;
        String responseBody = null;
        String errorMessage = null;

        try {
            // Build webhook payload
            WebhookPayload webhookPayload = WebhookPayload.builder()
                    .eventType(eventType.getEventName())
                    .timestamp(Instant.now())
                    .book(book)
                    .metadata(WebhookPayload.WebhookMetadata.builder()
                            .webhookId(String.valueOf(webhook.getId()))
                            .webhookName(webhook.getName())
                            .deliveryAttempt(1L)
                            .build())
                    .build();

            payload = objectMapper.writeValueAsString(webhookPayload);

            // Retry loop
            while (attempt < maxRetries && !success) {
                attempt++;

                // Update attempt count in payload
                webhookPayload.getMetadata().setDeliveryAttempt((long) attempt);
                payload = objectMapper.writeValueAsString(webhookPayload);

                try {
                    // Build HTTP headers
                    HttpHeaders headers = new HttpHeaders();
                    headers.setContentType(MediaType.APPLICATION_JSON);

                    // Add custom headers
                    if (webhook.getHeaders() != null && !webhook.getHeaders().isEmpty()) {
                        Map<String, String> customHeaders = parseHeaders(webhook.getHeaders());
                        customHeaders.forEach(headers::add);
                    }

                    // Add signature header if secret is configured
                    if (webhook.getSecret() != null && !webhook.getSecret().isEmpty()) {
                        String signature = generateSignature(payload, webhook.getSecret());
                        headers.add("X-Webhook-Signature", signature);
                    }

                    // Send webhook
                    int timeoutSeconds = webhook.getTimeoutSeconds() != null ? webhook.getTimeoutSeconds() : 30;

                    RestClient restClient = RestClient.builder()
                            .requestFactory(new org.springframework.http.client.SimpleClientHttpRequestFactory())
                            .build();

                    ResponseEntity<String> response = restClient.post()
                            .uri(webhook.getUrl())
                            .headers(h -> h.addAll(headers))
                            .body(payload)
                            .retrieve()
                            .toEntity(String.class);

                    statusCode = response.getStatusCode().value();
                    responseBody = response.getBody();

                    if (response.getStatusCode().is2xxSuccessful()) {
                        success = true;
                        log.info("Webhook delivered successfully to {} for event {}, attempt {}",
                                webhook.getUrl(), eventType, attempt);
                    } else {
                        errorMessage = "HTTP " + statusCode + ": " + responseBody;
                        log.warn("Webhook delivery failed to {} for event {}, attempt {}, status: {}",
                                webhook.getUrl(), eventType, attempt, statusCode);
                    }

                } catch (Exception e) {
                    errorMessage = e.getMessage();
                    log.error("Webhook delivery error to {} for event {}, attempt {}: {}",
                            webhook.getUrl(), eventType, attempt, e.getMessage());
                }

                // Wait before retry (exponential backoff)
                if (!success && attempt < maxRetries) {
                    try {
                        long backoffMs = (long) Math.pow(2, attempt - 1) * 1000; // 1s, 2s, 4s, 8s...
                        Thread.sleep(backoffMs);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }

        } catch (JsonProcessingException e) {
            errorMessage = "Failed to serialize payload: " + e.getMessage();
            log.error("Failed to serialize webhook payload for {}: {}", webhook.getUrl(), e.getMessage());
        }

        // Log the delivery attempt
        logDelivery(webhook.getId(), eventType, payload, statusCode, responseBody, success, errorMessage, attempt);
    }

    private Map<String, String> parseHeaders(String headersJson) {
        try {
            return objectMapper.readValue(headersJson, new TypeReference<Map<String, String>>() {});
        } catch (JsonProcessingException e) {
            log.error("Failed to parse webhook headers: {}", e.getMessage());
            return Map.of();
        }
    }

    private String generateSignature(String payload, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            SecretKeySpec secretKeySpec = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
            mac.init(secretKeySpec);
            byte[] hash = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return "sha256=" + Base64.getEncoder().encodeToString(hash);
        } catch (Exception e) {
            log.error("Failed to generate webhook signature: {}", e.getMessage());
            return "";
        }
    }

    private void logDelivery(Long webhookId, WebhookEventType eventType, String payload,
                            Integer statusCode, String responseBody, boolean success,
                            String errorMessage, int attemptCount) {
        WebhookDeliveryLogEntity logEntity = WebhookDeliveryLogEntity.builder()
                .webhookConfigId(webhookId)
                .eventType(eventType)
                .payload(payload)
                .httpStatusCode(statusCode)
                .responseBody(responseBody)
                .success(success)
                .errorMessage(errorMessage)
                .attemptCount(attemptCount)
                .build();

        webhookDeliveryLogRepository.save(logEntity);
    }
}
