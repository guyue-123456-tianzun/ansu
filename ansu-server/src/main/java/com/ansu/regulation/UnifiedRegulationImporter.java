package com.ansu.regulation;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import com.ansu.common.TimeUtil;

/**
 * 初始化江西水利电力大学学生宿舍用电统一制度（4 份）。
 * 启动时清理历史多校参考资料与旧样例题库，按标题补齐统一制度文档，失败只告警不阻断启动。
 */
@Component
public class UnifiedRegulationImporter implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(UnifiedRegulationImporter.class);

    /** 全校统一的 4 份宿舍用电制度，已整合多所高校共性条款与平台智能控电规则。 */
    private static final List<SeedDoc> DOCS = List.of(
            new SeedDoc("江西水利电力大学学生宿舍用电安全管理规定（2026 年修订）",
                    "regulations/unified/jxshui-dorm-electricity.md", "用电安全", "v2026.1", LocalDate.of(2026, 9, 1)),
            new SeedDoc("江西水利电力大学学生宿舍违规电器认定与处理办法（2026 年修订）",
                    "regulations/unified/jxshui-dorm-appliance-rules.md", "违规认定", "v2026.1", LocalDate.of(2026, 9, 1)),
            new SeedDoc("江西水利电力大学学生宿舍电动车及消防安全管理规定（2026 年修订）",
                    "regulations/unified/jxshui-dorm-battery-fire.md", "消防与电池", "v2026.1", LocalDate.of(2026, 9, 1)),
            new SeedDoc("江西水利电力大学学生宿舍用电报修与节能管理规定（2026 年修订）",
                    "regulations/unified/jxshui-dorm-repair-energy.md", "报修与节能", "v2026.1", LocalDate.of(2026, 9, 1)));

    public record SeedDoc(String title, String resource, String category, String version, LocalDate effectiveFrom) {
    }

    private final JdbcTemplate jdbc;
    private final RegulationService regulationService;
    private final Path storageRoot;
    private final boolean enabled;

    public UnifiedRegulationImporter(JdbcTemplate jdbc,
                                       RegulationService regulationService,
                                       @Value("${ansu.regulation.storage-dir:./data/regulations}") String storageDir,
                                       @Value("${ansu.regulation.seed:true}") boolean enabled) {
        this.jdbc = jdbc;
        this.regulationService = regulationService;
        this.storageRoot = Paths.get(storageDir).toAbsolutePath().normalize();
        this.enabled = enabled;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!enabled) {
            return;
        }
        Long adminId = firstAdminId();
        if (adminId == null) {
            return;
        }
        cleanupLegacyDocs();
        int imported = 0;
        for (SeedDoc doc : DOCS) {
            String resourceChecksum;
            try {
                resourceChecksum = resourceChecksum(doc.resource());
            } catch (Exception e) {
                log.warn("读取内置规定《{}》失败：{}", doc.title(), e.getMessage());
                continue;
            }
            if (resourceChecksum == null) {
                continue;
            }
            List<Long> existing = jdbc.query(
                    "SELECT id FROM regulation_document WHERE title = ? AND status <> 'archived' ORDER BY id",
                    (rs, rowNum) -> rs.getLong(1), doc.title());
            if (!existing.isEmpty()) {
                long docId = existing.get(0);
                String storedChecksum = jdbc.queryForObject(
                        "SELECT checksum FROM regulation_document WHERE id = ?", String.class, docId);
                if (resourceChecksum.equals(storedChecksum)) {
                    continue;
                }
                // 内置规定内容已更新：移除旧文档与分块（含向量），下面按新文本重建索引
                jdbc.update("DELETE FROM regulation_chunk WHERE document_id = ?", docId);
                jdbc.update("DELETE FROM ingestion_job WHERE document_id = ?", docId);
                jdbc.update("DELETE FROM regulation_document WHERE id = ?", docId);
                log.info("内置规定《{}》内容已更新，按新文本重建索引", doc.title());
            }
            try {
                importDoc(adminId, doc);
                imported++;
            } catch (Exception e) {
                log.warn("导入高校参考规定《{}》失败：{}", doc.title(), e.getMessage());
            }
        }
        if (imported > 0) {
            log.info("已导入高校参考规定 {} 份", imported);
            // 侧车可用时补齐向量；不可用时保持关键词检索，不阻断启动
            regulationService.backfillEmbeddings(128);
        }
    }

    /**
     * 清理历史遗留的多校参考文档与旧样例：学生端/宿管端规定库只保留全校统一制度。
     */
    private void cleanupLegacyDocs() {
        try {
            String cond = "category LIKE 'ref-%' OR title LIKE '%（样例）%' OR title LIKE '%样例%'";
            jdbc.update("DELETE FROM regulation_chunk WHERE document_id IN (SELECT id FROM regulation_document WHERE " + cond + ")");
            jdbc.update("DELETE FROM ingestion_job WHERE document_id IN (SELECT id FROM regulation_document WHERE " + cond + ")");
            int removed = jdbc.update("DELETE FROM regulation_document WHERE " + cond);
            if (removed > 0) {
                log.info("已清理历史多校参考资料/样例文档 {} 份，统一制度库已切换为江西水利电力大学规定", removed);
            }
        } catch (Exception e) {
            log.warn("清理历史规定文档失败：{}", e.getMessage());
        }
    }

    private Long firstAdminId() {
        List<Long> admins = jdbc.query("""
                SELECT id FROM user_account WHERE role = 'admin' AND status = 'active' ORDER BY id LIMIT 1
                """, (rs, rowNum) -> rs.getLong(1));
        return admins.isEmpty() ? null : admins.get(0);
    }

    private void importDoc(long adminId, SeedDoc doc) throws Exception {
        ClassPathResource resource = new ClassPathResource(doc.resource());
        if (!resource.exists()) {
            return;
        }
        String text = new String(resource.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        String fileName = doc.resource().substring(doc.resource().lastIndexOf('/') + 1);
        String storedName = UUID.randomUUID().toString().replace("-", "") + ".md";
        Files.createDirectories(storageRoot);
        Path target = storageRoot.resolve(storedName);
        Files.write(target, bytes);

        TextExtractor.Extracted extracted = TextExtractor.extract(target, "md");
        List<Chunker.Chunk> chunks = Chunker.chunk(extracted.text());
        if (chunks.isEmpty()) {
            throw new IllegalStateException("没有解析出文本内容");
        }

        jdbc.update("""
                INSERT INTO regulation_document
                (school_id, title, category, version, file_name, file_path, file_type, file_size,
                 checksum, status, active, effective_from, uploaded_by)
                VALUES (1, ?, ?, ?, ?, ?, 'md', ?, ?, 'parsing', 0, ?, ?)
                """, doc.title(), doc.category(), doc.version(), fileName, target.toString(),
                bytes.length, sha256(bytes), doc.effectiveFrom(), adminId);
        Long docId = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);

        List<Object[]> batch = new ArrayList<>();
        for (Chunker.Chunk chunk : chunks) {
            batch.add(new Object[]{docId, chunk.chunkNo(), chunk.articleNo(), chunk.chapter(),
                    chunk.pageNo(), chunk.content(), chunk.content().length()});
        }
        jdbc.batchUpdate("""
                INSERT INTO regulation_chunk
                (document_id, chunk_no, article_no, chapter, page_no, content, char_count)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, batch);

        jdbc.update("""
                UPDATE regulation_document SET status = 'ready', chunk_count = ?, page_count = ?,
                    updated_at = ? WHERE id = ?
                """, chunks.size(), Math.max(1, extracted.pageCount()),
                LocalDateTime.now(TimeUtil.ZONE), docId);
        // 每个学校文档使用独立 category，互不取消“当前版本”
        jdbc.update("""
                UPDATE regulation_document SET active = 0
                WHERE school_id = 1 AND category = ? AND id <> ? AND status = 'ready'
                """, doc.category(), docId);
        jdbc.update("UPDATE regulation_document SET active = 1 WHERE id = ?", docId);
    }

    private static String resourceChecksum(String resource) throws Exception {
        ClassPathResource res = new ClassPathResource(resource);
        if (!res.exists()) {
            return null;
        }
        String text = new String(res.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        return sha256(text.getBytes(StandardCharsets.UTF_8));
    }

    private static String sha256(byte[] bytes) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(bytes));
        } catch (Exception e) {
            throw new IllegalStateException("计算校验和失败", e);
        }
    }
}
