package com.ansu.ai;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/** 调用 ansu-ai 侧车；任何失败都返回 empty，由调用方回退模板生成。 */
@Component
public class AiClient {

    private static final Logger log = LoggerFactory.getLogger(AiClient.class);

    private final ObjectMapper json;
    private final String baseUrl;
    private final String internalToken;
    private final int quizTimeoutMs;
    private final HttpClient http;

    public AiClient(ObjectMapper json,
                    @Value("${ansu.ai.base-url:http://127.0.0.1:8000}") String baseUrl,
                    @Value("${ansu.ai.internal-token:dev-internal-token}") String internalToken,
                    @Value("${ansu.ai.quiz-timeout-ms:60000}") int quizTimeoutMs) {
        this.json = json;
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.internalToken = internalToken;
        this.quizTimeoutMs = quizTimeoutMs;
        this.http = HttpClient.newBuilder()
                // uvicorn 只支持 HTTP/1.1，Java 默认 h2c 升级会被拒（400 Invalid HTTP request）
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofMillis(1500))
                .build();
    }

    public record AiQuestion(String stem, List<String> options, int answerIndex, String explanation,
                             long sourceChunkId, String sourceQuote, String difficulty, String topic,
                             List<String> flags) {
    }

    public record AiResult(String model, long latencyMs, List<AiQuestion> questions) {
    }

    public record AiExplain(String what, String why, String action, boolean guardOk,
                            String model, long latencyMs) {
    }

    public record AiBriefing(String contentMd, String guardJson, String model, long latencyMs) {
    }

    public record AiInsight(String text, String model, long latencyMs) {
    }

    public record AiAnswer(String answer, List<Long> citedChunkIds, String hitSource,
                           String model, long latencyMs, boolean retried) {
    }

    public record AiChat(String answer, String model, long latencyMs) {
    }

    public record AiEmbedding(String model, int dim, List<double[]> vectors) {
    }

    public record RerankDoc(String id, String text) {
    }

    public record RerankHit(String id, double score) {
    }

    /** 精排；失败返回 empty，检索保留混合打分顺序。 */
    public Optional<List<RerankHit>> rerank(String query, List<RerankDoc> documents) {
        if (documents == null || documents.isEmpty()) {
            return Optional.empty();
        }
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("query", query);
            List<Map<String, Object>> docs = new ArrayList<>();
            for (RerankDoc doc : documents) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("id", doc.id());
                item.put("text", doc.text());
                docs.add(item);
            }
            body.put("documents", docs);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/ai/rerank"))
                    .timeout(Duration.ofSeconds(20))
                    .header("Content-Type", "application/json")
                    .header("X-Internal-Token", internalToken)
                    .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)))
                    .build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                log.warn("ansu-ai 重排失败 status={} body={}", response.statusCode(), abbreviate(response.body()));
                return Optional.empty();
            }
            JsonNode results = json.readTree(response.body()).path("data").path("results");
            List<RerankHit> hits = new ArrayList<>();
            for (JsonNode node : results) {
                hits.add(new RerankHit(node.path("id").asText(), node.path("score").asDouble()));
            }
            return hits.isEmpty() ? Optional.empty() : Optional.of(hits);
        } catch (Exception e) {
            log.warn("ansu-ai 重排不可用：{} {}", e.getClass().getSimpleName(), e.getMessage());
            return Optional.empty();
        }
    }

    /** 文本向量；失败返回 empty，检索自动退回关键词。 */
    public Optional<AiEmbedding> embed(List<String> texts) {
        if (texts == null || texts.isEmpty()) {
            return Optional.empty();
        }
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("texts", texts);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/ai/embed"))
                    .timeout(Duration.ofSeconds(30))
                    .header("Content-Type", "application/json")
                    .header("X-Internal-Token", internalToken)
                    .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)))
                    .build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                log.warn("ansu-ai 向量失败 status={} body={}", response.statusCode(), abbreviate(response.body()));
                return Optional.empty();
            }
            JsonNode data = json.readTree(response.body()).path("data");
            List<double[]> vectors = new ArrayList<>();
            for (JsonNode row : data.path("vectors")) {
                double[] vec = new double[row.size()];
                for (int i = 0; i < row.size(); i++) {
                    vec[i] = row.get(i).asDouble();
                }
                vectors.add(vec);
            }
            if (vectors.size() != texts.size()) {
                return Optional.empty();
            }
            return Optional.of(new AiEmbedding(data.path("model").asText("embedding-3"),
                    data.path("dim").asInt(vectors.get(0).length), vectors));
        } catch (Exception e) {
            log.warn("ansu-ai 向量不可用：{} {}", e.getClass().getSimpleName(), e.getMessage());
            return Optional.empty();
        }
    }

    /**
     * 通用对话：闲聊和规定库没覆盖的问题走这里，避免“问你好也不回答”。
     * 侧车不可用时返回 empty，由调用方回退固定话术。
     */
    public Optional<AiChat> chat(String question, String role, List<Map<String, String>> history) {
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("question", question);
            body.put("role", role);
            body.put("history", history == null ? List.of() : history);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/ai/chat"))
                    .timeout(Duration.ofMillis(Math.min(quizTimeoutMs, 45000)))
                    .header("Content-Type", "application/json")
                    .header("X-Internal-Token", internalToken)
                    .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)))
                    .build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                log.warn("ansu-ai 通用对话失败 status={} body={}", response.statusCode(), abbreviate(response.body()));
                return Optional.empty();
            }
            JsonNode root = json.readTree(response.body());
            String answer = root.path("data").path("answer").asText("");
            if (answer.isBlank()) {
                return Optional.empty();
            }
            return Optional.of(new AiChat(answer,
                    root.path("model").asText("glm-4-flash"),
                    root.path("latency_ms").asLong()));
        } catch (java.net.http.HttpTimeoutException e) {
            log.warn("ansu-ai 通用对话超时");
            return Optional.empty();
        } catch (Exception e) {
            log.warn("ansu-ai 通用对话不可用：{} {}", e.getClass().getSimpleName(), e.getMessage());
            return Optional.empty();
        }
    }

    /** 规定问答；侧车不可用或护栏不过返回 empty，由调用方用兜底话术。 */
    public Optional<AiAnswer> qa(Map<String, Object> payload) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/ai/qa"))
                    .timeout(Duration.ofMillis(Math.min(quizTimeoutMs, 45000)))
                    .header("Content-Type", "application/json")
                    .header("X-Internal-Token", internalToken)
                    .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload)))
                    .build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                log.warn("ansu-ai 问答失败 status={} body={}", response.statusCode(), abbreviate(response.body()));
                return Optional.empty();
            }
            JsonNode root = json.readTree(response.body());
            JsonNode data = root.path("data");
            String answer = data.path("answer").asText("");
            if (answer.isBlank()) {
                return Optional.empty();
            }
            List<Long> cited = new ArrayList<>();
            data.path("cited_chunk_ids").forEach(node -> cited.add(node.asLong()));
            return Optional.of(new AiAnswer(answer, cited,
                    data.path("hit_source").asText("rag"),
                    root.path("model").asText("glm-4-flash"),
                    root.path("latency_ms").asLong(),
                    data.path("retried").asBoolean(false)));
        } catch (java.net.http.HttpTimeoutException e) {
            log.warn("ansu-ai 问答超时");
            return Optional.empty();
        } catch (Exception e) {
            log.warn("ansu-ai 问答不可用：{} {}", e.getClass().getSimpleName(), e.getMessage());
            return Optional.empty();
        }
    }

    /** 简报成文；护栏不过或调用失败返回 empty，由调用方用模板。 */
    public Optional<AiBriefing> briefing(Map<String, Object> payload) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/ai/briefing"))
                    .timeout(Duration.ofMillis(quizTimeoutMs))
                    .header("Content-Type", "application/json")
                    .header("X-Internal-Token", internalToken)
                    .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload)))
                    .build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                log.warn("ansu-ai 简报失败 status={} body={}", response.statusCode(), abbreviate(response.body()));
                return Optional.empty();
            }
            JsonNode root = json.readTree(response.body());
            JsonNode data = root.path("data");
            JsonNode guard = data.path("guard");
            boolean ok = guard.path("numbers_from_payload").asBoolean(false)
                    && guard.path("forbidden_words").asBoolean(false)
                    && guard.path("sections_ok").asBoolean(false);
            String content = data.path("content_md").asText("");
            if (!ok || content.length() < 200) {
                log.warn("ansu-ai 简报未过护栏，使用模板 guard={}", guard);
                return Optional.empty();
            }
            return Optional.of(new AiBriefing(content, guard.toString(),
                    root.path("model").asText("glm-4-flash"), root.path("latency_ms").asLong()));
        } catch (java.net.http.HttpTimeoutException e) {
            log.warn("ansu-ai 简报超时");
            return Optional.empty();
        } catch (Exception e) {
            log.warn("ansu-ai 简报不可用：{} {}", e.getClass().getSimpleName(), e.getMessage());
            return Optional.empty();
        }
    }

    /** 数据分析页洞察摘要；失败或超时返回 empty，由调用方用规则模板兜底。 */
    public Optional<AiInsight> insight(Map<String, Object> payload, long timeoutMs) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/ai/analytics-insight"))
                    .timeout(Duration.ofMillis(timeoutMs))
                    .header("Content-Type", "application/json")
                    .header("X-Internal-Token", internalToken)
                    .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload)))
                    .build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                log.warn("ansu-ai 洞察失败 status={} body={}", response.statusCode(), abbreviate(response.body()));
                return Optional.empty();
            }
            JsonNode root = json.readTree(response.body());
            String text = root.path("data").path("text").asText("");
            if (text.isBlank()) {
                return Optional.empty();
            }
            return Optional.of(new AiInsight(text,
                    root.path("model").asText("glm-4-flash"),
                    root.path("latency_ms").asLong()));
        } catch (java.net.http.HttpTimeoutException e) {
            log.warn("ansu-ai 洞察超时 {}ms", timeoutMs);
            return Optional.empty();
        } catch (Exception e) {
            log.warn("ansu-ai 洞察不可用：{} {}", e.getClass().getSimpleName(), e.getMessage());
            return Optional.empty();
        }
    }

    /** 告警三段式解释；护栏不过或调用失败返回 empty，由调用方用模板。 */
    public Optional<AiExplain> explain(Map<String, Object> payload) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/ai/explain"))
                    .timeout(Duration.ofMillis(Math.min(quizTimeoutMs, 30000)))
                    .header("Content-Type", "application/json")
                    .header("X-Internal-Token", internalToken)
                    .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload)))
                    .build();

            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                log.warn("ansu-ai 解释失败 status={} body={}", response.statusCode(), abbreviate(response.body()));
                return Optional.empty();
            }
            JsonNode root = json.readTree(response.body());
            JsonNode data = root.path("data");
            boolean numbersOk = data.path("guard").path("numbers_from_payload").asBoolean(false);
            boolean wordsOk = !data.path("guard").path("forbidden_words").asBoolean(false);
            String what = data.path("what").asText("");
            String why = data.path("why").asText("");
            String action = data.path("action").asText("");
            if (!numbersOk || !wordsOk || what.isBlank() || why.isBlank() || action.isBlank()) {
                log.warn("ansu-ai 解释未过护栏，使用模板 alertId={}", payload.getOrDefault("alert", "?"));
                return Optional.empty();
            }
            return Optional.of(new AiExplain(what, why, action, true,
                    root.path("model").asText("glm-4-flash"), root.path("latency_ms").asLong()));
        } catch (java.net.http.HttpTimeoutException e) {
            log.warn("ansu-ai 解释超时");
            return Optional.empty();
        } catch (Exception e) {
            log.warn("ansu-ai 解释不可用：{} {}", e.getClass().getSimpleName(), e.getMessage());
            return Optional.empty();
        }
    }

    public Optional<AiResult> generateQuiz(String courseType, List<Map<String, Object>> clauses, int count) {
        return generateQuiz(courseType, clauses, count, List.of());
    }

    public Optional<AiResult> generateQuiz(String courseType, List<Map<String, Object>> clauses, int count,
                                           List<String> excludeStems) {
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("course_type", courseType);
            body.put("count", count);
            body.put("clauses", clauses);
            if (excludeStems != null && !excludeStems.isEmpty()) {
                body.put("exclude_stems", excludeStems);
            }

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/ai/quiz/generate"))
                    .timeout(Duration.ofMillis(quizTimeoutMs))
                    .header("Content-Type", "application/json")
                    .header("X-Internal-Token", internalToken)
                    .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)))
                    .build();

            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                log.warn("ansu-ai 出题失败 status={} body={}", response.statusCode(),
                        abbreviate(response.body()));
                return Optional.empty();
            }
            JsonNode data = json.readTree(response.body()).path("data");
            List<AiQuestion> questions = new ArrayList<>();
            for (JsonNode node : data.path("questions")) {
                List<String> options = new ArrayList<>();
                node.path("options").forEach(o -> options.add(o.asText()));
                List<String> flags = new ArrayList<>();
                node.path("flags").forEach(f -> flags.add(f.asText()));
                questions.add(new AiQuestion(
                        node.path("stem").asText(),
                        options,
                        node.path("answer_index").asInt(),
                        node.path("explanation").asText(),
                        node.path("source_chunk_id").asLong(),
                        node.path("source_quote").asText(),
                        node.path("difficulty").asText("medium"),
                        node.path("topic").asText(""),
                        flags));
            }
            if (questions.isEmpty()) {
                log.warn("ansu-ai 返回 0 道题：{}", abbreviate(response.body()));
                return Optional.empty();
            }
            return Optional.of(new AiResult(data.path("model").asText("glm-4-flash"),
                    data.path("latency_ms").asLong(), questions));
        } catch (java.net.http.HttpTimeoutException e) {
            log.warn("ansu-ai 出题超时 {}ms", quizTimeoutMs);
            return Optional.empty();
        } catch (Exception e) {
            log.warn("ansu-ai 不可用：{} {}", e.getClass().getSimpleName(), e.getMessage());
            return Optional.empty();
        }
    }

    private static String abbreviate(String text) {
        if (text == null) {
            return "";
        }
        return text.length() <= 200 ? text : text.substring(0, 200) + "…";
    }
}
