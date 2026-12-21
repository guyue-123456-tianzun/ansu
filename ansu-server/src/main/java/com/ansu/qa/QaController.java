package com.ansu.qa;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.ansu.auth.UserPrincipal;
import com.ansu.common.Result;
import com.fasterxml.jackson.databind.ObjectMapper;

/** 小安问答：规定问答、本宿舍状态、能力自述与域外拒答都走这里。 */
@RestController
@RequestMapping("/api/qa")
public class QaController {

    private final QaService qaService;
    private final QaFeedbackService feedbackService;
    private final ObjectMapper json;

    public QaController(QaService qaService, QaFeedbackService feedbackService, ObjectMapper json) {
        this.qaService = qaService;
        this.feedbackService = feedbackService;
        this.json = json;
    }

    @PostMapping
    public Result<Map<String, Object>> ask(@RequestBody QaService.AskRequest request,
                                           @AuthenticationPrincipal UserPrincipal principal) {
        requireLogin(principal);
        return Result.ok(qaService.ask(principal, request.question(), request.history(), QaService.StageSink.NOOP));
    }

    /** 能力目录：前端欢迎页、能力自述模板、域外拒答共用一份配置；按角色返回学生版或宿管/管理员版。 */
    @GetMapping("/capabilities")
    public Result<Map<String, Object>> capabilities(@AuthenticationPrincipal UserPrincipal principal) {
        requireLogin(principal);
        return Result.ok(QaCatalog.payload(principal.role()));
    }

    public record FeedbackRequest(String request_id, String rating, List<String> reasons) {
    }

    /** 回答反馈：up / down 保存，none 撤销。 */
    @PostMapping("/feedback")
    public Result<Map<String, Object>> feedback(@RequestBody FeedbackRequest request,
                                                @AuthenticationPrincipal UserPrincipal principal) {
        requireLogin(principal);
        return Result.ok(feedbackService.save(principal, request.request_id(), request.rating(), request.reasons()));
    }

    /**
     * SSE 版本：status（阶段与计时）→ meta（引用/来源/request_id）→ delta（正文）→ done（总耗时）。
     * delta 的 data 是 JSON 字符串，保证换行不会破坏 SSE 分行。
     * 服务端不再 sleep 模拟打字：逐字节奏交给前端打字机控制，连接尽快推完并释放。
     */
    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> stream(@RequestBody QaService.AskRequest request,
                                             @AuthenticationPrincipal UserPrincipal principal) {
        requireLogin(principal);
        SseEmitter emitter = new SseEmitter(60_000L);
        AtomicBoolean cancelled = new AtomicBoolean(false);
        emitter.onCompletion(() -> cancelled.set(true));
        emitter.onTimeout(() -> cancelled.set(true));
        emitter.onError(e -> cancelled.set(true));
        long streamStart = System.currentTimeMillis();

        CompletableFuture.runAsync(() -> {
            try {
                Map<String, Object> data = qaService.ask(principal, request.question(), request.history(),
                        (phase, label, done, elapsedMs) -> {
                            Map<String, Object> status = new LinkedHashMap<>();
                            status.put("phase", phase);
                            status.put("label", label);
                            status.put("done", done);
                            status.put("elapsed_ms", elapsedMs);
                            send(emitter, cancelled, "status", toJson(status));
                        });
                if (cancelled.get()) {
                    emitter.complete();
                    return;
                }

                Map<String, Object> meta = new LinkedHashMap<>();
                meta.put("hit_source", data.get("hit_source"));
                meta.put("intent", data.get("intent"));
                meta.put("citations", data.get("citations"));
                meta.put("links", data.get("links"));
                meta.put("latency_ms", data.get("latency_ms"));
                meta.put("model", data.get("model"));
                meta.put("request_id", data.get("request_id"));
                meta.put("trace", data.get("trace"));
                send(emitter, cancelled, "meta", toJson(meta));

                String answer = String.valueOf(data.get("answer"));
                for (int i = 0; i < answer.length() && !cancelled.get(); i += 8) {
                    String chunk = answer.substring(i, Math.min(answer.length(), i + 8));
                    send(emitter, cancelled, "delta", toJson(chunk));
                }
                if (!cancelled.get()) {
                    Map<String, Object> done = new LinkedHashMap<>();
                    done.put("request_id", data.get("request_id"));
                    done.put("elapsed_ms", System.currentTimeMillis() - streamStart);
                    send(emitter, cancelled, "done", toJson(done));
                }
                emitter.complete();
            } catch (Exception e) {
                // 客户端主动断开（停止生成）属于正常情况：能发就补一个 error 事件，然后正常 complete，
                // 避免 completeWithError 触发无意义的错误分派。
                if (!cancelled.get()) {
                    send(emitter, cancelled, "error", "问答流中断，请重试");
                }
                try {
                    emitter.complete();
                } catch (Exception ignored) {
                    // already completed
                }
            }
        });
        return ResponseEntity.ok()
                .header("Cache-Control", "no-cache")
                .header("X-Accel-Buffering", "no")
                .body(emitter);
    }

    private void send(SseEmitter emitter, AtomicBoolean cancelled, String name, String data) {
        if (cancelled.get()) {
            return;
        }
        try {
            emitter.send(SseEmitter.event().name(name).data(data, MediaType.TEXT_PLAIN));
        } catch (Exception e) {
            // 客户端已断开（例如点了停止）：置位后主循环会尽快退出，不再继续写
            cancelled.set(true);
        }
    }

    private String toJson(Object value) {
        try {
            return json.writeValueAsString(value);
        } catch (Exception e) {
            return "\"\"";
        }
    }

    private void requireLogin(UserPrincipal principal) {
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "请先登录");
        }
    }
}