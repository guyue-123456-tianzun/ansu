package com.ansu.analytics;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class InsightGuardTest {

    private static final List<String> BANNED = List.of("http", "script");

    private static Map<String, Object> samplePayload() {
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("window_days", 7);
        stats.put("total", 86);
        stats.put("hit_rate", 48.8);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("stats", stats);
        payload.put("top_articles", List.of(Map.of("article_no", "第四条", "count", 12)));
        payload.put("gap_questions", List.of(Map.of("question", "我在314宿舍 999W 能用吗", "count", 3)));
        return payload;
    }

    @Test
    void passesWhenNumbersComeFromWhitelist() {
        Set<String> allowed = InsightGuard.collectNumbers(samplePayload());
        InsightGuard.Check ok = InsightGuard.check(
                "近 7 天共 86 次提问，整体命中率 48.8%，被引用最多的是第四条（12 次）。", allowed, BANNED, 200);
        assertThat(ok.passed()).isTrue();
        assertThat(ok.text()).startsWith("近 7 天");
        assertThat(InsightGuard.check("命中率 48.80%", allowed, BANNED, 200).passed()).isTrue();
    }

    @Test
    void questionTextNumbersAreNotWhitelisted() {
        Set<String> allowed = InsightGuard.collectNumbers(samplePayload());
        InsightGuard.Check bad = InsightGuard.check("有学生问 999W 的电器能不能用", allowed, BANNED, 200);
        assertThat(bad.passed()).isFalse();
        assertThat(bad.reason()).startsWith("invented_number");
    }

    @Test
    void rejectsEmptyTooLongForbiddenAndBanned() {
        Set<String> allowed = Set.of("7");
        assertThat(InsightGuard.check("   ", allowed, BANNED, 200).passed()).isFalse();
        assertThat(InsightGuard.check("7 ".repeat(150), allowed, BANNED, 200).reason()).isEqualTo("too_long");
        assertThat(InsightGuard.check("请点击 <script> 标签", allowed, BANNED, 200).passed()).isFalse();
        assertThat(InsightGuard.check("访问 http 查看 7", allowed, BANNED, 200).reason()).startsWith("banned_word");
        assertThat(InsightGuard.check("**重点** 7", allowed, BANNED, 200).passed()).isFalse();
    }

    @Test
    void foldsWhitespaceIntoOneLine() {
        InsightGuard.Check folded = InsightGuard.check("第一行\n第二行 7", Set.of("7"), List.of(), 200);
        assertThat(folded.passed()).isTrue();
        assertThat(folded.text()).isEqualTo("第一行 第二行 7");
    }
}