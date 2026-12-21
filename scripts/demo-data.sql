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
-- 问答演示数据：先删 demo- 前缀的 qa_log，qa_feedback 由外键 ON DELETE CASCADE 级联清理
DELETE FROM qa_log        WHERE request_id LIKE 'demo-%';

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

-- ---------- 问答演示数据（近 30 天约 290 条，2 天前留空用于验证折线断点） ----------
SET @stu1 = COALESCE((SELECT id FROM user_account WHERE username = 'student314' LIMIT 1), (SELECT id FROM user_account WHERE role = 'student' ORDER BY id LIMIT 1));
SET @stu2 = COALESCE((SELECT id FROM user_account WHERE username = 'student315' LIMIT 1), @stu1);
SET @stu3 = COALESCE((SELECT id FROM user_account WHERE username = 'student101' LIMIT 1), @stu1);
SET @stu4 = COALESCE((SELECT id FROM user_account WHERE username = 'student102' LIMIT 1), @stu1);
SET @stu5 = COALESCE((SELECT id FROM user_account WHERE username = 'student103' LIMIT 1), @stu1);

INSERT INTO qa_log
    (user_id, dorm_id, question, intent, slots_json, hit_source, answer, citations_json,
     rag_trace_id, latency_ms, llm_ok, request_id, created_at)
