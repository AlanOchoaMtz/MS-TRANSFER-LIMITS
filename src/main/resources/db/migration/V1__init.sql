-- Limits per account and channel. Amounts are MXN with 2 decimals (max 999,999,999,999.99).
CREATE TABLE channel_limit (
  account_id          VARCHAR(34)   NOT NULL,
  channel             VARCHAR(16)   NOT NULL CHECK (channel IN ('MOBILE_APP', 'WEB', 'BRANCH')),
  per_operation_limit NUMERIC(14,2) NOT NULL CHECK (per_operation_limit > 0),
  daily_limit         NUMERIC(14,2) NOT NULL CHECK (daily_limit > 0),
  PRIMARY KEY (account_id, channel),
  CHECK (per_operation_limit <= daily_limit)
);

-- Amount consumed per account, channel and business day. One row per day; updated atomically.
CREATE TABLE daily_usage (
  account_id VARCHAR(34)   NOT NULL,
  channel    VARCHAR(16)   NOT NULL,
  usage_date DATE          NOT NULL,
  consumed   NUMERIC(14,2) NOT NULL CHECK (consumed >= 0),
  PRIMARY KEY (account_id, channel, usage_date)
);
