-- 新增告警类型 motor：电机类疑似（待复核，只告警不分闸不扣分）。
-- 扩展 alert_log.alert_type 的 CHECK 约束。
ALTER TABLE alert_log DROP CHECK ck_alert_type;
ALTER TABLE alert_log ADD CONSTRAINT ck_alert_type CHECK (alert_type IN
  ('leakage','temp','overload','resistive','night_anomaly','motor'));