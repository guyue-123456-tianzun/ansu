package com.ansu.dashboard;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.ansu.auth.UserPrincipal;
import com.ansu.common.Result;
import com.ansu.notify.NotificationService;

@RestController
@RequestMapping("/api")
public class DashboardController {

    private final QueryService queryService;
    private final NotificationService notificationService;

    public DashboardController(QueryService queryService, NotificationService notificationService) {
        this.queryService = queryService;
        this.notificationService = notificationService;
    }

    @GetMapping("/buildings")
    public Result<List<Map<String, Object>>> buildings(@AuthenticationPrincipal UserPrincipal principal) {
        requireStaff(principal);
        return Result.ok(List.of(Map.of(
                "id", 1,
                "code", "B1",
                "name", "1 号楼",
                "dorm_count", queryService.dorms().size()
        )));
    }

    @GetMapping("/dorms")
    public Result<List<Map<String, Object>>> dorms(@AuthenticationPrincipal UserPrincipal principal) {
        requireStaff(principal);
        return Result.ok(queryService.dorms());
    }

    @GetMapping("/load")
    public Result<List<Map<String, Object>>> load(@RequestParam long dormId,
                                                  @RequestParam(defaultValue = "60") int minutes,
                                                  @AuthenticationPrincipal UserPrincipal principal) {
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "请先登录");
        }
        if ("student".equals(principal.role())
                && (principal.dormId() == null || principal.dormId() != dormId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "只能查看本宿舍负荷");
        }
        return Result.ok(queryService.load(dormId, minutes));
    }

    @GetMapping("/dashboard/summary")
    public Result<Map<String, Object>> summary(@AuthenticationPrincipal UserPrincipal principal) {
        requireStaff(principal);
        Map<String, Object> data = queryService.summary();
        if (principal != null) {
            data.put("unread_notifications", notificationService.unreadCount(principal.id()));
        }
        return Result.ok(data);
    }

    @GetMapping("/alerts")
    public Result<List<Map<String, Object>>> alerts(@RequestParam(defaultValue = "50") int limit,
                                                     @AuthenticationPrincipal UserPrincipal principal) {
        requireStaff(principal);
        return Result.ok(queryService.alerts(limit));
    }

    @GetMapping("/alerts/{id}")
    public Result<Map<String, Object>> alertDetail(@PathVariable long id,
                                                   @AuthenticationPrincipal UserPrincipal principal) {
        requireStaff(principal);
        Map<String, Object> data = queryService.alertDetail(id, null);
        if (data == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "告警不存在");
        }
        return Result.ok(data);
    }

    private void requireStaff(UserPrincipal principal) {
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "请先登录");
        }
        if ("student".equals(principal.role())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "仅宿管/管理员可访问");
        }
    }
}
