package com.ansu.regulation;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.ansu.auth.UserPrincipal;
import com.ansu.common.Result;

/**
 * 规定库：上传、解析分块、重新索引、归档与关键词检索。
 * 只对宿管 / 管理员开放。
 */
@RestController
@RequestMapping("/api/admin/regulations")
public class RegulationController {

    private final RegulationService regulationService;

    public RegulationController(RegulationService regulationService) {
        this.regulationService = regulationService;
    }

    @GetMapping
    public Result<List<Map<String, Object>>> list(@AuthenticationPrincipal UserPrincipal principal) {
        requireManager(principal);
        return Result.ok(regulationService.list());
    }

    @GetMapping("/{id}")
    public Result<Map<String, Object>> detail(@PathVariable long id,
                                              @RequestParam(defaultValue = "30") int chunkLimit,
                                              @AuthenticationPrincipal UserPrincipal principal) {
        requireManager(principal);
        return Result.ok(regulationService.detail(id, chunkLimit));
    }

    @PostMapping
    public Result<Map<String, Object>> upload(@RequestParam("file") MultipartFile file,
                                              @RequestParam(required = false) String title,
                                              @RequestParam(required = false) String category,
                                              @RequestParam(required = false) String version,
                                              @RequestParam(required = false) String effectiveFrom,
                                              @AuthenticationPrincipal UserPrincipal principal) {
        requireManager(principal);
        LocalDate effective = null;
        if (effectiveFrom != null && !effectiveFrom.isBlank()) {
            try {
                effective = LocalDate.parse(effectiveFrom);
            } catch (Exception e) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "effectiveFrom 需为 yyyy-MM-dd");
            }
        }
        return Result.ok(regulationService.upload(file, title, category, version, effective, principal));
    }

    @PostMapping("/{id}/reindex")
    public Result<Map<String, Object>> reindex(@PathVariable long id,
                                               @AuthenticationPrincipal UserPrincipal principal) {
        requireManager(principal);
        return Result.ok(regulationService.reindex(id));
    }

    @DeleteMapping("/{id}")
    public Result<Map<String, Object>> archive(@PathVariable long id,
                                               @AuthenticationPrincipal UserPrincipal principal) {
        requireManager(principal);
        return Result.ok(regulationService.archive(id));
    }

    /** 永久删除：连同分块、解析任务和源文件一起清掉，不可恢复。 */
    @DeleteMapping("/{id}/purge")
    public Result<Map<String, Object>> purge(@PathVariable long id,
                                             @AuthenticationPrincipal UserPrincipal principal) {
        requireManager(principal);
        return Result.ok(regulationService.purge(id));
    }

    @GetMapping("/search")
    public Result<Map<String, Object>> search(@RequestParam String q,
                                              @RequestParam(defaultValue = "10") int limit,
                                              @RequestParam(required = false) Long documentId,
                                              @AuthenticationPrincipal UserPrincipal principal) {
        requireManager(principal);
        // 宿管端检索需要展示完整条文，配合前端整页滚动查看
        return Result.ok(regulationService.search(q, limit, documentId, true));
    }

    private void requireManager(UserPrincipal principal) {
        if (principal == null || !List.of("manager", "admin").contains(principal.role())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "需要宿管或管理员角色");
        }
    }
}
