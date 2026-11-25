package com.ansu.quiz;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.ansu.auth.UserPrincipal;
import com.ansu.common.Result;

/** 出题工作台：生成 A/B 卷、逐题审核、发布/退役。仅宿管与管理员。 */
@RestController
@RequestMapping("/api/admin/quizzes")
public class QuizController {

    private final QuizService quizService;

    public QuizController(QuizService quizService) {
        this.quizService = quizService;
    }

    @GetMapping
    public Result<List<Map<String, Object>>> list(@RequestParam(required = false) String status,
                                                  @AuthenticationPrincipal UserPrincipal principal) {
        requireManager(principal);
        return Result.ok(quizService.list(status));
    }

    @GetMapping("/{id}")
    public Result<Map<String, Object>> detail(@PathVariable long id,
                                              @AuthenticationPrincipal UserPrincipal principal) {
        requireManager(principal);
        return Result.ok(quizService.detail(id));
    }

    @PostMapping("/generate")
    public Result<Map<String, Object>> generate(@RequestBody QuizService.GenerateRequest request,
                                                @AuthenticationPrincipal UserPrincipal principal) {
        requireManager(principal);
        return Result.ok(quizService.generate(request, principal));
    }

    @PatchMapping("/questions/{id}")
    public Result<Map<String, Object>> edit(@PathVariable long id,
                                            @RequestBody QuizService.QuestionEdit edit,
                                            @AuthenticationPrincipal UserPrincipal principal) {
        requireManager(principal);
        return Result.ok(quizService.editQuestion(id, edit, principal));
    }

    @PostMapping("/questions/{id}/review")
    public Result<Map<String, Object>> review(@PathVariable long id,
                                              @RequestBody QuizService.ReviewRequest request,
                                              @AuthenticationPrincipal UserPrincipal principal) {
        requireManager(principal);
        return Result.ok(quizService.review(id, request, principal));
    }

    @PostMapping("/{id}/publish")
    public Result<Map<String, Object>> publish(@PathVariable long id,
                                               @AuthenticationPrincipal UserPrincipal principal) {
        requireManager(principal);
        return Result.ok(quizService.publish(id, principal));
    }

    @PostMapping("/{id}/retire")
    public Result<Map<String, Object>> retire(@PathVariable long id,
                                              @AuthenticationPrincipal UserPrincipal principal) {
        requireManager(principal);
        return Result.ok(quizService.retire(id));
    }

    private void requireManager(UserPrincipal principal) {
        if (principal == null || !List.of("manager", "admin").contains(principal.role())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "需要宿管或管理员角色");
        }
    }
}
