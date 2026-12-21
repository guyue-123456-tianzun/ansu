package com.ansu.regulation;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.ansu.ai.AiClient;
import com.ansu.auth.UserPrincipal;
import com.ansu.common.TimeUtil;
import com.fasterxml.jackson.databind.ObjectMapper;

@Service
public class RegulationService {

    private static final Logger log = LoggerFactory.getLogger(RegulationService.class);
    private static final List<String> ALLOWED = List.of("pdf", "docx", "txt", "md");
    private static final long MAX_BYTES = 30L * 1024 * 1024;
    private static final int EMBED_BATCH = 16;
    /** 领域同义词：把学生的口语说法映射到规定用词，弥补关键词/向量的召回盲区。 */
    private static final Map<String, List<String>> SYNONYMS = Map.of(
            "跳闸", List.of("分闸", "断电", "恢复供电"),
            "断电", List.of("分闸", "恢复供电"),
            "停电", List.of("分闸", "恢复供电"),
            "被发现", List.of("违规", "处置", "扣分"),
            "罚款", List.of("扣分", "信用分"),
            "复电", List.of("恢复供电"));

    private final JdbcTemplate jdbc;
    private final Path storageRoot;
    private final AiClient aiClient;
    private final ObjectMapper json;
    private final boolean rerankEnabled;

    public RegulationService(JdbcTemplate jdbc,
                             @Value("${ansu.regulation.storage-dir:./data/regulations}") String storageDir,
                             AiClient aiClient, ObjectMapper json,
                             @Value("${ansu.rag.rerank-enabled:true}") boolean rerankEnabled) {
        this.jdbc = jdbc;
        this.storageRoot = Paths.get(storageDir).toAbsolutePath().normalize();
        this.aiClient = aiClient;
        this.json = json;
        this.rerankEnabled = rerankEnabled;
    }

