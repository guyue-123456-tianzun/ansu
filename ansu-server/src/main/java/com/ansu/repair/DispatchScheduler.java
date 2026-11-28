package com.ansu.repair;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 派单兜底扫描：建单时没派出去（当时没人/技能不匹配）的工单，
 * 每 10 秒重试一次，维修工上线或空出手后自动接手，无需人工点。
 */
@Component
public class DispatchScheduler {

    private static final Logger log = LoggerFactory.getLogger(DispatchScheduler.class);

    private final DispatchService dispatchService;
    private final JdbcTemplate jdbc;
    private final boolean enabled;

    public DispatchScheduler(DispatchService dispatchService, JdbcTemplate jdbc,
                             @Value("${ansu.repair.dispatch-scan-enabled:true}") boolean enabled) {
        this.dispatchService = dispatchService;
        this.jdbc = jdbc;
        this.enabled = enabled;
    }

    @Scheduled(fixedDelayString = "${ansu.repair.dispatch-scan-ms:10000}",
            initialDelayString = "${ansu.repair.dispatch-initial-delay-ms:5000}")
    public void sweep() {
        if (!enabled) {
            return;
        }
        List<Long> pending = jdbc.queryForList("""
                SELECT id FROM repair_ticket WHERE status = 'open' ORDER BY id LIMIT 20
                """, Long.class);
        if (pending.isEmpty()) {
            return;
        }
        int assigned = 0;
        for (Long ticketId : pending) {
            if (dispatchService.dispatch(ticketId).isPresent()) {
                assigned++;
            }
        }
        if (assigned > 0) {
            log.info("派单扫描：待接单 {} 个，本次派出 {} 个", pending.size(), assigned);
        } else {
            log.debug("派单扫描：{} 个待接单，暂无可用维修工", pending.size());
        }
    }
}
