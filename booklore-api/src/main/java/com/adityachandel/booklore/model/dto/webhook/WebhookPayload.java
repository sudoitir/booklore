package com.adityachandel.booklore.model.dto.webhook;

import com.adityachandel.booklore.model.dto.Book;
import com.adityachandel.booklore.model.enums.WebhookEventType;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Builder
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class WebhookPayload {
    private String eventType;
    private Instant timestamp;
    private Book book;
    private WebhookMetadata metadata;

    @Builder
    @Data
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class WebhookMetadata {
        private String webhookId;
        private String webhookName;
        private Long deliveryAttempt;
    }
}
