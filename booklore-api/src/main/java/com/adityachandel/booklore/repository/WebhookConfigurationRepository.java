package com.adityachandel.booklore.repository;

import com.adityachandel.booklore.model.entity.WebhookConfigurationEntity;
import com.adityachandel.booklore.model.enums.WebhookEventType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface WebhookConfigurationRepository extends JpaRepository<WebhookConfigurationEntity, Long> {

    List<WebhookConfigurationEntity> findByEnabledTrue();

    List<WebhookConfigurationEntity> findByEventTypeAndEnabledTrue(WebhookEventType eventType);
}
