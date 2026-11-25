package com.ansu.regulation;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RegulationChunkerTest {

    private static final String SAMPLE = """
            # 测试规定

            第一章 总则

            第一条 为测试分块逻辑，编写这份样例文本。内容需要足够长，才能触发按长度切块的行为，因此这里重复一些说明性文字。
            第二条 第二条的内容用于验证条号归属，块内第一条应当是块标注的条号。

            第二章 处置

            第三条 提醒后 5 秒未撤除则模拟分闸，分闸后 30 秒恢复供电。
            第四条 剩余电流达到 500mA 时按紧急事件处理。
            """;

    @Test
    void splitsByArticleAndLabelsWithFirstArticle() {
        List<Chunker.Chunk> chunks = Chunker.chunk(SAMPLE);

        assertThat(chunks).isNotEmpty();
        assertThat(chunks.get(0).content()).doesNotContain("第二条");
        // 每个块的条号必须是块内出现的第一个条号（不能把第一条的内容挂到第二条上）
        for (Chunker.Chunk chunk : chunks) {
            java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile("(第[一二三四五六七八九十0-9]+条)").matcher(chunk.content());
            if (m.find()) {
                assertThat(chunk.articleNo()).isEqualTo(m.group(1));
                assertThat(chunk.chapter()).isNotNull();
            }
        }
    }

    @Test
    void keepsPageNumbersAcrossPageBreaks() {
        String text = "第一章 总则\n\n第一条 第一页的内容，描述基本要求。\n\f第二章 处置\n\n第二条 第二页的内容，描述处置流程。\n";
        List<Chunker.Chunk> chunks = Chunker.chunk(text);

        assertThat(chunks).hasSizeGreaterThanOrEqualTo(2);
        assertThat(chunks).anyMatch(c -> Integer.valueOf(2).equals(c.pageNo()));
        assertThat(chunks).allMatch(c -> c.pageNo() != null);
    }

    @Test
    void splittersLongParagraphIntoReadableChunks() {
        String longParagraph = "第一条 " + "宿舍用电应当遵守安全规范，禁止使用大功率阻性电器。".repeat(80);
        List<Chunker.Chunk> chunks = Chunker.chunk(longParagraph);

        assertThat(chunks.size()).isGreaterThan(1);
        assertThat(chunks).allMatch(c -> c.content().length() <= 1200);
    }

    @Test
    void extractsTextFromDocx() throws Exception {
        Path file = Files.createTempFile("regulation-test", ".docx");
        try (XWPFDocument doc = new XWPFDocument()) {
            doc.createParagraph().createRun().setText("实验室用电规定");
            doc.createParagraph().createRun().setText("第一条 实验室插座须单独回路。");
            doc.createParagraph().createRun().setText("第二条 大功率设备使用前须报备。");
            try (var out = Files.newOutputStream(file)) {
                doc.write(out);
            }
        }

        TextExtractor.Extracted extracted = TextExtractor.extract(file, "docx");
        assertThat(extracted.text()).contains("第一条").contains("大功率设备");
        assertThat(Chunker.chunk(extracted.text())).isNotEmpty();
        Files.deleteIfExists(file);
    }
}
