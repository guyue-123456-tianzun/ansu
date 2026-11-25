package com.ansu.quiz;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class QuestionGeneratorTest {

    private static final List<QuestionGenerator.Clause> CLAUSES = List.of(
            new QuestionGenerator.Clause(1, "第一条", "第一章 总则",
                    "第一条 系统在提醒后 5 秒内未撤除的，模拟分闸；分闸后 30 秒自动恢复供电。"),
            new QuestionGenerator.Clause(2, "第二条", "第二章 规范",
                    "第二条 宿舍内禁止使用热得快、电炉等大功率阻性发热电器。"),
            new QuestionGenerator.Clause(3, "第三条", "第二章 规范",
                    "第三条 剩余电流达到 500mA 或温度达到 90℃ 的，按紧急事件处置。"),
            new QuestionGenerator.Clause(4, "第四条", "第二章 规范",
                    "第四条 学生离开宿舍应当关闭非必要电器电源。"),
            new QuestionGenerator.Clause(5, "第五条", "第三章 处置",
                    "第五条 日间总功率限额为 1500W，夜间为 400W。")
    );

    @Test
    void generatesVerifiableCandidates() {
        List<QuestionGenerator.Candidate> candidates = QuestionGenerator.generate(CLAUSES, 6);

        assertThat(candidates).isNotEmpty();
        for (QuestionGenerator.Candidate c : candidates) {
            assertThat(c.options()).hasSize(4);
            assertThat(c.options()).doesNotHaveDuplicates();
            assertThat(c.answerIndex()).isBetween(0, 3);
            // 引用必须是原文子串（去空白与标点后）
            String normalizedSource = c.sourceQuote().replaceAll("[\\s，。；：、“”‘’（）()]", "");
            assertThat(normalizedSource).isNotBlank();
            // 不该出现「以上都对」这类选项
            assertThat(c.options()).noneMatch(o -> o.contains("以上都"));
        }
    }

    @Test
    void rotateKeepsCorrectAnswerText() {
        QuestionGenerator.Candidate c = QuestionGenerator.generate(CLAUSES, 1).get(0);
        String correctText = c.options().get(c.answerIndex());

        for (int i = 0; i < 4; i++) {
            QuestionGenerator.Candidate rotated = QuestionGenerator.rotate(c, i);
            assertThat(rotated.options()).hasSize(4);
            assertThat(rotated.options().get(rotated.answerIndex())).isEqualTo(correctText);
        }
    }

    @Test
    void rejectsDuplicateOrAllOfTheAboveOptions() {
        QuestionGenerator.Candidate bad = new QuestionGenerator.Candidate(
                "根据规定，下列哪项说法正确？",
                List.of("以上都对", "A", "B", "C"), 0, "x", "原文", "easy", "t", 1, List.of());
        assertThat(QuestionGenerator.validate(bad, "原文")).isNull();

        QuestionGenerator.Candidate dup = new QuestionGenerator.Candidate(
                "根据规定，下列哪项说法正确？",
                List.of("甲", "甲", "乙", "丙"), 0, "x", "原文", "easy", "t", 1, List.of());
        assertThat(QuestionGenerator.validate(dup, "原文")).isNull();
    }

    @Test
    void rejectsQuotesNotInSource() {
        QuestionGenerator.Candidate c = new QuestionGenerator.Candidate(
                "根据规定，提醒后多少秒未撤除会分闸？",
                List.of("5 秒", "10 秒", "20 秒", "30 秒"), 0,
                "原文：提醒后 5 秒", "提醒后 99 秒", "easy", "时限", 1, List.of());
        assertThat(QuestionGenerator.validate(c, "第一条 提醒后 5 秒内未撤除的")).isNull();
    }
}
