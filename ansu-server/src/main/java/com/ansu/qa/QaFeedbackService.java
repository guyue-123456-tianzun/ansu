package com.ansu.qa;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.ansu.auth.UserPrincipal;
import com.ansu.common.TimeUtil;

/** 回答反馈：赞/踩与点踩原因；一条提问每人一条，可改可撤。 */
@Service
public class QaFeedbackService {

    private final JdbcTemplate jdbc;

    public QaFeedbackService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** rating 为 up / down 时保存或覆盖，为 null / none 时撤销；只能反馈自己的提问。 */
    public Map<String, Object> save(UserPrincipal user, String requestId, String rating, List<String> reasons) {
        String rid = requestId == null ? "" : requestId.trim();
        if (rid.isEmpty() || rid.length() > 64) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "缺少提问编号");
        }
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id, user_id FROM qa_log WHERE request_id = ? ORDER BY id DESC LIMIT 1", rid);
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "没有找到对应的提问记录");
        }
        long qaLogId = ((Number) rows.get(0).get("id")).longValue();
        long ownerId = ((Number) rows.get(0).get("user_id")).longValue();
        if (user == null || user.id() == null || ownerId != user.id()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "只能反馈自己的提问");
        }

        String normalized = rating == null ? "none" : rating.trim().toLowerCase();
        if (normalized.isEmpty() || "none".equals(normalized)) {
            jdbc.update("DELETE FROM qa_feedback WHERE request_id = ? AND user_id = ?", rid, user.id());
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("saved", false);
            out.put("request_id", rid);
            return out;
        }
        if (!"up".equals(normalized) && !"down".equals(normalized)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "反馈类型只能是 up 或 down");
        }

        String reasonText = null;
        if ("down".equals(normalized) && reasons != null) {
            String joined = String.join("、", reasons.stream()
                    .filter(r -> r != null && !r.isBlank())
                    .map(String::trim)
                    .distinct()
                    .toList());
            if (!joined.isEmpty()) {
                reasonText = joined.length() > 120 ? joined.substring(0, 120) : joined;
            }
        }

        LocalDateTime now = LocalDateTime.now(TimeUtil.ZONE);
        jdbc.update("""
                INSERT INTO qa_feedback (request_id, qa_log_id, user_id, dorm_id, rating, reasons, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE rating = VALUES(rating), reasons = VALUES(reasons), updated_at = VALUES(updated_at)
                """, rid, qaLogId, user.id(), user.dormId(), normalized, reasonText, now, now);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("saved", true);
        out.put("request_id", rid);
        out.put("rating", normalized);
        out.put("reasons", reasonText);
        return out;
    }
}