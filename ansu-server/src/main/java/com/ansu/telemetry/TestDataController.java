package com.ansu.telemetry;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.ansu.auth.UserPrincipal;
import com.ansu.common.Result;
import com.ansu.common.TimeUtil;

/**
 * 管理员验收用的合成数据注入。只生成电表标量采样，不涉及硬件与演示流程。
 * 仅 admin/宿管可调用；不在学生端暴露。
 */
@RestController
@RequestMapping("/api/admin/test")
public class TestDataController {

    private final JdbcTemplate jdbc;
    private final SyntheticWaveformService waveforms;

    public TestDataController(JdbcTemplate jdbc, SyntheticWaveformService waveforms) {
        this.jdbc = jdbc;
        this.waveforms = waveforms;
    }

    public record InjectRequest(Long dormId, String scenario) {
    }

    @PostMapping("/inject")
    public Result<Map<String, Object>> inject(@RequestBody InjectRequest request,
                                              @AuthenticationPrincipal UserPrincipal principal) {
        if (principal == null || (!"admin".equals(principal.role()) && !"manager".equals(principal.role()))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "仅管理员/宿管可注入测试数据");
        }
        long dormId = request.dormId() == null ? 314L : request.dormId();
        String scenario = request.scenario() == null ? "heater" : request.scenario();

        String status = jdbc.query("SELECT status FROM dorm WHERE id = ?",
                (rs, rowNum) -> rs.getString(1), dormId).stream().findFirst().orElse(null);
        if (status == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "宿舍不存在");
        }
        if (!"normal".equals(status)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "请先将该宿舍恢复为正常状态");
        }

        LocalDateTime now = LocalDateTime.now(TimeUtil.ZONE);
        int inserted = switch (scenario) {
            case "normal" -> insertNormal(dormId, now);
            case "heater" -> insertPhase(dormId, now.plusSeconds(1), 800, 0.999, 8);
            case "two_heaters" -> {
                int first = insertPhase(dormId, now.plusSeconds(1), 500, 0.999, 5);
                int second = insertPhase(dormId, now.plusSeconds(8), 1000, 0.999, 5);
                yield first + second;
            }
            case "mixed" -> insertPhase(dormId, now.plusSeconds(1), 1300, 0.994, 5);
            // 大功率短时电机类（吹风机类）：1800W / PF 0.82 持续约 20 秒 → 疑似电机类（待复核）
            case "motor" -> insertPhase(dormId, now.plusSeconds(1), 1800, 0.820, 40);
            // 长时运行电机类（洗衣机类）：400W / PF 0.80 持续约 70 秒 → 疑似电机类（待复核）
            case "washer" -> insertPhase(dormId, now.plusSeconds(1), 400, 0.800, 140);
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "scenario 可选：normal / heater / two_heaters / mixed / motor / washer");
        };
        // 合成波形演示数据（source=synthetic，不参与判定）：生成告警时自动挂到该告警上供详情页展示
        waveforms.prepare(dormId, scenario);

        return Result.ok(Map.of(
                "dorm_id", dormId,
                "scenario", scenario,
                "samples", inserted,
                "waveform", "synthetic",
                "note", "采样已写入（附带合成波形演示数据，不参与判定），评估器约 2–5 秒后生成签名/告警"
        ));
    }

    private int insertNormal(long dormId, LocalDateTime now) {
        int total = 0;
        total += insertPhase(dormId, now.plusSeconds(1), 300, 0.980, 4);
        total += insertPhase(dormId, now.plusSeconds(6), 700, 0.980, 4);
        total += insertPhase(dormId, now.plusSeconds(11), 1200, 0.980, 4);
        return total;
    }

    /** 每 500ms 一个点，制造持续约 n*0.5s 的负荷。 */
    private int insertPhase(long dormId, LocalDateTime start, int powerW, double pf, int samples) {
        List<Object[]> batch = new ArrayList<>();
        for (int i = 0; i < samples; i++) {
            batch.add(new Object[]{dormId, start.plusNanos(i * 500_000_000L),
                    powerW / 1000.0, pf, 5, 28.0, "mock_event"});
        }
        jdbc.batchUpdate("""
                INSERT INTO load_record
                (dorm_id, ts, p_active_kw, pf, leakage_ma, temp_c, source)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, batch);
        return batch.size();
    }
}
