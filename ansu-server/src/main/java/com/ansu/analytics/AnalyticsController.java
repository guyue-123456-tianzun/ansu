package com.ansu.analytics;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.ansu.auth.UserPrincipal;
import com.ansu.common.Result;
import com.ansu.common.TimeUtil;

import jakarta.servlet.http.HttpServletResponse;

/** 数据分析：问答质量与运营指标，仅宿管/管理员可见。 */
@RestController
@RequestMapping("/api/admin/analytics")
public class AnalyticsController {

    private static final Logger log = LoggerFactory.getLogger(AnalyticsController.class);

    private final AnalyticsService analyticsService;
    private final QaLibraryService qaLibraryService;
    private final InsightService insightService;
    private final int exportMaxRows;

    public AnalyticsController(AnalyticsService analyticsService, QaLibraryService qaLibraryService,
                               InsightService insightService,
                               @Value("${ansu.analytics.export-max-rows:10000}") int exportMaxRows) {
        this.analyticsService = analyticsService;
        this.qaLibraryService = qaLibraryService;
        this.insightService = insightService;
        this.exportMaxRows = Math.max(1, exportMaxRows);
    }

    @GetMapping("/overview")
    public Result<Map<String, Object>> overview(@RequestParam(defaultValue = "7") int days,
                                                @AuthenticationPrincipal UserPrincipal principal) {
        requireManager(principal);
        return Result.ok(analyticsService.overview(days));
    }

    /** 提问总库：所有历史问答，支持关键词、来源、条款、意图、反馈、引用、时间筛选与排序。 */
    @GetMapping("/qa-library")
    public Result<Map<String, Object>> library(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String source,
            @RequestParam(required = false) String article,
            @RequestParam(required = false) String intent,
            @RequestParam(required = false) String rating,
            @RequestParam(required = false) String cited,
            @RequestParam(defaultValue = "0") int days,
            @RequestParam(required = false) String date,
            @RequestParam(defaultValue = "time_desc") String sort,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal UserPrincipal principal) {
        requireManager(principal);
        return Result.ok(qaLibraryService.library(keyword, source, article, intent, rating, cited,
                days, date, sort, page, size));
    }

    /** 提问总库导出：与列表共用筛选条件，流式写 CSV，默认脱敏，单次封顶 export-max-rows 行。 */
    @GetMapping("/qa-library/export")
    public void export(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String source,
            @RequestParam(required = false) String article,
            @RequestParam(required = false) String intent,
            @RequestParam(required = false) String rating,
            @RequestParam(required = false) String cited,
            @RequestParam(defaultValue = "0") int days,
            @RequestParam(required = false) String date,
            @RequestParam(defaultValue = "time_desc") String sort,
            @RequestParam(name = "include_asker", defaultValue = "0") int includeAsker,
            @RequestParam(name = "include_answer", defaultValue = "0") int includeAnswer,
            @AuthenticationPrincipal UserPrincipal principal,
            HttpServletResponse response) throws IOException {
        requireManager(principal);
        boolean withAsker = includeAsker == 1;
        boolean withAnswer = includeAnswer == 1;
        int matched = qaLibraryService.countLibrary(keyword, source, article, intent, rating, cited, days, date);
        int limit = Math.min(matched, exportMaxRows);
        boolean truncated = matched > exportMaxRows;

        String ts = LocalDateTime.now(TimeUtil.ZONE).format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
        response.setCharacterEncoding("UTF-8");
        response.setContentType("text/csv; charset=utf-8");
        response.setHeader("Content-Disposition", "attachment; filename=\"qa-library-" + ts + ".csv\"");
        if (truncated) {
            response.setHeader("X-Export-Truncated", "true");
        }

        List<String> headers = new ArrayList<>(List.of("时间", "提问人", "问题"));
        if (withAnswer) {
            headers.add("回答");
        }
        headers.addAll(List.of("意图", "来源", "引用条款", "耗时(ms)", "LLM成功", "反馈", "点踩原因"));

        try {
            Writer writer = response.getWriter();
            writer.write(CsvWriter.BOM);
            writer.write(CsvWriter.row(headers));
            PiiMasker.AskerAnonymizer anonymizer = new PiiMasker.AskerAnonymizer();
            DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
            int written = qaLibraryService.streamExport(keyword, source, article, intent, rating, cited,
                    days, date, sort, limit, withAsker, withAnswer, anonymizer, row -> {
                        List<String> cells = new ArrayList<>();
                        cells.add(row.createdAt() == null ? "" : row.createdAt().format(fmt));
                        cells.add(row.asker());
                        cells.add(row.question());
                        if (withAnswer) {
                            cells.add(row.answer());
                        }
                        cells.add(row.intent());
                        cells.add(row.source());
                        cells.add(row.citations());
                        cells.add(row.latencyMs() == null ? "" : String.valueOf(row.latencyMs()));
                        cells.add(row.llmOk() ? "是" : "否");
                        cells.add(ratingLabel(row.rating()));
                        cells.add(row.reasons());
                        try {
                            writer.write(CsvWriter.row(cells));
                        } catch (IOException e) {
                            throw new UncheckedIOException(e);
                        }
                    });
            writer.flush();
            log.info("analytics-export operator={} role={} filters=[kw={},source={},intent={},article={},rating={},cited={},days={},date={},sort={}] rows={} truncated={} includeAsker={} includeAnswer={}",
                    principal.id(), principal.role(), safe(keyword), safe(source), safe(intent), safe(article),
                    safe(rating), safe(cited), days, safe(date), sort, written, truncated, withAsker, withAnswer);
        } catch (UncheckedIOException e) {
            log.debug("导出被客户端中断：{}", e.getMessage());
        }
    }

