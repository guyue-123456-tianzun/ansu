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
 * 导入高校公开的宿舍用电管理规定节选（参考资料）。
 * 与内置样例规定互不影响：仅在库中缺少同标题文档时导入，失败只告警。
 */
@Component
public class ReferenceRegulationImporter implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(ReferenceRegulationImporter.class);

    /** 文件均摘自高校官网公开页面，标题、来源与链接写在文件开头。 */
    private static final List<SeedDoc> DOCS = List.of(
            new SeedDoc("湖北工业大学学生宿舍管理规定及违规处理办法（修订·节选）",
                    "regulations/reference/hbut-dorm-rules-2026.md", "ref-hbut", "v1.0", LocalDate.of(2026, 4, 1)),
            new SeedDoc("厦门大学学生住宿管理规定（节选）",
                    "regulations/reference/xmu-housing-rules.md", "ref-xmu", "v1.0", null),
            new SeedDoc("江西中医药大学学生公寓安全用电管理规定（节选）",
                    "regulations/reference/jxutcm-dorm-electricity-2017.md", "ref-jxutcm", "v1.0", LocalDate.of(2017, 9, 1)),
            new SeedDoc("北京大学学生宿舍用电管理办法（节选）",
                    "regulations/reference/pku-dorm-electricity-2006.md", "ref-pku", "v1.0", LocalDate.of(2006, 9, 1)),
            new SeedDoc("北京邮电大学学生公寓用电须知（后勤部·摘录）",
                    "regulations/reference/bupt-dorm-electricity.md", "ref-bupt", "v1.0", null),
            new SeedDoc("鄂尔多斯应用技术学院学生宿舍用电负载管理与安全规定（通知·摘录）",
                    "regulations/reference/oit-load-management-2025.md", "ref-oit", "v1.0", LocalDate.of(2025, 11, 3)),
            new SeedDoc("北京信息科技大学学生宿舍管理规定（节选）",
                    "regulations/reference/bistu-dorm-rules.md", "ref-bistu", "v1.0", null),
            new SeedDoc("延安大学西安创新学院学生公寓智能控电管理办法（修订·节选）",
                    "regulations/reference/xacxxy-smart-power-2026.md", "ref-xacxxy", "v1.0", null),
            new SeedDoc("邵阳学院学生宿舍消防安全用电规定（通知·摘录）",
                    "regulations/reference/hnsyu-dorm-fire-safety.md", "ref-hnsyu", "v1.0", null),
            new SeedDoc("湖州学院学生公寓违章电器管理规定（通知·摘录）",
                    "regulations/reference/huzhou-college-dorm-appliances.md", "ref-huzhou", "v1.0", null),
            new SeedDoc("湖南工学院商学院学生宿舍管理规定（节选）",
                    "regulations/reference/hnit-dorm-rules.md", "ref-hnit", "v1.0", null));

    public record SeedDoc(String title, String resource, String category, String version, LocalDate effectiveFrom) {
    }

    private final JdbcTemplate jdbc;
    private final RegulationService regulationService;
    private final Path storageRoot;
    private final boolean enabled;

    public ReferenceRegulationImporter(JdbcTemplate jdbc,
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
        int imported = 0;
        for (SeedDoc doc : DOCS) {
            Integer exists = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM regulation_document WHERE title = ? AND status <> 'archived'",
                    Integer.class, doc.title());
            if (exists != null && exists > 0) {
                continue;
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

    private static String sha256(byte[] bytes) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(bytes));
        } catch (Exception e) {
            throw new IllegalStateException("计算校验和失败", e);
        }
    }
}
