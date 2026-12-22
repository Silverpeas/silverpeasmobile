CREATE TABLE st_webpush_subscription (
  endpointid VARCHAR2(64) PRIMARY KEY,
  userid VARCHAR2(32) NOT NULL,
  endpoint VARCHAR2(3072) NOT NULL,
  p256dh VARCHAR2(100) NOT NULL,
  authkey VARCHAR2(32) NOT NULL,
  savedate TIMESTAMP NOT NULL
);
CREATE INDEX idx_webpush_user ON st_webpush_subscription (userid);
