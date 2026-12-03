-- Demo data for local runs only.
INSERT INTO channel_limit (account_id, channel, per_operation_limit, daily_limit) VALUES
  ('1000000001', 'MOBILE_APP',   5000.00,  20000.00),
  ('1000000001', 'WEB',         10000.00,  50000.00),
  ('1000000001', 'BRANCH',     100000.00, 200000.00),
  ('1000000002', 'WEB',          5000.00,  10000.00),
  ('1000000003', 'MOBILE_APP',    500.00,   3000.00),
  ('1000000004', 'BRANCH',       2000.00,   2000.00),
  ('1000000004', 'WEB',          2000.00,   8000.00),
  ('1000000005', 'WEB',        500000.00, 2000000.00),
  ('1000000005', 'BRANCH',    1000000.00, 5000000.00)
ON CONFLICT DO NOTHING;

-- Consumption for the current business day (${timezone} = transfer-limits.time-zone).
INSERT INTO daily_usage (account_id, channel, usage_date, consumed) VALUES
  ('1000000002', 'WEB',    (now() AT TIME ZONE '${timezone}')::date, 9500.00),
  ('1000000004', 'BRANCH', (now() AT TIME ZONE '${timezone}')::date, 2000.00),
  ('1000000004', 'WEB',    (now() AT TIME ZONE '${timezone}')::date, 1500.00)
ON CONFLICT DO NOTHING;
