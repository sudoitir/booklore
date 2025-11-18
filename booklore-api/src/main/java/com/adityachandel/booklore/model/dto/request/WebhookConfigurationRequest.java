package com.adityachandel.booklore.model.dto.request;

import com.adityachandel.booklore.model.enums.WebhookEventType;
import lombok.Data;

import java.util.Map;

@Data
public class WebhookConfigurationRequest {
    private String name;
    private String url;
    private WebhookEventType eventType;
    private Boolean enabled;
    private String secret;
    private Map<String, String> headers;
    private Integer retryCount;
    private Integer timeoutSeconds;
}
