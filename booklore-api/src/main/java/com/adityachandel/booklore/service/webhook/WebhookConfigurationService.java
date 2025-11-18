package com.adityachandel.booklore.service.webhook;

import com.adityachandel.booklore.model.dto.request.WebhookConfigurationRequest;
import com.adityachandel.booklore.model.dto.webhook.WebhookConfiguration;
import com.adityachandel.booklore.model.entity.WebhookConfigurationEntity;
import com.adityachandel.booklore.repository.WebhookConfigurationRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@AllArgsConstructor
@Service
public class WebhookConfigurationService {

    private final WebhookConfigurationRepository webhookConfigurationRepository;
    private final ObjectMapper objectMapper;

    public List<WebhookConfiguration> getAllWebhooks() {
        return webhookConfigurationRepository.findAll().stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    public WebhookConfiguration getWebhook(Long id) {
        return webhookConfigurationRepository.findById(id)
                .map(this::toDto)
                .orElseThrow(() -> new RuntimeException("Webhook not found with id: " + id));
    }

    @Transactional
    public WebhookConfiguration createWebhook(WebhookConfigurationRequest request) {
        WebhookConfigurationEntity entity = WebhookConfigurationEntity.builder()
                .name(request.getName())
                .url(request.getUrl())
                .eventType(request.getEventType())
                .enabled(request.getEnabled() != null ? request.getEnabled() : true)
                .secret(request.getSecret())
                .headers(serializeHeaders(request.getHeaders()))
                .retryCount(request.getRetryCount() != null ? request.getRetryCount() : 3)
                .timeoutSeconds(request.getTimeoutSeconds() != null ? request.getTimeoutSeconds() : 30)
                .build();

        WebhookConfigurationEntity saved = webhookConfigurationRepository.save(entity);
        log.info("Created webhook configuration: {} for event type: {}", saved.getName(), saved.getEventType());

        return toDto(saved);
    }

    @Transactional
    public WebhookConfiguration updateWebhook(Long id, WebhookConfigurationRequest request) {
        WebhookConfigurationEntity entity = webhookConfigurationRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Webhook not found with id: " + id));

        if (request.getName() != null) {
            entity.setName(request.getName());
        }
        if (request.getUrl() != null) {
            entity.setUrl(request.getUrl());
        }
        if (request.getEventType() != null) {
            entity.setEventType(request.getEventType());
        }
        if (request.getEnabled() != null) {
            entity.setEnabled(request.getEnabled());
        }
        if (request.getSecret() != null) {
            entity.setSecret(request.getSecret());
        }
        if (request.getHeaders() != null) {
            entity.setHeaders(serializeHeaders(request.getHeaders()));
        }
        if (request.getRetryCount() != null) {
            entity.setRetryCount(request.getRetryCount());
        }
        if (request.getTimeoutSeconds() != null) {
            entity.setTimeoutSeconds(request.getTimeoutSeconds());
        }

        WebhookConfigurationEntity updated = webhookConfigurationRepository.save(entity);
        log.info("Updated webhook configuration: {}", updated.getName());

        return toDto(updated);
    }

    @Transactional
    public void deleteWebhook(Long id) {
        WebhookConfigurationEntity entity = webhookConfigurationRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Webhook not found with id: " + id));

        webhookConfigurationRepository.delete(entity);
        log.info("Deleted webhook configuration: {}", entity.getName());
    }

    private WebhookConfiguration toDto(WebhookConfigurationEntity entity) {
        return WebhookConfiguration.builder()
                .id(entity.getId())
                .name(entity.getName())
                .url(entity.getUrl())
                .eventType(entity.getEventType())
                .enabled(entity.getEnabled())
                .secret(entity.getSecret())
                .headers(deserializeHeaders(entity.getHeaders()))
                .retryCount(entity.getRetryCount())
                .timeoutSeconds(entity.getTimeoutSeconds())
                .createdBy(entity.getCreatedBy())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private String serializeHeaders(Map<String, String> headers) {
        if (headers == null || headers.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(headers);
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize headers: {}", e.getMessage());
            return null;
        }
    }

    private Map<String, String> deserializeHeaders(String headersJson) {
        if (headersJson == null || headersJson.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.readValue(headersJson, new TypeReference<Map<String, String>>() {});
        } catch (JsonProcessingException e) {
            log.error("Failed to deserialize headers: {}", e.getMessage());
            return null;
        }
    }
}