    public Map<String, Object> upload(MultipartFile file, String title, String category, String version,
                                      LocalDate effectiveFrom, UserPrincipal uploader) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择要上传的文件");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "文件超过 30MB");
        }
        String original = file.getOriginalFilename() == null ? "regulation" : file.getOriginalFilename();
        String ext = extensionOf(original);
        if (!ALLOWED.contains(ext)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "只支持 pdf / docx / txt / md，当前是 " + (ext.isEmpty() ? "未知" : ext));
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "读取上传文件失败");
        }
        String checksum = sha256(bytes);

        List<Map<String, Object>> duplicated = jdbc.queryForList("""
                SELECT id, title FROM regulation_document WHERE school_id = 1 AND checksum = ?
                """, checksum);
        if (!duplicated.isEmpty()) {
            Map<String, Object> old = duplicated.get(0);
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "该文件已上传过：《" + old.get("title") + "》(id=" + old.get("id") + ")");
        }

        String storedName = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        Path target = storageRoot.resolve(storedName);
        try {
            Files.createDirectories(storageRoot);
            Files.write(target, bytes);
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "保存文件失败：" + e.getMessage());
        }

        String docTitle = (title == null || title.isBlank())
                ? original.replaceAll("\\.[^.]+$", "")
                : title.trim();
        String cat = (category == null || category.isBlank()) ? "school" : category.trim();
        String ver = (version == null || version.isBlank()) ? "v1.0" : version.trim();

        jdbc.update("""
                INSERT INTO regulation_document
                (school_id, title, category, version, file_name, file_path, file_type, file_size,
                 checksum, status, active, effective_from, uploaded_by)
                VALUES (1, ?, ?, ?, ?, ?, ?, ?, ?, 'parsing', 0, ?, ?)
                """, docTitle, cat, ver, original, target.toString(), ext, bytes.length,
                checksum, effectiveFrom, uploader.id());
        Long docId = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);

        jdbc.update("""
                INSERT INTO ingestion_job (document_id, job_type, status, progress, started_at)
                VALUES (?, 'parse', 'running', 10, ?)
                """, docId, LocalDateTime.now(TimeUtil.ZONE));
        Long jobId = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);

        try {
            IndexResult indexed = index(docId, target, ext);
            jdbc.update("""
                    UPDATE regulation_document SET status = 'ready', chunk_count = ?, page_count = ?,
                        error_message = NULL, updated_at = ? WHERE id = ?
                    """, indexed.chunks(), indexed.pages(), LocalDateTime.now(TimeUtil.ZONE), docId);
            jdbc.update("""
                    UPDATE ingestion_job SET status = 'success', progress = 100, finished_at = ? WHERE id = ?
                    """, LocalDateTime.now(TimeUtil.ZONE), jobId);
            activate(docId, cat);
        } catch (Exception e) {
            String message = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            jdbc.update("""
                    UPDATE regulation_document SET status = 'failed', error_message = ?, updated_at = ?
                    WHERE id = ?
                    """, message.substring(0, Math.min(message.length(), 400)), LocalDateTime.now(TimeUtil.ZONE), docId);
            jdbc.update("""
                    UPDATE ingestion_job SET status = 'failed', error_message = ?, finished_at = ? WHERE id = ?
                    """, message.substring(0, Math.min(message.length(), 400)), LocalDateTime.now(TimeUtil.ZONE), jobId);
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "解析失败：" + message);
        }
        return detail(docId, 0);
    }

    /** 重新解析并重建分块。 */
    public Map<String, Object> reindex(long documentId) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id, file_path, file_type, category FROM regulation_document WHERE id = ?", documentId);
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "文档不存在");
        }
        Map<String, Object> row = rows.get(0);
        Path path = Paths.get(String.valueOf(row.get("file_path")));
        if (!Files.exists(path)) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "原始文件已丢失，请重新上传");
        }
        String type = String.valueOf(row.get("file_type"));
        jdbc.update("UPDATE regulation_document SET status = 'parsing', error_message = NULL WHERE id = ?", documentId);
        try {
            IndexResult indexed = index(documentId, path, type);
            jdbc.update("""
                    UPDATE regulation_document SET status = 'ready', chunk_count = ?, page_count = ?,
                        updated_at = ? WHERE id = ?
                    """, indexed.chunks(), indexed.pages(), LocalDateTime.now(TimeUtil.ZONE), documentId);
            activate(documentId, String.valueOf(row.get("category")));
        } catch (Exception e) {
            String message = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            jdbc.update("UPDATE regulation_document SET status = 'failed', error_message = ? WHERE id = ?",
                    message.substring(0, Math.min(message.length(), 400)), documentId);
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "重建索引失败：" + message);
        }
        return detail(documentId, 30);
    }

    public List<Map<String, Object>> list() {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT id, title, category, version, file_name, file_type, file_size, status, active,
                       page_count, chunk_count, effective_from, error_message, created_at, updated_at
                FROM regulation_document WHERE status <> 'archived' ORDER BY id DESC
                """);
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", ((Number) row.get("id")).longValue());
            item.put("title", String.valueOf(row.get("title")));
            item.put("category", String.valueOf(row.get("category")));
            item.put("version", String.valueOf(row.get("version")));
            item.put("file_name", String.valueOf(row.get("file_name")));
            item.put("file_type", String.valueOf(row.get("file_type")));
            item.put("file_size", ((Number) row.get("file_size")).longValue());
            item.put("status", String.valueOf(row.get("status")));
            item.put("active", ((Number) row.get("active")).intValue() == 1);
            item.put("page_count", row.get("page_count") == null ? null : ((Number) row.get("page_count")).intValue());
            item.put("chunk_count", row.get("chunk_count") == null ? 0 : ((Number) row.get("chunk_count")).intValue());
            item.put("effective_from", row.get("effective_from") == null ? null : String.valueOf(row.get("effective_from")));
            item.put("error_message", row.get("error_message") == null ? null : String.valueOf(row.get("error_message")));
            item.put("created_at", TimeUtil.iso(TimeUtil.toLocal(row.get("created_at"))));
            item.put("updated_at", TimeUtil.iso(TimeUtil.toLocal(row.get("updated_at"))));
            result.add(item);
        }
        return result;
    }

    public Map<String, Object> detail(long documentId, int chunkLimit) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT id, title, category, version, file_name, file_type, file_size, status, active,
                       page_count, chunk_count, effective_from, error_message, created_at, updated_at
                FROM regulation_document WHERE id = ?
                """, documentId);
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "文档不存在");
        }
        Map<String, Object> row = rows.get(0);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", ((Number) row.get("id")).longValue());
        data.put("title", String.valueOf(row.get("title")));
        data.put("category", String.valueOf(row.get("category")));
        data.put("version", String.valueOf(row.get("version")));
        data.put("file_name", String.valueOf(row.get("file_name")));
        data.put("file_type", String.valueOf(row.get("file_type")));
        data.put("file_size", ((Number) row.get("file_size")).longValue());
        data.put("status", String.valueOf(row.get("status")));
        data.put("active", ((Number) row.get("active")).intValue() == 1);
        data.put("page_count", row.get("page_count") == null ? null : ((Number) row.get("page_count")).intValue());
        data.put("chunk_count", row.get("chunk_count") == null ? 0 : ((Number) row.get("chunk_count")).intValue());
        data.put("effective_from", row.get("effective_from") == null ? null : String.valueOf(row.get("effective_from")));
        data.put("error_message", row.get("error_message") == null ? null : String.valueOf(row.get("error_message")));
        data.put("created_at", TimeUtil.iso(TimeUtil.toLocal(row.get("created_at"))));

        int limit = chunkLimit <= 0 ? 0 : Math.min(chunkLimit, 500);
        if (limit > 0) {
            data.put("chunks", jdbc.queryForList("""
                    SELECT chunk_no, article_no, chapter, page_no, content, char_count
                    FROM regulation_chunk WHERE document_id = ? ORDER BY chunk_no LIMIT ?
                    """, documentId, limit));
        }
        return data;
    }

    public Map<String, Object> archive(long documentId) {
        int updated = jdbc.update("""
                UPDATE regulation_document SET status = 'archived', active = 0, updated_at = ? WHERE id = ?
                """, LocalDateTime.now(TimeUtil.ZONE), documentId);
        if (updated == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "文档不存在");
        }
        return Map.of("id", documentId, "status", "archived");
    }

    /**
     * 永久删除文档：数据库记录（chunk / ingestion_job 由外键级联清理）+ 源文件。
     * 与归档不同，删除后无法恢复，历史问答/试卷里的引用会保留但不再能定位到该文档。
     */
    public Map<String, Object> purge(long documentId) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT id, title, status, file_path FROM regulation_document WHERE id = ?
                """, documentId);
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "文档不存在");
        }
        Map<String, Object> row = rows.get(0);
        String title = String.valueOf(row.get("title"));
        String filePath = row.get("file_path") == null ? null : String.valueOf(row.get("file_path"));
        Integer chunks = jdbc.queryForObject(
                "SELECT COUNT(*) FROM regulation_chunk WHERE document_id = ?", Integer.class, documentId);

        jdbc.update("DELETE FROM regulation_document WHERE id = ?", documentId);

        boolean fileDeleted = false;
        if (filePath != null && !filePath.isBlank()) {
            try {
                Path target = Paths.get(filePath).toAbsolutePath().normalize();
                // 只删 storageRoot 内的文件，避免路径被篡改后误删系统文件
                if (target.startsWith(storageRoot)) {
                    fileDeleted = Files.deleteIfExists(target);
                }
            } catch (Exception ignored) {
                // 文件删不掉不影响数据库清理结果
            }
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", documentId);
        data.put("title", title);
        data.put("status", "deleted");
        data.put("chunks_deleted", chunks == null ? 0 : chunks);
        data.put("file_deleted", fileDeleted);
        return data;
    }

    /** 关键词检索：bigram 覆盖率 + 词频打分，返回命中片段。 */
    public Map<String, Object> search(String query, int limit, Long documentId) {
        return search(query, limit, documentId, false);
    }

    /** withContent=true 时把整块正文一起返回，供问答拼上下文。 */
    public Map<String, Object> search(String query, int limit, Long documentId, boolean withContent) {
        String expanded = expandQuery(query);
        List<String> terms = TextTokenizer.terms(expanded);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("query", query == null ? "" : query);
        data.put("terms", terms);
        if (!expanded.equals(query == null ? "" : query)) {
            data.put("expanded_query", expanded);
        }
        if (terms.isEmpty()) {
            data.put("total", 0);
            data.put("items", List.of());
            return data;
        }
        String sql = """
                SELECT c.id, c.document_id, c.chunk_no, c.article_no, c.chapter, c.page_no, c.content,
                       c.embedding_json, d.title, d.version, d.effective_from, d.effective_to
                FROM regulation_chunk c
                JOIN regulation_document d ON d.id = c.document_id
                WHERE d.status = 'ready' AND c.content NOT LIKE '# %'
                """ + (documentId == null ? "" : " AND c.document_id = ?") + " ORDER BY c.document_id, c.chunk_no";
        List<Map<String, Object>> rows = documentId == null
                ? jdbc.queryForList(sql)
                : jdbc.queryForList(sql, documentId);

        // 关键词分：稀有词权重高，「热得快」压过「宿舍」这类泛词
        int total = rows.size();
        int[] docFreq = new int[terms.size()];
        List<int[]> counts = new ArrayList<>(total);
        List<Integer> firstIdxList = new ArrayList<>(total);
        int[] titleCoverage = new int[total];
        for (int r = 0; r < total; r++) {
            Map<String, Object> row = rows.get(r);
            String lower = String.valueOf(row.get("content")).toLowerCase();
            String titleLower = String.valueOf(row.get("title")).toLowerCase();
            int[] perTerm = new int[terms.size()];
            int firstIdx = -1;
            for (int t = 0; t < terms.size(); t++) {
                int count = TextTokenizer.occurrences(lower, terms.get(t));
                perTerm[t] = count;
                if (titleLower.contains(terms.get(t))) {
                    titleCoverage[r]++;
                }
                if (count > 0) {
                    docFreq[t]++;
                    int idx = lower.indexOf(terms.get(t));
                    if (firstIdx < 0 || idx < firstIdx) {
                        firstIdx = idx;
                    }
                }
            }
            counts.add(perTerm);
            firstIdxList.add(firstIdx);
        }
        double[] weight = new double[terms.size()];
        for (int t = 0; t < terms.size(); t++) {
            weight[t] = 1 + Math.log((double) (total + 1) / (docFreq[t] + 1));
        }

        double[] kwScores = new double[total];
        double[] vecScores = new double[total];
        int[] termCoverage = new int[total];
        double maxKw = 0;
        double[] queryVector = null;
        var queryEmbedding = aiClient.embed(List.of(expanded));
        if (queryEmbedding.isPresent() && !queryEmbedding.get().vectors().isEmpty()) {
            queryVector = queryEmbedding.get().vectors().get(0);
        }
        boolean anyVector = false;
        for (int r = 0; r < total; r++) {
            int[] perTerm = counts.get(r);
            int coverage = 0;
            int frequency = 0;
            double rareScore = 0;
            for (int t = 0; t < terms.size(); t++) {
                if (perTerm[t] > 0) {
                    coverage++;
                    frequency += perTerm[t];
                    rareScore += weight[t] * 6;
                }
            }
            double kw = coverage == 0 ? 0
                    : rareScore + Math.min(frequency, 10) + (coverage == terms.size() ? 4 : 0);
            // 问题带学校名时优先命中该校文档，避免校名只匹配到其他文档的泛词
            if (kw > 0 && titleCoverage[r] >= 2) {
                kw += titleCoverage[r] * 12;
            }
            kwScores[r] = kw;
            termCoverage[r] = coverage;
            maxKw = Math.max(maxKw, kw);
            if (queryVector != null) {
                Object raw = rows.get(r).get("embedding_json");
                if (raw != null) {
                    double cos = cosine(queryVector, parseVector(String.valueOf(raw)));
                    if (cos > 0.05) {
                        vecScores[r] = cos;
                        anyVector = true;
                    }
                }
            }
        }

        boolean hybrid = queryVector != null && anyVector;
        List<Map<String, Object>> hits = new ArrayList<>();
        for (int r = 0; r < total; r++) {
            if (kwScores[r] <= 0 && vecScores[r] <= 0) {
                continue;
            }
            double score;
            if (hybrid) {
                double kwNorm = maxKw <= 0 ? 0 : kwScores[r] / maxKw;
                score = (0.65 * Math.max(0, vecScores[r]) + 0.35 * kwNorm) * 100;
            } else {
                score = kwScores[r];
            }
            if (score < 1) {
                continue;
            }
            Map<String, Object> row = rows.get(r);
            String content = String.valueOf(row.get("content"));
            int firstIndex = firstIdxList.get(r);
            Map<String, Object> hit = new LinkedHashMap<>();
            hit.put("chunk_id", ((Number) row.get("id")).longValue());
            hit.put("document_id", ((Number) row.get("document_id")).longValue());
            hit.put("document_title", String.valueOf(row.get("title")));
            hit.put("version", String.valueOf(row.get("version")));
            hit.put("effective_from", row.get("effective_from"));
            hit.put("effective_to", row.get("effective_to"));
            hit.put("chunk_no", ((Number) row.get("chunk_no")).intValue());
            String articleAtHit = articleAt(content, firstIndex);
            hit.put("article_no", articleAtHit != null ? articleAtHit
                    : (row.get("article_no") == null ? null : String.valueOf(row.get("article_no"))));
            hit.put("chapter", row.get("chapter") == null ? null : String.valueOf(row.get("chapter")));
            hit.put("page_no", row.get("page_no") == null ? null : ((Number) row.get("page_no")).intValue());
            hit.put("score", Math.round(score * 10) / 10.0);
            hit.put("vector_score", Math.round(vecScores[r] * 1000) / 1000.0);
            hit.put("coverage", termCoverage[r]);
            hit.put("has_vector", row.get("embedding_json") != null);
            hit.put("snippet", snippet(content, firstIndex));
            if (withContent) {
                hit.put("content", content);
            }
            hits.add(hit);
        }
        hits.sort((a, b) -> Double.compare((double) b.get("score"), (double) a.get("score")));

        // 精排：对前 2×limit 的候选做 cross-encoder 重排，模型不可用时保持混合顺序
        boolean reranked = false;
        if (rerankEnabled && hits.size() > 1) {
            int poolSize = Math.min(hits.size(), Math.max(limit * 2, 6));
            List<AiClient.RerankDoc> docs = new ArrayList<>();
            for (int i = 0; i < poolSize; i++) {
                Map<String, Object> hit = hits.get(i);
                docs.add(new AiClient.RerankDoc(String.valueOf(hit.get("chunk_id")),
                        String.valueOf(hit.get("snippet"))));
            }
            var reorder = aiClient.rerank(query, docs);
            if (reorder.isPresent()) {
                Map<String, Double> scoreById = new LinkedHashMap<>();
                for (AiClient.RerankHit item : reorder.get()) {
                    scoreById.put(item.id(), item.score());
                }
                List<Map<String, Object>> pool = new ArrayList<>(hits.subList(0, poolSize));
                for (Map<String, Object> hit : pool) {
                    hit.put("rerank_score", scoreById.getOrDefault(String.valueOf(hit.get("chunk_id")), 0.0));
                }
                pool.sort((a, b) -> Double.compare(
                        ((Number) b.getOrDefault("rerank_score", 0.0)).doubleValue(),
                        ((Number) a.getOrDefault("rerank_score", 0.0)).doubleValue()));
                List<Map<String, Object>> merged = new ArrayList<>(pool);
                merged.addAll(hits.subList(poolSize, hits.size()));
                hits = merged;
                reranked = true;
            }
        }
        int max = Math.max(1, Math.min(limit <= 0 ? 10 : limit, 30));
        List<Map<String, Object>> top = hits.size() > max ? new ArrayList<>(hits.subList(0, max)) : hits;
        data.put("total", hits.size());
        String retrieval = hybrid ? "hybrid" : "keyword";
        if (reranked) {
            retrieval = retrieval + "+rerank";
        }
        data.put("retrieval", retrieval);
        data.put("items", top);
        return data;
    }

    /** 把内置样例规定导入（仅当库里没有文档时）。 */
    public int importSampleIfEmpty() {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM regulation_document WHERE status <> 'archived'", Integer.class);
        if (count != null && count > 0) {
            return 0;
        }
        List<Long> admins = jdbc.query("""
                SELECT id FROM user_account WHERE role = 'admin' AND status = 'active' ORDER BY id LIMIT 1
                """, (rs, rowNum) -> rs.getLong(1));
        if (admins.isEmpty()) {
            return 0;
        }
        try {
            ClassPathResource sample = new ClassPathResource("regulations/sample-dorm-electricity.md");
            if (!sample.exists()) {
                return 0;
            }
            String text = new String(sample.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
            String checksum = sha256(bytes);
            String storedName = "sample-dorm-electricity.md";
            Files.createDirectories(storageRoot);
            Path target = storageRoot.resolve(storedName);
            Files.write(target, bytes);

            jdbc.update("""
                    INSERT INTO regulation_document
                    (school_id, title, category, version, file_name, file_path, file_type, file_size,
                     checksum, status, active, effective_from, uploaded_by)
                    VALUES (1, ?, 'school', 'v1.0', 'sample-dorm-electricity.md', ?, 'md', ?, ?,
                            'parsing', 0, ?, ?)
                    """, "学生宿舍用电安全管理规定（样例）", target.toString(), bytes.length, checksum,
                    LocalDate.now(TimeUtil.ZONE), admins.get(0));
            Long docId = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
            IndexResult indexed = index(docId, target, "md");
            jdbc.update("""
                    UPDATE regulation_document SET status = 'ready', chunk_count = ?, page_count = ?,
                        updated_at = ? WHERE id = ?
                    """, indexed.chunks(), indexed.pages(), LocalDateTime.now(TimeUtil.ZONE), docId);
            activate(docId, "school");
            return indexed.chunks();
        } catch (Exception e) {
            return 0;
        }
    }

    private record IndexResult(int chunks, int pages, int embedded) {
    }

    private IndexResult index(long documentId, Path path, String ext) {
        TextExtractor.Extracted extracted = TextExtractor.extract(path, ext);
        List<Chunker.Chunk> chunks = Chunker.chunk(extracted.text());
        if (chunks.isEmpty()) {
            throw new IllegalStateException("没有解析出文本内容，可能是扫描件或空文档");
        }
        jdbc.update("DELETE FROM regulation_chunk WHERE document_id = ?", documentId);
        List<Object[]> batch = new ArrayList<>();
        for (Chunker.Chunk chunk : chunks) {
            batch.add(new Object[]{documentId, chunk.chunkNo(), chunk.articleNo(), chunk.chapter(),
                    chunk.pageNo(), chunk.content(), chunk.content().length()});
        }
        jdbc.batchUpdate("""
                INSERT INTO regulation_chunk
                (document_id, chunk_no, article_no, chapter, page_no, content, char_count)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, batch);
        int embedded = embedChunks(documentId);
        return new IndexResult(chunks.size(), Math.max(1, extracted.pageCount()), embedded);
    }

    public record EmbedResult(int embedded, int pending) {
    }

    /** 启动时补齐历史分块的向量；失败不抛异常，检索会自动退回关键词。 */
    public EmbedResult backfillEmbeddings(int limit) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT id, content FROM regulation_chunk
                WHERE embedding_json IS NULL ORDER BY id LIMIT ?
                """, Math.max(1, limit));
        int embedded = 0;
        for (int i = 0; i < rows.size(); i += EMBED_BATCH) {
            List<Map<String, Object>> batch = rows.subList(i, Math.min(i + EMBED_BATCH, rows.size()));
            if (!embedBatch(batch)) {
                break;
            }
            embedded += batch.size();
        }
        Integer pending = jdbc.queryForObject(
                "SELECT COUNT(*) FROM regulation_chunk WHERE embedding_json IS NULL", Integer.class);
        return new EmbedResult(embedded, pending == null ? 0 : pending);
    }

    private int embedChunks(long documentId) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT id, content FROM regulation_chunk WHERE document_id = ? ORDER BY chunk_no
                """, documentId);
        int embedded = 0;
        for (int i = 0; i < rows.size(); i += EMBED_BATCH) {
            List<Map<String, Object>> batch = rows.subList(i, Math.min(i + EMBED_BATCH, rows.size()));
            if (!embedBatch(batch)) {
                break;
            }
            embedded += batch.size();
        }
        return embedded;
    }

    private boolean embedBatch(List<Map<String, Object>> batch) {
        List<String> texts = new ArrayList<>();
        for (Map<String, Object> row : batch) {
            texts.add(String.valueOf(row.get("content")));
        }
        var result = aiClient.embed(texts);
        if (result.isEmpty()) {
            log.warn("分块向量生成失败，检索将退回关键词（batch={}）", batch.size());
            return false;
        }
        AiClient.AiEmbedding embedding = result.get();
        for (int i = 0; i < batch.size(); i++) {
            jdbc.update("""
                    UPDATE regulation_chunk SET embedding_json = ?, embedding_model = ? WHERE id = ?
                    """, writeVector(embedding.vectors().get(i)), embedding.model(),
                    ((Number) batch.get(i).get("id")).longValue());
        }
        return true;
    }

    private void activate(long documentId, String category) {
        jdbc.update("""
                UPDATE regulation_document SET active = 0
                WHERE school_id = 1 AND category = ? AND id <> ? AND status = 'ready'
                """, category, documentId);
        jdbc.update("UPDATE regulation_document SET active = 1 WHERE id = ?", documentId);
    }

    /** 命中位置之前最近的一条「第 X 条」，用于给检索结果标注正确的条号。 */
    private static String articleAt(String content, int index) {
        if (index < 0) {
            return null;
        }
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("(第[一二三四五六七八九十百千两0-9]+条)")
                .matcher(content);
        String found = null;
        while (m.find() && m.start() <= index) {
            found = m.group(1);
        }
        return found;
    }

    private static String snippet(String content, int index) {
        if (index < 0) {
            return content.substring(0, Math.min(content.length(), 120));
        }
        int start = Math.max(0, index - 50);
        int end = Math.min(content.length(), index + 90);
        String piece = content.substring(start, end).replace('\n', ' ');
        return (start > 0 ? "…" : "") + piece + (end < content.length() ? "…" : "");
    }

    /** 原问题不动，只把命中同义词的扩展词拼到末尾；embedding 与关键词都用扩展后的文本。 */
    private static String expandQuery(String query) {
        if (query == null || query.isBlank()) {
            return "";
        }
        Set<String> additions = new LinkedHashSet<>();
        for (Map.Entry<String, List<String>> entry : SYNONYMS.entrySet()) {
            if (query.contains(entry.getKey())) {
                additions.addAll(entry.getValue());
            }
        }
        if (additions.isEmpty()) {
            return query;
        }
        return query + " " + String.join(" ", additions);
    }

    private String writeVector(double[] vector) {
        double[] rounded = new double[vector.length];
        for (int i = 0; i < vector.length; i++) {
            rounded[i] = Math.round(vector[i] * 100000.0) / 100000.0;
        }
        try {
            return json.writeValueAsString(rounded);
        } catch (Exception e) {
            return "[]";
        }
    }

    private double[] parseVector(String raw) {
        try {
            double[] vec = json.readValue(raw, double[].class);
            return vec == null ? new double[0] : vec;
        } catch (Exception e) {
            return new double[0];
        }
    }

    private static double cosine(double[] a, double[] b) {
        if (a == null || b == null || a.length == 0 || a.length != b.length) {
            return 0;
        }
        double dot = 0;
        double na = 0;
        double nb = 0;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
            na += a[i] * a[i];
            nb += b[i] * b[i];
        }
        if (na == 0 || nb == 0) {
            return 0;
        }
        return dot / (Math.sqrt(na) * Math.sqrt(nb));
    }

    private static String extensionOf(String name) {
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase();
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
