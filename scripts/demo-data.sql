-- 安宿演示数据：7 天负荷曲线 + 告警 / 申诉 / 报修 / 通知 / 信用 / 简报
-- 用途：答辩或换机后快速让各业务页面有内容；可重复执行（先清理 demo 数据再写入）
-- 导入：scripts\demo-data.ps1，或 mysql --default-character-set=utf8mb4 ansu < demo-data.sql

SET NAMES utf8mb4;

-- ---------- 清理旧演示数据 ----------
DELETE FROM appeal        WHERE idempotency_key LIKE 'demo-%';
DELETE FROM notification  WHERE idempotency_key LIKE 'demo-%';
DELETE FROM credit_ledger WHERE idempotency_key LIKE 'demo-%';
DELETE FROM repair_ticket WHERE description LIKE '[demo]%';
DELETE FROM briefing      WHERE content_md LIKE '%[demo]%';
DELETE FROM alert_log     WHERE idempotency_key LIKE 'demo-%';
DELETE FROM load_record   WHERE source = 'uci_ih';

-- ---------- 基础 ID ----------
SET @d314   = (SELECT id FROM dorm WHERE room_no = '314' LIMIT 1);
SET @u314   = (SELECT id FROM user_account WHERE username = 'student314' LIMIT 1);
SET @repair = (SELECT id FROM user_account WHERE username = 'repair01' LIMIT 1);
SET @b1     = (SELECT id FROM building LIMIT 1);

-- ---------- 7 天负荷曲线（每间宿舍每小时 1 点，source=uci_ih 不参与 2 小时清理） ----------
INSERT INTO load_record (dorm_id, ts, p_active_kw, pf, voltage_v, current_a, source)
WITH RECURSIVE hours AS (
    SELECT 0 AS n
    UNION ALL
    SELECT n + 1 FROM hours WHERE n < 167
)
SELECT d.id,
       DATE_SUB(DATE_FORMAT(NOW(), '%Y-%m-%d %H:00:00'), INTERVAL (167 - h.n) HOUR),
       ROUND(0.12 + 0.30 * (0.5 + 0.5 * SIN((h.n + d.id * 7) / 5.0)) + (d.id % 4) * 0.03, 3),
       0.960,
       ROUND(220.0 + (d.id % 5), 2),
       ROUND((0.12 + 0.30 * (0.5 + 0.5 * SIN((h.n + d.id * 7) / 5.0))) * 4.5, 3),
       'uci_ih'
FROM dorm d CROSS JOIN hours h;

-- ---------- 告警：314 宿舍 800W 阻性负载 ----------
INSERT INTO alert_log
    (dorm_id, ts, level, alert_type, trigger_value, threshold, snapshot_json,
     status, rule_version, idempotency_key, notified_at)
VALUES
    (@d314, DATE_SUB(NOW(), INTERVAL 2 HOUR), 'warn', 'resistive', 800.000, 500.000,
     JSON_OBJECT('delta_p', 800, 'pf', 0.98, 'duration_s', 6,
                 'summary', '检测到 800W 阻性负载，判定为疑似违规电器'),
     'notified', 'demo-v1', 'demo-alert-314', DATE_SUB(NOW(), INTERVAL 2 HOUR));

SET @aid = LAST_INSERT_ID();

UPDATE dorm
SET status = 'warned',
    credit_score = 95,
    violation_count = violation_count + 1,
    last_violation_at = DATE_SUB(NOW(), INTERVAL 2 HOUR),
    active_alert_id = @aid
WHERE id = @d314;

INSERT INTO credit_ledger
    (dorm_id, delta, reason, ref_type, ref_id, balance_after, idempotency_key, created_at)
VALUES
    (@d314, -5, 'violation', 'alert', @aid, 95, 'demo-credit-314', DATE_SUB(NOW(), INTERVAL 2 HOUR));

-- ---------- 申诉：314 学生提交，待宿管复核 ----------
INSERT INTO appeal
    (alert_id, dorm_id, submitted_by, reason_type, statement, status,
     deadline_at, original_penalty, idempotency_key)
VALUES
    (@aid, @d314, @u314, 'misjudge',
     '当时只开了台灯和笔记本电脑，没有使用大功率电器，申请复核。',
     'submitted', DATE_ADD(NOW(), INTERVAL 22 HOUR), 5, 'demo-appeal-314');

SET @appealId = LAST_INSERT_ID();

-- ---------- 报修：314 宿舍插座跳闸，已派维修 01 ----------
INSERT INTO repair_ticket
    (dorm_id, user_id, category, description, status, assignee_id, accepted_at)
VALUES
    (@d314, @u314, 'trip', '[demo] 插座一插电就跳闸，怀疑线路接触不良。',
     'processing', @repair, DATE_SUB(NOW(), INTERVAL 1 HOUR));

SET @ticketId = LAST_INSERT_ID();

-- ---------- 通知 ----------
INSERT INTO notification
    (user_id, type, title, body, ref_type, ref_id, status, idempotency_key, created_at)
VALUES
    (@u314, 'alert', '检测到违规电器',
     '314 宿舍检测到 800W 阻性负载，已记录一次违规并扣 5 分。',
     'alert', @aid, 'sent', 'demo-notify-alert', DATE_SUB(NOW(), INTERVAL 2 HOUR)),
    (@u314, 'appeal', '申诉已提交',
     '你的申诉已提交，宿管将在 24 小时内复核。',
     'appeal', @appealId, 'sent', 'demo-notify-appeal', DATE_SUB(NOW(), INTERVAL 110 MINUTE)),
    (@u314, 'repair', '报修已派单',
     '插座跳闸工单已派给维修 01，请保持电话畅通。',
     'repair', @ticketId, 'sent', 'demo-notify-repair', DATE_SUB(NOW(), INTERVAL 55 MINUTE));

-- ---------- 值班简报（模板生成，不依赖 AI） ----------
INSERT INTO briefing
    (date, building_id, type, content_md, gen_by, status)
VALUES
    (CURDATE(), @b1, 'daily',
     '# 值班简报（演示）\n\n## 一、告警\n- 314 宿舍检测到 800W 阻性负载，已记录违规并扣 5 分。\n\n## 二、申诉\n- 314 宿舍提交 1 条误判申诉，待复核。\n\n## 三、报修\n- 314 宿舍插座跳闸，已派维修 01，处理中。\n\n## 四、建议\n- 重点跟进 314 宿舍申诉与插座线路检查。\n\n[demo]',
     'tmpl', 'confirmed');

SELECT 'demo data ready' AS result,
       (SELECT COUNT(*) FROM load_record WHERE source = 'uci_ih') AS load_points,
       (SELECT COUNT(*) FROM alert_log WHERE idempotency_key LIKE 'demo-%') AS alerts,
       (SELECT COUNT(*) FROM appeal WHERE idempotency_key LIKE 'demo-%') AS appeals,
       (SELECT COUNT(*) FROM repair_ticket WHERE description LIKE '[demo]%') AS tickets,
       (SELECT COUNT(*) FROM notification WHERE idempotency_key LIKE 'demo-%') AS notifications,
       (SELECT COUNT(*) FROM briefing WHERE content_md LIKE '%[demo]%') AS briefings;
