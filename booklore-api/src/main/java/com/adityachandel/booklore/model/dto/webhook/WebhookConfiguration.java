package com.adityachandel.booklore.model.dto.webhook;

import com.adityachandel.booklore.model.enums.WebhookEventType;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.Map;

@Builder
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class WebhookConfiguration {
    private Long id;
    private String name;
    private String url;
    private WebhookEventType eventType;
    private Boolean enabled;
    private String secret;
    private Map<String, String> headers;
    private Integer retryCount;
    private Integer timeoutSeconds;
    private Long createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
