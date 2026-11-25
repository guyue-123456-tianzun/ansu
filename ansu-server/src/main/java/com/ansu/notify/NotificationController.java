package com.ansu.notify;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.ansu.auth.UserPrincipal;
import com.ansu.common.Result;

/**
 * 通知：GET /api/notifications（列表 + 未读数）、PATCH /api/notifications/{id}（已读）、
 * PATCH /api/notifications/read-all（全部已读）。所有角色共用，只看自己的通知。
 */
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public Result<Map<String, Object>> list(@RequestParam(defaultValue = "20") int limit,
                                            @RequestParam(required = false) Boolean unread,
                                            @RequestParam(required = false) Long beforeId,
                                            @AuthenticationPrincipal UserPrincipal principal) {
        requireLogin(principal);
        return Result.ok(notificationService.list(principal.id(), limit, Boolean.TRUE.equals(unread), beforeId));
    }

    @PatchMapping("/read-all")
    public Result<Map<String, Object>> readAll(@AuthenticationPrincipal UserPrincipal principal) {
        requireLogin(principal);
        return Result.ok(notificationService.markAllRead(principal.id()));
    }

    @PatchMapping("/{id}")
    public Result<Map<String, Object>> read(@PathVariable long id,
                                            @AuthenticationPrincipal UserPrincipal principal) {
        requireLogin(principal);
        Map<String, Object> data = notificationService.markRead(principal.id(), id);
        if (data == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "通知不存在或不属于当前账号");
        }
        return Result.ok(data);
    }

    private void requireLogin(UserPrincipal principal) {
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "未登录");
        }
    }
}
