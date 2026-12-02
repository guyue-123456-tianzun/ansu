package com.ansu.health;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.ansu.common.Result;
import com.ansu.safety.ThresholdService;

@RestController
@RequestMapping("/api")
public class HealthController {

    private final JdbcTemplate jdbc;
    private final ThresholdService thresholdService;

    public HealthController(JdbcTemplate jdbc, ThresholdService thresholdService) {
        this.jdbc = jdbc;
        this.thresholdService = thresholdService;
    }

    @GetMapping("/health")
    public Result<Map<String, Object>> health() {
        String db = "ok";
        try {
            jdbc.queryForObject("SELECT 1", Integer.class);
        } catch (Exception e) {
            db = "down";
        }

        Map<String, Object> threshold = new LinkedHashMap<>();
        threshold.put("version", thresholdService.version());
        threshold.put("active", true);

        Map<String, Object> components = new LinkedHashMap<>();
        components.put("db", db);
        components.put("python", "not_checked");
        components.put("threshold", threshold);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("status", "ok".equals(db) ? "ok" : "degraded");
        data.put("components", components);
        return Result.ok(data);
    }
}
