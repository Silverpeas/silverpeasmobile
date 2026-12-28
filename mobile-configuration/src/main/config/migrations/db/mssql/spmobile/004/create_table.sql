CREATE TABLE sc_spmobil_loginevents (
    id BIGINT IDENTITY(1,1) NOT NULL,
    user_id BIGINT NOT NULL,
    occurred_at DATETIMEOFFSET NOT NULL,
    platform SMALLINT NOT NULL,       -- 1=ios, 2=android
    app_version NVARCHAR(255),
    os_version NVARCHAR(255),
    ip_address NVARCHAR(45),          -- pour IPv4 ou IPv6
    country_code CHAR(2),
    device NVARCHAR(45),

    CONSTRAINT PK_sc_spmobil_loginevents PRIMARY KEY (id, occurred_at)
);

CREATE TABLE st_webpush_subscription (
  endpointid VARCHAR(64) PRIMARY KEY,
  userid VARCHAR(32) NOT NULL,
  endpoint VARCHAR(3072) NOT NULL,
  p256dh VARCHAR(100) NOT NULL,
  authkey VARCHAR(32) NOT NULL,
  previewmode VARCHAR(12) DEFAULT 'private' NOT NULL,
  savedate DATETIME2 NOT NULL
);
CREATE INDEX idx_webpush_user ON st_webpush_subscription (userid);
