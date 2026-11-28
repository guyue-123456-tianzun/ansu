package com.ansu.counselor;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.ansu.auth.UserPrincipal;
import com.ansu.common.Result;

/** 辅导员端：重点宿舍与教育数据，只读。 */
@RestController
@RequestMapping("/api/counselor")
public class CounselorController {

    private final CounselorService counselorService;

    public CounselorController(CounselorService counselorService) {
        this.counselorService = counselorService;
    }

    @GetMapping("/overview")
    public Result<Map<String, Object>> overview(@AuthenticationPrincipal UserPrincipal principal) {
        if (principal == null || !List.of("counselor", "manager", "admin").contains(principal.role())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "需要辅导员、宿管或管理员角色");
        }
        return Result.ok(counselorService.overview());
    }
}
