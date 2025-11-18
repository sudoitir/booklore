package com.adityachandel.booklore.repository;

import com.adityachandel.booklore.model.entity.WebhookDeliveryLogEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface WebhookDeliveryLogRepository extends JpaRepository<WebhookDeliveryLogEntity, Long> {

    Page<WebhookDeliveryLogEntity> findByWebhookConfigId(Long webhookConfigId, Pageable pageable);

    List<WebhookDeliveryLogEntity> findByWebhookConfigIdAndSuccessFalse(Long webhookConfigId);

    void deleteByDeliveredAtBefore(LocalDateTime dateTime);
}