    /** 高频疑问：最常被引用的规定条款与重复提问，随页头窗口变化。 */
    @GetMapping("/confusion")
    public Result<Map<String, Object>> confusion(@RequestParam(defaultValue = "30") int days,
                                                  @AuthenticationPrincipal UserPrincipal principal) {
        requireManager(principal);
        return Result.ok(qaLibraryService.confusion(days));
    }

    /** 知识缺口：未命中的规定问题、域外问题与点踩反馈，作为补同义词/补规定/补模板的线索。 */
    @GetMapping("/knowledge-gaps")
    public Result<Map<String, Object>> knowledgeGaps(@RequestParam(defaultValue = "30") int days,
                                                      @AuthenticationPrincipal UserPrincipal principal) {
        requireManager(principal);
        return Result.ok(analyticsService.knowledgeGaps(days));
    }

    /** AI 洞察摘要：只读缓存；未命中时后台异步生成，立即返回 pending。 */
    @GetMapping("/insight")
    public Result<Map<String, Object>> insight(@RequestParam(defaultValue = "7") int days,
                                               @AuthenticationPrincipal UserPrincipal principal) {
        requireManager(principal);
        return Result.ok(insightService.get(days));
    }

    /** 手动重新生成 AI 洞察：60 秒限流；生成中返回 202，限流返回 429。 */
    @PostMapping("/insight/regenerate")
    public ResponseEntity<Result<Map<String, Object>>> regenerate(@RequestParam(defaultValue = "7") int days,
                                                                   @AuthenticationPrincipal UserPrincipal principal) {
        requireManager(principal);
        Map<String, Object> data = insightService.regenerate(days);
        if ("throttled".equals(data.get("status"))) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(Result.error(429, "操作过于频繁，请稍后再试", data));
        }
        if ("generating".equals(data.get("status"))) {
            return ResponseEntity.status(HttpStatus.ACCEPTED).body(Result.ok(data));
        }
        return ResponseEntity.ok(Result.ok(data));
    }

    private void requireManager(UserPrincipal principal) {
        if (principal == null || !List.of("manager", "admin").contains(principal.role())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "需要宿管或管理员角色");
        }
    }

    private static String ratingLabel(String rating) {
        if ("up".equals(rating)) {
            return "赞";
        }
        if ("down".equals(rating)) {
            return "踩";
        }
        return "";
    }

    /** 审计日志里的筛选值：去换行并截断，防止日志注入。 */
    private static String safe(String value) {
        if (value == null) {
            return "";
        }
        String v = value.replace('\r', ' ').replace('\n', ' ').trim();
        return v.length() <= 60 ? v : v.substring(0, 60) + "…";
    }
}