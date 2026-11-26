package com.ansu.briefing;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.ansu.auth.UserPrincipal;
import com.ansu.common.Result;

/** 简报中心：生成、列表、预览、确认与导出 Markdown。 */
@RestController
@RequestMapping("/api/admin/briefings")
public class BriefingController {

    private final BriefingService briefingService;

    public BriefingController(BriefingService briefingService) {
        this.briefingService = briefingService;
    }

    @GetMapping
    public Result<List<Map<String, Object>>> list(@RequestParam(required = false) String type,
                                                  @RequestParam(defaultValue = "30") int limit,
                                                  @AuthenticationPrincipal UserPrincipal principal) {
        requireManager(principal);
        return Result.ok(briefingService.list(type, limit));
    }

    @GetMapping("/{id}")
    public Result<Map<String, Object>> detail(@PathVariable long id,
                                              @AuthenticationPrincipal UserPrincipal principal) {
        requireManager(principal);
        return Result.ok(briefingService.detail(id));
    }

    @PostMapping("/generate")
    public Result<Map<String, Object>> generate(@RequestBody(required = false) BriefingService.GenerateRequest request,
                                                @AuthenticationPrincipal UserPrincipal principal) {
        requireManager(principal);
        return Result.ok(briefingService.generate(request, principal));
    }

    @PostMapping("/{id}/confirm")
    public Result<Map<String, Object>> confirm(@PathVariable long id,
                                               @AuthenticationPrincipal UserPrincipal principal) {
        requireManager(principal);
        return Result.ok(briefingService.confirm(id));
    }

    @GetMapping("/{id}/download")
    public ResponseEntity<byte[]> download(@PathVariable long id,
                                           @AuthenticationPrincipal UserPrincipal principal) {
        requireManager(principal);
        Map<String, Object> detail = briefingService.detail(id);
        String content = String.valueOf(detail.get("content_md"));
        byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        String filename = "ansu-briefing-" + detail.get("date") + "-" + detail.get("type") + ".md";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(filename).build().toString())
                .contentType(new MediaType("text", "markdown", StandardCharsets.UTF_8))
                .body(bytes);
    }

    private void requireManager(UserPrincipal principal) {
        if (principal == null || !List.of("manager", "admin").contains(principal.role())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "需要宿管或管理员角色");
        }
    }
}
