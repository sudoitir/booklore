package com.adityachandel.booklore.controller;

import com.adityachandel.booklore.model.dto.request.WebhookConfigurationRequest;
import com.adityachandel.booklore.model.dto.webhook.WebhookConfiguration;
import com.adityachandel.booklore.service.webhook.WebhookConfigurationService;
import lombok.AllArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@AllArgsConstructor
@RestController
@RequestMapping("/api/v1/webhooks")
public class WebhookController {

    private final WebhookConfigurationService webhookConfigurationService;

    @GetMapping
    @PreAuthorize("@securityUtil.isAdmin()")
    public ResponseEntity<List<WebhookConfiguration>> getAllWebhooks() {
        List<WebhookConfiguration> webhooks = webhookConfigurationService.getAllWebhooks();
        return ResponseEntity.ok(webhooks);
    }

    @GetMapping("/{id}")
    @PreAuthorize("@securityUtil.isAdmin()")
    public ResponseEntity<WebhookConfiguration> getWebhook(@PathVariable Long id) {
        WebhookConfiguration webhook = webhookConfigurationService.getWebhook(id);
        return ResponseEntity.ok(webhook);
    }

    @PostMapping
    @PreAuthorize("@securityUtil.isAdmin()")
    public ResponseEntity<WebhookConfiguration> createWebhook(@RequestBody WebhookConfigurationRequest request) {
        WebhookConfiguration webhook = webhookConfigurationService.createWebhook(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(webhook);
    }

    @PutMapping("/{id}")
    @PreAuthorize("@securityUtil.isAdmin()")
    public ResponseEntity<WebhookConfiguration> updateWebhook(
            @PathVariable Long id,
            @RequestBody WebhookConfigurationRequest request) {
        WebhookConfiguration webhook = webhookConfigurationService.updateWebhook(id, request);
        return ResponseEntity.ok(webhook);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@securityUtil.isAdmin()")
    public ResponseEntity<Void> deleteWebhook(@PathVariable Long id) {
        webhookConfigurationService.deleteWebhook(id);
        return ResponseEntity.noContent().build();
    }
}
