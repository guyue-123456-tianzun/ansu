package com.ansu.dorm;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.ansu.auth.UserPrincipal;
import com.ansu.common.Result;

/**
 * 寝室锁定管理。按规格「锁定中仅管理员解锁」，这里只放行 admin。
 */
@RestController
@RequestMapping("/api/manager/dorms")
public class DormAdminController {

    private final DormLockService lockService;

    public DormAdminController(DormLockService lockService) {
        this.lockService = lockService;
    }

    public record UnlockRequest(String reason) {
    }

    @PostMapping("/{id}/unlock")
    public Result<Map<String, Object>> unlock(@PathVariable long id,
                                              @RequestBody(required = false) UnlockRequest request,
                                              @AuthenticationPrincipal UserPrincipal principal) {
        if (principal == null || !"admin".equals(principal.role())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "只有管理员可以解锁");
        }
        String reason = request == null ? null : request.reason();
        return Result.ok(lockService.unlock(id, principal, reason));
    }
}
