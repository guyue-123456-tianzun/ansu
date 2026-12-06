package com.ansu.alert;

import java.util.Map;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.ansu.auth.UserPrincipal;
import com.ansu.common.Result;

/** 宿管对告警的主动处置接口。 */
@RestController
@RequestMapping("/api/manager/alerts")
public class AlertDispositionController {

    private final AlertDispositionService dispositionService;

    public AlertDispositionController(AlertDispositionService dispositionService) {
        this.dispositionService = dispositionService;
    }

    public record HandleRequest(String note) {
    }

    public record RepairRequest(String category, String description) {
    }

    /** 标记已处置：结束待办，不改用电与扣分。 */
    @PostMapping("/{id}/acknowledge")
    public Result<Map<String, Object>> acknowledge(@PathVariable long id,
                                                   @RequestBody(required = false) HandleRequest request,
                                                   @AuthenticationPrincipal UserPrincipal principal) {
        String note = request == null ? null : request.note();
        return Result.ok(dispositionService.acknowledge(id, principal, note));
    }

    /** 直接恢复用电：保留扣分与违规记录。 */
    @PostMapping("/{id}/restore")
    public Result<Map<String, Object>> restore(@PathVariable long id,
                                               @RequestBody(required = false) HandleRequest request,
                                               @AuthenticationPrincipal UserPrincipal principal) {
        String note = request == null ? null : request.note();
        return Result.ok(dispositionService.restore(id, principal, note));
    }

    /** 转报修工单：由维修闭环后再处置告警。 */
    @PostMapping("/{id}/to-repair")
    public Result<Map<String, Object>> toRepair(@PathVariable long id,
                                                @RequestBody RepairRequest request,
                                                @AuthenticationPrincipal UserPrincipal principal) {
        return Result.ok(dispositionService.toRepair(id, principal,
                request == null ? null : request.category(),
                request == null ? null : request.description()));
    }
}
