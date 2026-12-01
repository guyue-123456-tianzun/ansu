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
        SseEmitter emitter = new SseEmitter(60_000L);
        java.util.concurrent.CompletableFuture.runAsync(() -> {
            try {
                Map<String, Object> data = qaService.ask(principal, request.question());
                Map<String, Object> meta = new java.util.LinkedHashMap<>();
                meta.put("hit_source", data.get("hit_source"));
                meta.put("citations", data.get("citations"));
                meta.put("latency_ms", data.get("latency_ms"));
                meta.put("model", data.get("model"));
                emitter.send(SseEmitter.event().name("meta").data(json.writeValueAsString(meta)));

                String answer = String.valueOf(data.get("answer"));
                for (int i = 0; i < answer.length(); i += 4) {
                    String chunk = answer.substring(i, Math.min(answer.length(), i + 4))
                            .replace("\n", " ");
                    emitter.send(SseEmitter.event().name("delta").data(chunk));
                    Thread.sleep(22L);
                }
                emitter.send(SseEmitter.event().name("done").data("[DONE]"));
                emitter.complete();
            } catch (Exception e) {
                try {
                    emitter.send(SseEmitter.event().name("error")
                            .data("问答流中断，请重试"));
                } catch (Exception ignored) {
                    // client already disconnected
                }
                emitter.completeWithError(e);
            }
        });
        return ResponseEntity.ok()
                .header("Cache-Control", "no-cache")
                .header("X-Accel-Buffering", "no")
                .body(emitter);
    }
}
