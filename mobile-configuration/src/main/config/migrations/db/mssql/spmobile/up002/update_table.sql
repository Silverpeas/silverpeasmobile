CREATE TABLE st_webpush_subscription (
  endpointid VARCHAR(64) PRIMARY KEY,
  userid VARCHAR(32) NOT NULL,
  endpoint VARCHAR(3072) NOT NULL,
  p256dh VARCHAR(100) NOT NULL,
  authkey VARCHAR(32) NOT NULL,
  savedate DATETIME2 NOT NULL
);
CREATE INDEX idx_webpush_user ON st_webpush_subscription (userid);
