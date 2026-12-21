package com.ansu.analytics;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.ansu.auth.UserPrincipal;
import com.ansu.common.Result;

/** 数据分析：问答质量与运营指标，仅宿管/管理员可见。 */
@RestController
@RequestMapping("/api/admin/analytics")
public class AnalyticsController {

    private final AnalyticsService analyticsService;
    private final QaLibraryService qaLibraryService;

    public AnalyticsController(AnalyticsService analyticsService, QaLibraryService qaLibraryService) {
        this.analyticsService = analyticsService;
        this.qaLibraryService = qaLibraryService;
    }

    @GetMapping("/overview")
    public Result<Map<String, Object>> overview(@RequestParam(defaultValue = "7") int days,
                                                @AuthenticationPrincipal UserPrincipal principal) {
        if (principal == null || !List.of("manager", "admin").contains(principal.role())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "需要宿管或管理员角色");
        }
        return Result.ok(analyticsService.overview(days));
    }

    /** 提问总库：所有历史问答，支持关键词/来源筛选与分页。 */
    @GetMapping("/qa-library")
    public Result<Map<String, Object>> library(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String source,
            @RequestParam(required = false) String article,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal UserPrincipal principal) {
        requireManager(principal);
        return Result.ok(qaLibraryService.library(keyword, source, article, page, size));
    }

    /** 高频疑问：最常被引用/追问的规定条款，实时随提问变化。 */
    @GetMapping("/confusion")
    public Result<Map<String, Object>> confusion(@RequestParam(defaultValue = "30") int days,
                                                  @AuthenticationPrincipal UserPrincipal principal) {
        requireManager(principal);
        return Result.ok(qaLibraryService.confusion(days));
    }

    /** 知识缺口：未命中的规定问题、域外问题与点踩反馈，作为补同义词/补规定/补模板的线索。 */
    @GetMapping("/knowledge-gaps")
    public Result<Map<String, Object>> knowledgeGaps(@RequestParam(defaultValue = "30") int days,
                                                      @AuthenticationPrincipal UserPrincipal principal) {
        requireManager(principal);
        return Result.ok(analyticsService.knowledgeGaps(days));
    }

    private void requireManager(UserPrincipal principal) {
        if (principal == null || !List.of("manager", "admin").contains(principal.role())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "需要宿管或管理员角色");
        }
    }
}
