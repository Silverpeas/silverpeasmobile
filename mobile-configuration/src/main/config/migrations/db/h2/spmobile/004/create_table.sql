CREATE TABLE sc_spmobil_loginevents (
        id BIGINT AUTO_INCREMENT PRIMARY KEY,
        user_id BIGINT NOT NULL,
        occurred_at TIMESTAMP NOT NULL,
        platform SMALLINT NOT NULL,        -- 1=ios, 2=android
        app_version VARCHAR(255),
        os_version VARCHAR(255),
        ip_address VARCHAR(45),            -- IPv4 ou IPv6
        country_code CHAR(2),
        device VARCHAR(45)
);

CREATE TABLE st_webpush_subscription (
  endpointid VARCHAR(64) PRIMARY KEY,
  userid VARCHAR(32) NOT NULL,
  endpoint VARCHAR(3072) NOT NULL,
  p256dh VARCHAR(100) NOT NULL,
  authkey VARCHAR(32) NOT NULL,
  previewmode VARCHAR(12) DEFAULT 'private' NOT NULL,
  savedate TIMESTAMP NOT NULL
);
CREATE INDEX idx_webpush_user ON st_webpush_subscription (userid);
