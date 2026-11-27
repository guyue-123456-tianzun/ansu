package com.ansu.briefing;

import java.time.LocalDate;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.ansu.auth.UserPrincipal;
import com.ansu.common.TimeUtil;

/**
 * 简报定时生成：每天 07:30 出前一日日报，每周一 07:35 出上一周周报。
 * 已确认的简报不会被覆盖（generate 内部按 reused 处理），失败只记日志、不影响服务。
 */
@Component
public class BriefingScheduler {

    private static final Logger log = LoggerFactory.getLogger(BriefingScheduler.class);

    private final BriefingService briefingService;
    private final JdbcTemplate jdbc;
    private final boolean enabled;

    public BriefingScheduler(BriefingService briefingService, JdbcTemplate jdbc,
                             @Value("${ansu.briefing.schedule-enabled:true}") boolean enabled) {
        this.briefingService = briefingService;
        this.jdbc = jdbc;
        this.enabled = enabled;
    }

    @Scheduled(cron = "${ansu.briefing.daily-cron:0 30 7 * * ?}", zone = "Asia/Shanghai")
    public void generateDaily() {
        if (!enabled) {
            return;
        }
        // 07:30 生成的是前一天（完整自然日），当天的数据还没跑完
        run(LocalDate.now(TimeUtil.ZONE).minusDays(1), "daily");
    }

    @Scheduled(cron = "${ansu.briefing.weekly-cron:0 35 7 * * MON}", zone = "Asia/Shanghai")
    public void generateWeekly() {
        if (!enabled) {
            return;
        }
        run(LocalDate.now(TimeUtil.ZONE).minusDays(1), "weekly");
    }

    private void run(LocalDate date, String type) {
        try {
            UserPrincipal operator = systemOperator();
            Map<String, Object> data = briefingService.generate(
                    new BriefingService.GenerateRequest(date.toString(), type), operator);
            log.info("定时简报 {} {}：id={} gen_by={} reused={}", date, type,
                    data.get("id"), data.get("gen_by"), data.get("reused"));
        } catch (Exception e) {
            log.warn("定时简报失败 {} {}：{} {}", date, type, e.getClass().getSimpleName(), e.getMessage());
        }
    }

    /** created_by 外键需要真实用户：取最早的管理员作为系统操作人。 */
    private UserPrincipal systemOperator() {
        var rows = jdbc.queryForList("""
                SELECT id, display_name FROM user_account
                WHERE role IN ('admin', 'manager') AND status = 'active'
                ORDER BY FIELD(role, 'admin', 'manager'), id LIMIT 1
                """);
        if (rows.isEmpty()) {
            return new UserPrincipal(null, "admin", null, "系统");
        }
        Long id = ((Number) rows.get(0).get("id")).longValue();
        String name = String.valueOf(rows.get(0).get("display_name"));
        return new UserPrincipal(id, "admin", null, name);
    }
}
