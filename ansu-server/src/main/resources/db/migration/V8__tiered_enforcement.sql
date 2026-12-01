-- 分层处置：warning / severe / minor + 恢复方式
ALTER TABLE alert_log
    ADD COLUMN tier VARCHAR(16) NOT NULL DEFAULT 'notice' AFTER alert_type;

ALTER TABLE dorm
    ADD COLUMN restore_mode VARCHAR(16) NULL AFTER status;
