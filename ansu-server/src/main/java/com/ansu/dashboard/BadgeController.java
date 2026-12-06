package com.ansu.dashboard;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.ansu.notify.EventStreamService;

import com.ansu.auth.UserPrincipal;
import com.ansu.common.Result;

/**
 * 侧栏待办角标：告警待处理、申诉待复核、报修待接单、未读通知。
 * 单独做一个轻量接口，避免每次刷新角标都拉整份 dashboard summary。
 */
@RestController
public class BadgeController {

    private final JdbcTemplate jdbc;
    private final EventStreamService eventStreamService;

    public BadgeController(JdbcTemplate jdbc, EventStreamService eventStreamService) {
        this.jdbc = jdbc;
        this.eventStreamService = eventStreamService;
    }

    @GetMapping("/api/manager/badges")
    public Result<Map<String, Object>> badges(@AuthenticationPrincipal UserPrincipal principal) {
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "未登录");
        }
        String role = principal.role();
        if (!"manager".equals(role) && !"admin".equals(role)
                && !"counselor".equals(role) && !"repair".equals(role)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "无权限");
        }

        Long alerts = jdbc.queryForObject("""
                SELECT COUNT(*) FROM alert_log
                WHERE status NOT IN ('resolved', 'closed', 'student_responded')
                """, Long.class);
        Long appeals = jdbc.queryForObject("""
                SELECT COUNT(*) FROM appeal WHERE status IN ('submitted', 'reviewing')
                """, Long.class);
        Long repairs = jdbc.queryForObject("""
                SELECT COUNT(*) FROM repair_ticket WHERE status IN ('open', 'accepted', 'processing')
                """, Long.class);
        // 通知中心角标 = 各类待办总和（告警 + 申诉 + 报修）
        long unread = (alerts == null ? 0 : alerts)
                + (appeals == null ? 0 : appeals)
                + (repairs == null ? 0 : repairs);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("alerts", alerts == null ? 0 : alerts);
        data.put("appeals", appeals == null ? 0 : appeals);
        data.put("repairs", repairs == null ? 0 : repairs);
        data.put("notifications", unread);
        data.put("unread_events", eventStreamService.unreadCount(principal.id()));
        return Result.ok(data);
    }
}
