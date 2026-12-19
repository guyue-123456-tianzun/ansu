package com.ansu.qa;

import java.util.Map;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.ansu.auth.UserPrincipal;
import com.ansu.common.Result;
import com.fasterxml.jackson.databind.ObjectMapper;

/** 规定问答：学生、宿管、管理员都可以问，回答必须带条款依据。 */
@RestController
@RequestMapping("/api/qa")
public class QaController {

    private final QaService qaService;
    private final ObjectMapper json;

    public QaController(QaService qaService, ObjectMapper json) {
        this.qaService = qaService;
        this.json = json;
    }

    @PostMapping
    public Result<Map<String, Object>> ask(@RequestBody QaService.AskRequest request,
                                           @AuthenticationPrincipal UserPrincipal principal) {
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "请先登录");
        }
        return Result.ok(qaService.ask(principal, request.question()));
    }

    /**
     * SSE 版本：先发 meta（引用/来源），再按片段推正文，最后 done。
     * 前端用 fetch 读取 ReadableStream；失败时回退到 POST /api/qa。
     */
    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> stream(@RequestBody QaService.AskRequest request,
                                             @AuthenticationPrincipal UserPrincipal principal) {
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "请先登录");
        }
        // 超时略大于前端 30s 的 AbortController，留出收尾余量
        SseEmitter emitter = new SseEmitter(45_000L);
        java.util.concurrent.CompletableFuture.runAsync(() -> {
            try {
                Map<String, Object> data = qaService.ask(principal, request.question());
                Map<String, Object> meta = new java.util.LinkedHashMap<>();
                meta.put("hit_source", data.get("hit_source"));
                meta.put("citations", data.get("citations"));
                meta.put("latency_ms", data.get("latency_ms"));
                meta.put("model", data.get("model"));
                emitter.send(SseEmitter.event().name("meta").data(json.writeValueAsString(meta)));

                // 不再在服务端 sleep 模拟打字：逐字节奏交给前端打字机控制，
                // 这样连接能尽快推完并释放，长回答的显示时长也更稳定。
                String answer = String.valueOf(data.get("answer"));
                for (int i = 0; i < answer.length(); i += 8) {
                    String chunk = answer.substring(i, Math.min(answer.length(), i + 8));
                    emitter.send(SseEmitter.event().name("delta").data(chunk));
                }
                emitter.send(SseEmitter.event().name("done").data("[DONE]"));
                emitter.complete();
            } catch (Exception e) {
                // 客户端主动断开（AbortController/cancel）属于正常情况：
                // 能发就发一个 error 事件并正常 complete，避免 completeWithError 触发无意义的错误分派。
                try {
                    emitter.send(SseEmitter.event().name("error")
                            .data("问答流中断，请重试"));
                } catch (Exception ignored) {
                    // client already disconnected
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
}
