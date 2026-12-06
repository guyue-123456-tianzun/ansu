package com.ansu.notify;

import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.ansu.auth.UserPrincipal;
import com.ansu.common.Result;

/**
 * 全局事件流：GET /api/events。宿管/管理员/辅导员等值班角色可查看整栋楼（全校）的处置动态，
 * 与学生端「个人收件箱」（/api/notifications）互补。
 */
@RestController
@RequestMapping("/api/events")
public class EventStreamController {

    private final EventStreamService eventStreamService;

    public EventStreamController(EventStreamService eventStreamService) {
        this.eventStreamService = eventStreamService;
    }

    @GetMapping
    public Result<Map<String, Object>> list(@RequestParam(defaultValue = "20") int limit,
                                            @RequestParam(required = false) String type,
                                            @RequestParam(required = false) Long beforeId,
                                            @AuthenticationPrincipal UserPrincipal principal) {
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "未登录");
        }
        String role = principal.role();
        boolean staff = "manager".equals(role) || "admin".equals(role)
                || "counselor".equals(role) || "repair".equals(role);
        if (!staff) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "无权限查看事件流");
        }
        return Result.ok(eventStreamService.list(limit, type, beforeId, principal.id()));
    }

    /** 标记单条事件已读。 */
    @PostMapping("/read")
    public Result<Map<String, Object>> read(@RequestBody(required = false) JsonNode body,
                                            @AuthenticationPrincipal UserPrincipal principal) {
        requireStaff(principal);
        if (body != null && body.hasNonNull("eventId")) {
            eventStreamService.markRead(principal.id(), body.get("eventId").asLong());
        }
        return Result.ok(Map.of("unread", eventStreamService.unreadCount(principal.id())));
    }

    /** 标记全部事件已读。 */
    @PostMapping("/read-all")
    public Result<Map<String, Object>> readAll(@AuthenticationPrincipal UserPrincipal principal) {
        requireStaff(principal);
        eventStreamService.markAllRead(principal.id());
        return Result.ok(Map.of("unread", eventStreamService.unreadCount(principal.id())));
    }

    private void requireStaff(UserPrincipal principal) {
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "未登录");
        }
        String role = principal.role();
        boolean staff = "manager".equals(role) || "admin".equals(role)
                || "counselor".equals(role) || "repair".equals(role);
        if (!staff) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "无权限");
        }
    }
}
