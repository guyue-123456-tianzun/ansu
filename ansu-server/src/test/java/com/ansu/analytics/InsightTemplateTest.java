package com.ansu.analytics;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class InsightTemplateTest {

    private static Map<String, Object> fullSnapshot() {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("window_days", 7);
        p.put("total", 86);
        p.put("hit_rate", 48.8);
        p.put("prev_hit_rate", 45.2);
        p.put("prev_total", 74);
        p.put("regulation_hit_rate", 84.2);
        p.put("prev_regulation_hit_rate", 84.2);
        p.put("top_articles", List.of(Map.of("document_title", "用电安全管理规定", "article_no", "第四条", "count", 12)));
        p.put("down", 5);
        p.put("down_reasons", List.of(Map.of("reason", "回答不完整", "count", 3)));
        return p;
    }

    @Test
    void rendersEmptyState() {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("window_days", 7);
        p.put("total", 0);
        assertThat(InsightTemplate.render(p)).isEqualTo("近 7 天暂无提问记录。");
    }

    @Test
    void rendersFullSummary() {
        assertThat(InsightTemplate.render(fullSnapshot())).isEqualTo(
                "近 7 天共 86 次提问，整体命中率 48.8%（较上期 +3.6pp），规定命中率 84.2%（较上期持平）。"
                        + "被引用最多的是《用电安全管理规定》第四条（12 次）。点踩 5 次，主要原因：回答不完整。");
    }

    @Test
    void omitsCompareWhenPreviousPeriodIsEmpty() {
        Map<String, Object> p = fullSnapshot();
        p.put("prev_total", 0);
        p.put("top_articles", List.of());
        p.put("down", 0);
        String text = InsightTemplate.render(p);
        assertThat(text).doesNotContain("较上期").doesNotContain("被引用最多").doesNotContain("点踩");
        assertThat(text).isEqualTo("近 7 天共 86 次提问，整体命中率 48.8%，规定命中率 84.2%。");
    }

    @Test
    void renderRangeHandlesEmptyAndSummary() {
        assertThat(InsightTemplate.renderRange(Map.of("total", 0))).isEqualTo("统计区间暂无提问记录。");
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("total", 30);
        stats.put("hit_rate", 60.0);
        stats.put("regulation_hit_rate", 80.0);
        stats.put("top_gap", Map.of("document_title", "违规电器认定办法", "article_no", "第五条", "count", 4));
        stats.put("down", 2);
        stats.put("top_reason", Map.of("reasons", "答非所问", "count", 1));
        assertThat(InsightTemplate.renderRange(stats)).isEqualTo(
                "共 30 次提问，整体命中率 60%，规定命中率 80%。被引用最多的是《违规电器认定办法》第五条（4 次）。点踩 2 次，主要原因：答非所问。");
    }
}