WITH RECURSIVE seq AS (
    SELECT 0 AS n
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 299
),
tpl AS (
    SELECT 0 AS idx, '晚归怎么算？' AS q, 'regulation_qa' AS intent, 'rag' AS source,
           '晚归以宿舍楼门禁记录为准：未在 23:00 前返回且未履行请假手续的，记为晚归。' AS answer,
           '江西水利电力大学学生宿舍用电安全管理规定（2026 年修订）' AS cite_title, '第三条' AS cite_article, 2300 AS base_ms, 1 AS llm_ok
    UNION ALL SELECT 1, '电吹风能用吗？', 'regulation_qa', 'rule',
           '可以用，但有限制：吹风机属于发热电器，仅限洗漱时段在指定插座或公共区域使用，额定功率不超过 800W。',
           '江西水利电力大学学生宿舍用电安全管理规定（2026 年修订）', '第七条', 420, 0
    UNION ALL SELECT 2, '宿舍能用热得快吗？', 'regulation_qa', 'rag',
           '不能。热得快、电热壶、电炉等电热器具属于无安全保障及明火类违规电器，严禁在宿舍内存放或使用。',
           '江西水利电力大学学生宿舍违规电器认定与处理办法（2026 年修订）', '第九条', 2600, 1
    UNION ALL SELECT 3, '大功率电器多少瓦算违规', 'regulation_qa', 'rule',
           '日间（06:00–23:00）宿舍总功率限额 2000W，夜间（23:00–次日 06:00）限额 800W；功率因数 0.95 及以上的阻性负载会被识别。',
           '江西水利电力大学学生宿舍违规电器认定与处理办法（2026 年修订）', '第七条', 380, 0
    UNION ALL SELECT 4, '电动车电池能带进宿舍吗', 'regulation_qa', 'rag',
           '严禁将电动车电池带入宿舍充电或存放，严禁在宿舍内为电动车（含电动自行车、电动三轮车）充电。',
           '江西水利电力大学学生宿舍电动车及消防安全管理规定（2026 年修订）', '第五条', 2450, 1
    UNION ALL SELECT 5, '宿舍路由器可以一直开着吗', 'regulation_qa', 'rule',
           '路由器属于合规小功率电器，可以正常使用；离开宿舍时应关闭非必要电器电源，做到人走断电。',
           NULL, NULL, 310, 0
    UNION ALL SELECT 6, '晚归怎么算', 'regulation_qa', 'rule',
           '暂未检索到与“晚归怎么算”直接对应的条款，建议咨询辅导员或宿管老师。',
           NULL, NULL, 290, 0
    UNION ALL SELECT 7, '手机充电器算违规吗', 'regulation_qa', 'rag',
           '不算。手机及原装充电器、笔记本电脑等小功率、合规电器可在宿舍正常使用。',
           '江西水利电力大学学生宿舍用电安全管理规定（2026 年修订）', '第六条', 2200, 1
    UNION ALL SELECT 8, '吹风机在哪里用', 'regulation_qa', 'rule',
           '吹风机仅限洗漱时段在指定插座或公共区域使用，请勿在床铺附近使用。',
           '江西水利电力大学学生宿舍用电安全管理规定（2026 年修订）', '第七条', 350, 0
    UNION ALL SELECT 9, '电饭锅能带吗', 'regulation_qa', 'rule',
           '暂未检索到对应条款，已为你转接人工建议：电饭锅等炊事电器请勿带入宿舍。',
           NULL, NULL, 300, 0
    UNION ALL SELECT 10, '宿舍跳闸了怎么办', 'regulation_qa', 'rag',
           '先关闭大功率电器并拔下插头，确认无异常后等待自动恢复；30 秒内自动恢复供电，若仍无电请在报修工单中登记。',
           '江西水利电力大学学生宿舍用电安全管理规定（2026 年修订）', '第十六条', 2100, 1
    UNION ALL SELECT 11, '能用插线板吗', 'regulation_qa', 'rule',
           '可以使用合格插线板，但严禁私拉乱接电线，严禁在床上使用插线板。',
           '江西水利电力大学学生宿舍用电安全管理规定（2026 年修订）', '第九条', 340, 0
    UNION ALL SELECT 12, '电动车充电怎么规定', 'regulation_qa', 'rag',
           '电动车应在指定集中充电区域充电，严禁飞线充电、入户充电或在宿舍内存放电池。',
           '江西水利电力大学学生宿舍电动车及消防安全管理规定（2026 年修订）', '第七条', 2700, 1
    UNION ALL SELECT 13, '电暖器违规吗', 'regulation_qa', 'rag',
           '违规。电暖器、取暖器、暖风机、小太阳、油汀等取暖类电器属于违规电器，严禁在宿舍存放或使用。',
           '江西水利电力大学学生宿舍违规电器认定与处理办法（2026 年修订）', '第五条', 2500, 1
    UNION ALL SELECT 14, '宿舍能用洗衣机吗', 'regulation_qa', 'rule',
           '暂未检索到对应条款，建议先咨询宿管；洗衣机属于大功率及需专门安装的家用电器。',
           NULL, NULL, 320, 0
    UNION ALL SELECT 15, '报修多久有人来', 'regulation_qa', 'rag',
           '提交报修后由系统自动派单给维修师傅，接单后一般 24 小时内上门处理，紧急情况优先。',
           '江西水利电力大学学生宿舍用电报修与节能管理规定（2026 年修订）', '第五条', 2200, 1
    UNION ALL SELECT 16, '我们宿舍现在电量多少', 'account_status', 'rule',
           '正在为你查询本宿舍当前用电状态：余额充足，近 1 小时平均功率正常，暂无告警。',
           NULL, NULL, 180, 0
    UNION ALL SELECT 17, '你能帮我做什么', 'meta_capability', 'rule',
           '我是小安，可以回答宿舍用电规定、查询本宿舍用电状态、帮你提交报修与申诉。',
           NULL, NULL, 120, 0
    UNION ALL SELECT 18, '今天食堂吃什么', 'oos', 'rule',
           '这超出了我的服务范围，我只能解答宿舍用电安全相关的问题。',
           NULL, NULL, 150, 0
    UNION ALL SELECT 19, '帮我写一篇论文', 'oos', 'rule',
           '这超出了我的服务范围，我只能解答宿舍用电安全相关的问题，建议使用其他学习工具。',
           NULL, NULL, 130, 0
    UNION ALL SELECT 20, '你好', 'general', 'rule',
           '你好！我是小安，有宿舍用电、报修或规定方面的问题都可以问我。',
           NULL, NULL, 90, 0
    UNION ALL SELECT 21, '谢谢你', 'general', 'rule',
           '不客气，随时可以找我。',
           NULL, NULL, 85, 0
    UNION ALL SELECT 22, '宿舍网络怎么报修', 'regulation_qa', 'llm',
           '宿舍网络故障建议先在报修工单中登记网络类问题，并保留故障现象截图，方便维修人员排查。',
           NULL, NULL, 2300, 1
    UNION ALL SELECT 23, '宿舍可以养宠物吗', 'regulation_qa', 'fallback',
           '根据目前可查到的条款：《江西水利电力大学学生宿舍用电安全管理规定》第三条强调安全第一、预防为主，建议就不确定的事项咨询宿管老师确认。',
           '江西水利电力大学学生宿舍用电安全管理规定（2026 年修订）', '第三条', 6200, 0
    UNION ALL SELECT 24, '宿舍可以用电蚊香吗', 'regulation_qa', 'llm',
           '电蚊香属于小功率电器，一般可以使用；请购买有 3C 认证的正规产品，离开宿舍时及时断电。',
           NULL, NULL, 11500, 1
),
picked AS (
    SELECT s.n,
           (29 - FLOOR(s.n / 10)) AS d,
           t.idx, t.q, t.intent, t.source, t.answer, t.cite_title, t.cite_article, t.base_ms, t.llm_ok
    FROM seq s
    JOIN tpl t ON t.idx = (s.n % 25)
    WHERE (29 - FLOOR(s.n / 10)) <> 2
)
SELECT
    CASE (p.n % 5) WHEN 0 THEN @stu1 WHEN 1 THEN @stu2 WHEN 2 THEN @stu3 WHEN 3 THEN @stu4 ELSE @stu5 END AS user_id,
    (SELECT u.dorm_id FROM user_account u WHERE u.id = CASE (p.n % 5) WHEN 0 THEN @stu1 WHEN 1 THEN @stu2 WHEN 2 THEN @stu3 WHEN 3 THEN @stu4 ELSE @stu5 END) AS dorm_id,
    p.q, p.intent, NULL,
    p.source,
    p.answer,
    CASE WHEN p.cite_title IS NULL THEN NULL
         ELSE JSON_ARRAY(JSON_OBJECT('document_title', p.cite_title, 'article_no', p.cite_article)) END,
    NULL,
    CASE WHEN p.idx IN (17, 20) THEN NULL ELSE p.base_ms + (p.n % 7) * 180 END,
    p.llm_ok,
    CONCAT('demo-qa-', LPAD(p.n, 3, '0')),
    CASE WHEN p.d = 0
         THEN DATE_SUB(NOW(3), INTERVAL ((299 - p.n) * 11 + 5) MINUTE)
         ELSE DATE_ADD(DATE_SUB(CURDATE(), INTERVAL p.d DAY), INTERVAL ((p.n % 10) * 70 + (p.n % 3) * 15 + 480) MINUTE) END
