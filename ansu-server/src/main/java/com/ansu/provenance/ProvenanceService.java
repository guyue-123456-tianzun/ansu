package com.ansu.provenance;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.ansu.common.TimeUtil;
import com.ansu.safety.ThresholdService;

/** 数据凭证：说明页面上的数字从哪来、用了哪个模型与规则版本。只读。 */
@Service
public class ProvenanceService {

    private final JdbcTemplate jdbc;
    private final ThresholdService thresholds;
    private final String chatModel;
    private final String embeddingModel;
    private final String rerankModel;

    public ProvenanceService(JdbcTemplate jdbc, ThresholdService thresholds,
                             @Value("${ansu.ai.chat-model:glm-4-flash}") String chatModel,
                             @Value("${ansu.ai.embedding-model:bge-small-zh-v1.5}") String embeddingModel,
                             @Value("${ansu.ai.rerank-model:bge-reranker-v2-m3-int8}") String rerankModel) {
        this.jdbc = jdbc;
        this.thresholds = thresholds;
        this.chatModel = chatModel;
        this.embeddingModel = embeddingModel;
        this.rerankModel = rerankModel;
    }

    public Map<String, Object> overview() {
        Map<String, Object> counts = new LinkedHashMap<>();
        counts.put("alerts", count("SELECT COUNT(*) FROM alert_log"));
        counts.put("appeals", count("SELECT COUNT(*) FROM appeal"));
        counts.put("quiz_papers", count("SELECT COUNT(*) FROM quiz_paper"));
        counts.put("briefings", count("SELECT COUNT(*) FROM briefing"));
        counts.put("repairs", count("SELECT COUNT(*) FROM repair_ticket"));
        counts.put("qa_logs", count("SELECT COUNT(*) FROM qa_log"));
        counts.put("regulations", count("SELECT COUNT(*) FROM regulation_document"));
        counts.put("chunks", count("SELECT COUNT(*) FROM regulation_chunk"));

        List<Map<String, Object>> documents = jdbc.queryForList("""
                SELECT d.title, d.version, d.status, d.created_at,
                       COUNT(c.id) AS chunks,
                       SUM(CASE WHEN c.embedding_json IS NOT NULL THEN 1 ELSE 0 END) AS embedded,
                       MAX(c.embedding_model) AS embedding_model
                FROM regulation_document d
                LEFT JOIN regulation_chunk c ON c.document_id = d.id
                GROUP BY d.id
                ORDER BY d.id
                """);

        Map<String, Object> ai = new LinkedHashMap<>();
        ai.put("chat_model", chatModel);
        ai.put("embedding_model", embeddingModel);
        ai.put("rerank_model", rerankModel);
        ai.put("rerank_enabled", false);
        ai.put("guards", List.of("数字必须来自输入", "引用必须来自检索片段", "禁用绝对化表述", "失败回退模板"));

        List<Map<String, Object>> migrations = jdbc.queryForList("""
                SELECT version, description, installed_on FROM flyway_schema_history
                ORDER BY installed_rank DESC LIMIT 8
                """);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("generated_at", TimeUtil.iso(LocalDateTime.now(TimeUtil.ZONE)));
        data.put("rule_version", thresholds.version());
        data.put("counts", counts);
        data.put("documents", documents);
        data.put("ai", ai);
        data.put("migrations", new ArrayList<>(migrations));
        return data;
    }

    private int count(String sql) {
        Integer value = jdbc.queryForObject(sql, Integer.class);
        return value == null ? 0 : value;
    }
}
