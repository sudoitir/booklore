CREATE TABLE IF NOT EXISTS webhook_configuration
(
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    name            VARCHAR(255) NOT NULL,
    url             VARCHAR(2048) NOT NULL,
    event_type      VARCHAR(100) NOT NULL,
    enabled         BOOLEAN      NOT NULL DEFAULT TRUE,
    secret          VARCHAR(255) NULL,
    headers         TEXT         NULL,
    retry_count     INT          NOT NULL DEFAULT 3,
    timeout_seconds INT          NOT NULL DEFAULT 30,
    created_by      BIGINT       NOT NULL DEFAULT -1,
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uq_webhook_name UNIQUE (name)
);

-- Create webhook delivery log table
CREATE TABLE IF NOT EXISTS webhook_delivery_log
(
    id                   BIGINT AUTO_INCREMENT PRIMARY KEY,
    webhook_config_id    BIGINT        NOT NULL,
    event_type           VARCHAR(100)  NOT NULL,
    payload              TEXT          NOT NULL,
    http_status_code     INT           NULL,
    response_body        TEXT          NULL,
    success              BOOLEAN       NOT NULL DEFAULT FALSE,
    error_message        TEXT          NULL,
    attempt_count        INT           NOT NULL DEFAULT 1,
    delivered_at         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_webhook_delivery_log_config FOREIGN KEY (webhook_config_id) REFERENCES webhook_configuration (id) ON DELETE CASCADE
);

CREATE INDEX idx_webhook_delivery_log_config ON webhook_delivery_log (webhook_config_id);
CREATE INDEX idx_webhook_delivery_log_delivered_at ON webhook_delivery_log (delivered_at);