FROM picked p;

-- 点踩：未命中 / 兜底 / 通用回答里每隔 6 条取 1 条
INSERT INTO qa_feedback (request_id, qa_log_id, user_id, dorm_id, rating, reasons, created_at, updated_at)
SELECT q.request_id, q.id, q.user_id, q.dorm_id, 'down',
       CASE MOD(CAST(SUBSTRING(q.request_id, 9) AS UNSIGNED) DIV 6, 4)
           WHEN 0 THEN '回答不完整' WHEN 1 THEN '依据不对' WHEN 2 THEN '没有引用' ELSE '答非所问' END,
       DATE_ADD(q.created_at, INTERVAL 3 MINUTE), DATE_ADD(q.created_at, INTERVAL 3 MINUTE)
FROM qa_log q
WHERE q.request_id LIKE 'demo-qa-%'
  AND MOD(CAST(SUBSTRING(q.request_id, 9) AS UNSIGNED), 6) = 0
  AND q.hit_source IN ('rule', 'fallback', 'llm');

-- 点赞：依据条款 / 通用回答里每隔 5 条取 1 条
INSERT INTO qa_feedback (request_id, qa_log_id, user_id, dorm_id, rating, reasons, created_at, updated_at)
SELECT q.request_id, q.id, q.user_id, q.dorm_id, 'up', NULL,
       DATE_ADD(q.created_at, INTERVAL 2 MINUTE), DATE_ADD(q.created_at, INTERVAL 2 MINUTE)
FROM qa_log q
WHERE q.request_id LIKE 'demo-qa-%'
  AND MOD(CAST(SUBSTRING(q.request_id, 9) AS UNSIGNED), 5) = 2
  AND MOD(CAST(SUBSTRING(q.request_id, 9) AS UNSIGNED), 6) <> 0
  AND q.hit_source IN ('rag', 'llm');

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
       (SELECT COUNT(*) FROM briefing WHERE content_md LIKE '%[demo]%') AS briefings,
       (SELECT COUNT(*) FROM qa_log WHERE request_id LIKE 'demo-%') AS qa_logs,
       (SELECT COUNT(*) FROM qa_feedback f JOIN qa_log q ON q.id = f.qa_log_id WHERE q.request_id LIKE 'demo-%') AS qa_feedback;
