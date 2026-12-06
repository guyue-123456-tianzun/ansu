package com.ansu.repair;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.ansu.auth.UserPrincipal;
import com.ansu.common.TimeUtil;
import com.ansu.notify.NotificationOutbox;
import com.ansu.storage.StorageService;

/**
 * 报修工单：学生提交 → 宿管/维修接单 → 处理中 → 完成 → 学生评价关闭。
 * 状态严格按 open → accepted → processing → done → closed，不做跳级。
 */
@Service
public class RepairService {

    private static final List<String> CATEGORIES = List.of("socket", "trip", "heat", "other");

    private static final long MAX_PHOTO_BYTES = 5L * 1024 * 1024;
    private static final List<String> PHOTO_TYPES = List.of("image/jpeg", "image/png", "image/webp");

    private final JdbcTemplate jdbc;
    private final NotificationOutbox outbox;
    private final StorageService storage;
    private final DispatchService dispatchService;

    public RepairService(JdbcTemplate jdbc, NotificationOutbox outbox, StorageService storage,
                         DispatchService dispatchService) {
        this.jdbc = jdbc;
        this.outbox = outbox;
        this.storage = storage;
        this.dispatchService = dispatchService;
    }

    public record CreateRequest(String category, String description, String photoUrl) {
    }

    public record DoneRequest(String note) {
    }

    public record RateRequest(Integer rating, String comment) {
    }

    @Transactional
    public Map<String, Object> create(UserPrincipal student, CreateRequest request) {
        String category = request.category() == null ? "other" : request.category();
        if (!CATEGORIES.contains(category)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "category 需为 socket / trip / heat / other");
        }
        String description = request.description() == null ? "" : request.description().trim();
        if (description.length() < 5) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请至少写 5 个字描述问题");
        }
        if (description.length() > 500) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "描述最多 500 字");
        }
        String photoUrl = request.photoUrl();
        if (photoUrl != null && !photoUrl.isBlank() && !photoUrl.startsWith("/uploads/")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "图片地址不合法");
        }
        LocalDateTime now = LocalDateTime.now(TimeUtil.ZONE);
        jdbc.update("""
                INSERT INTO repair_ticket (dorm_id, user_id, category, description, photo_url, status, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, 'open', ?, ?)
                """, student.dormId(), student.id(), category, description,
                request.photoUrl(), now, now);
        Long ticketId = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        logTicketEvent(ticketId, "ticket_created", "student", student.id(), now);

        // 优先自动派单；没有可派的人时退回广播给宿管/管理员手动接单
        if (dispatchService.dispatch(ticketId).isEmpty()) {
            List<Long> managers = jdbc.query("""
                    SELECT id FROM user_account WHERE role IN ('manager', 'admin') AND status = 'active' ORDER BY id
                    """, (rs, rowNum) -> rs.getLong(1));
            for (Long managerId : managers) {
                outbox.enqueue(managerId, "repair", "新的报修工单",
                        student.dormId() + " 宿舍提交了报修：" + shorten(description),
                        "repair", ticketId, "notify:" + managerId + ":repair:" + ticketId + ":open");
            }
        }
        return detail(ticketId);
    }

    /** 补图：仅本宿舍、且工单还在 open/accepted 阶段可传，重传会删掉旧图。 */
    @Transactional
    public Map<String, Object> attachPhoto(long ticketId, UserPrincipal student, MultipartFile file) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT photo_url, status FROM repair_ticket WHERE id = ? AND dorm_id = ?
                """, ticketId, student.dormId());
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "工单不存在");
        }
        String status = String.valueOf(rows.get(0).get("status"));
        if (!List.of("open", "accepted").contains(status)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "工单已开始处理，不能再补图");
        }
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择图片");
        }
        if (file.getSize() > MAX_PHOTO_BYTES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "图片不能超过 5MB");
        }
        String contentType = file.getContentType() == null ? "" : file.getContentType().toLowerCase();
        if (!PHOTO_TYPES.contains(contentType)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "只支持 jpg / png / webp");
        }
        String stored;
        try {
            stored = storage.store(file.getInputStream(), file.getOriginalFilename(), contentType, "repairs");
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "图片保存失败");
        }
        Object old = rows.get(0).get("photo_url");
        if (old != null) {
            storage.delete(String.valueOf(old));
        }
        jdbc.update("""
                UPDATE repair_ticket SET photo_url = ?, updated_at = ? WHERE id = ?
                """, stored, LocalDateTime.now(TimeUtil.ZONE), ticketId);
        return detail(ticketId);
    }

    public List<Map<String, Object>> listMine(long dormId) {
        return jdbc.queryForList("""
                SELECT t.id, t.dorm_id, t.category, t.description, t.photo_url, t.status,
                       t.accepted_at, t.resolved_at, t.rating, t.rating_comment, t.created_at,
                       u.display_name AS assignee
                FROM repair_ticket t
                LEFT JOIN user_account u ON u.id = t.assignee_id
                WHERE t.dorm_id = ? ORDER BY t.id DESC LIMIT 50
                """, dormId);
    }

    public List<Map<String, Object>> listManager(String status) {
        String where = status == null || status.isBlank() ? "" : " WHERE t.status = ?";
        String sql = """
                SELECT t.id, t.dorm_id, d.room_no, t.category, t.description, t.photo_url, t.status,
                       t.accepted_at, t.resolved_at, t.rating, t.created_at,
                       s.display_name AS student_name, u.display_name AS assignee
                FROM repair_ticket t
                JOIN dorm d ON d.id = t.dorm_id
                JOIN user_account s ON s.id = t.user_id
                LEFT JOIN user_account u ON u.id = t.assignee_id
                """ + where + " ORDER BY t.id DESC LIMIT 100";
        return status == null || status.isBlank()
                ? jdbc.queryForList(sql)
                : jdbc.queryForList(sql, status);
    }

    /** 维修工工作台：只看派给自己的工单，处理中优先。 */
    public List<Map<String, Object>> listForWorker(long assigneeId) {
        return jdbc.queryForList("""
                SELECT t.id, t.category, t.description, t.photo_url, t.status,
                       d.room_no, s.display_name AS student_name,
                       t.accepted_at, t.resolved_at, t.created_at
                FROM repair_ticket t
                JOIN dorm d ON d.id = t.dorm_id
                JOIN user_account s ON s.id = t.user_id
                WHERE t.assignee_id = ? AND t.status IN ('accepted', 'processing', 'done')
                ORDER BY FIELD(t.status, 'processing', 'accepted', 'done'), t.created_at DESC
                LIMIT 50
                """, assigneeId);
    }

    /** 维修工只能操作派给自己的工单；宿管/管理员不受限。 */
    private void requireAssignee(Map<String, Object> ticket, UserPrincipal operator) {
        if (!"repair".equals(operator.role())) {
            return;
        }
        Object assignee = ticket.get("assignee_id");
        if (assignee == null || ((Number) assignee).longValue() != operator.id()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "这不是你的工单");
        }
    }

    /** 手动触发自动派单（管理端对 open 工单）。 */
    @Transactional
    public Map<String, Object> dispatch(long ticketId) {
        return dispatchService.dispatch(ticketId)
                .map(result -> detail(ticketId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
                        "没有可派单的维修人员，或工单已不在待接单状态"));
    }

    @Transactional
    public Map<String, Object> accept(long ticketId, UserPrincipal operator) {
        Map<String, Object> ticket = requireTicket(ticketId);
        if (!"open".equals(ticket.get("status"))) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "只有待接单的工单可以接单");
        }
        LocalDateTime now = LocalDateTime.now(TimeUtil.ZONE);
        jdbc.update("""
                UPDATE repair_ticket SET status = 'accepted', assignee_id = ?, accepted_at = ?, updated_at = ?
                WHERE id = ? AND status = 'open'
                """, operator.id(), now, now, ticketId);
        logTicketEvent(ticketId, "ticket_accepted", operator.role(), operator.id(), now);
        notifyStudent(ticket, "报修已接单",
                "你的报修已被接单，维修人员会尽快上门。", "accepted");
        return detail(ticketId);
    }

    @Transactional
    public Map<String, Object> start(long ticketId, UserPrincipal operator) {
        Map<String, Object> ticket = requireTicket(ticketId);
        requireAssignee(ticket, operator);
        if (!"accepted".equals(ticket.get("status"))) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "只有已接单的工单可以开始处理");
        }
        LocalDateTime startAt = LocalDateTime.now(TimeUtil.ZONE);
        jdbc.update("UPDATE repair_ticket SET status = 'processing', updated_at = ? WHERE id = ?",
                startAt, ticketId);
        logTicketEvent(ticketId, "ticket_processing", operator.role(), operator.id(), startAt);
        notifyStudent(ticket, "报修处理中", "维修人员已开始处理你的报修。", "processing");
        return detail(ticketId);
    }

    @Transactional
    public Map<String, Object> done(long ticketId, DoneRequest request, UserPrincipal operator) {
        Map<String, Object> ticket = requireTicket(ticketId);
        requireAssignee(ticket, operator);
        if (!"processing".equals(ticket.get("status"))) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "只有处理中的工单可以完成");
        }
        LocalDateTime now = LocalDateTime.now(TimeUtil.ZONE);
        jdbc.update("""
                UPDATE repair_ticket SET status = 'done', resolved_at = ?, updated_at = ? WHERE id = ?
                """, now, now, ticketId);
        logTicketEvent(ticketId, "ticket_done", operator.role(), operator.id(), now);
        String note = request == null || request.note() == null ? "" : request.note().trim();
        notifyStudent(ticket, "报修已完成",
                "维修已完成。" + (note.isEmpty() ? "请在学生端确认并评价。" : note),
                "done");
        return detail(ticketId);
    }

    @Transactional
    public Map<String, Object> rate(long ticketId, UserPrincipal student, RateRequest request) {
        Map<String, Object> ticket = requireTicket(ticketId);
        if (((Number) ticket.get("dorm_id")).longValue() != student.dormId()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "工单不存在");
        }
        if (!"done".equals(ticket.get("status"))) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "维修完成后才能评价");
        }
        int rating = request.rating() == null ? 5 : request.rating();
        if (rating < 1 || rating > 5) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "评分需在 1-5");
        }
        LocalDateTime closedAt = LocalDateTime.now(TimeUtil.ZONE);
        jdbc.update("""
                UPDATE repair_ticket SET status = 'closed', rating = ?, rating_comment = ?, updated_at = ?
                WHERE id = ? AND status = 'done'
                """, rating, request.comment(), closedAt, ticketId);
        logTicketEvent(ticketId, "ticket_closed", "student", student.id(), closedAt);

        // 工单闭环 → 关联的告警（由转报修产生）自动置为已处理
        jdbc.update("""
                UPDATE alert_log SET status = 'resolved', resolved_at = COALESCE(resolved_at, ?)
                WHERE status NOT IN ('resolved', 'closed')
                  AND id IN (
                    SELECT al.subject_id FROM action_log al
                    WHERE al.subject_type = 'alert'
                      AND al.action = 'manager_converted_to_repair'
                      AND CAST(JSON_UNQUOTE(JSON_EXTRACT(al.detail_json, '$.ticket_id')) AS UNSIGNED) = ?
                  )
                """, closedAt, ticketId);
        return detail(ticketId);
    }


    /** 写入全局事件流（action_log），供管理端「通知中心 / 事件流」展示。 */
    private void logTicketEvent(long ticketId, String action, String actorType, Long actorId, LocalDateTime ts) {
        String req = "ticket-" + ticketId + "-" + action;
        String idem = "ticket:" + ticketId + ":" + action + ":" + (actorId == null ? "sys" : actorId);
        jdbc.update("""
                INSERT IGNORE INTO action_log
                (subject_type, subject_id, action, actor_type, actor_id, ts, detail_json, request_id, idempotency_key)
                VALUES ('ticket', ?, ?, ?, ?, ?, '{}', ?, ?)
                """, ticketId, action, actorType, actorId, ts, req, idem);
    }

    public Map<String, Object> detail(long ticketId) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT t.id, t.dorm_id, d.room_no, t.category, t.description, t.photo_url, t.status,
                       t.accepted_at, t.resolved_at, t.rating, t.rating_comment, t.created_at,
                       s.display_name AS student_name, u.display_name AS assignee
                FROM repair_ticket t
                JOIN dorm d ON d.id = t.dorm_id
                JOIN user_account s ON s.id = t.user_id
                LEFT JOIN user_account u ON u.id = t.assignee_id
                WHERE t.id = ?
                """, ticketId);
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "工单不存在");
        }
        Map<String, Object> row = rows.get(0);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", ((Number) row.get("id")).longValue());
        data.put("dorm_id", ((Number) row.get("dorm_id")).longValue());
        data.put("room_no", String.valueOf(row.get("room_no")));
        data.put("category", String.valueOf(row.get("category")));
        data.put("description", String.valueOf(row.get("description")));
        data.put("photo_url", row.get("photo_url") == null ? null : String.valueOf(row.get("photo_url")));
        data.put("status", String.valueOf(row.get("status")));
        data.put("student_name", String.valueOf(row.get("student_name")));
        data.put("assignee", row.get("assignee") == null ? null : String.valueOf(row.get("assignee")));
        data.put("accepted_at", TimeUtil.iso(TimeUtil.toLocal(row.get("accepted_at"))));
        data.put("resolved_at", TimeUtil.iso(TimeUtil.toLocal(row.get("resolved_at"))));
        data.put("rating", row.get("rating") == null ? null : ((Number) row.get("rating")).intValue());
        data.put("rating_comment", row.get("rating_comment") == null ? null : String.valueOf(row.get("rating_comment")));
        data.put("created_at", TimeUtil.iso(TimeUtil.toLocal(row.get("created_at"))));
        return data;
    }

    public Map<String, Object> stats() {
        Map<String, Object> counts = jdbc.queryForMap("""
                SELECT COUNT(*) AS total,
                       SUM(CASE WHEN status = 'open' THEN 1 ELSE 0 END) AS open,
                       SUM(CASE WHEN status IN ('accepted','processing') THEN 1 ELSE 0 END) AS doing,
                       SUM(CASE WHEN status IN ('done','closed') THEN 1 ELSE 0 END) AS done,
                       AVG(CASE WHEN resolved_at IS NOT NULL THEN TIMESTAMPDIFF(MINUTE, created_at, resolved_at) END) AS avg_minutes,
                       AVG(rating) AS avg_rating
                FROM repair_ticket
                """);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("total", intOf(counts.get("total")));
        data.put("open", intOf(counts.get("open")));
        data.put("doing", intOf(counts.get("doing")));
        data.put("done", intOf(counts.get("done")));
        Object avg = counts.get("avg_minutes");
        data.put("avg_minutes", avg == null ? 0 : Math.round(((Number) avg).doubleValue()));
        Object rating = counts.get("avg_rating");
        data.put("avg_rating", rating == null ? 0.0 : Math.round(((Number) rating).doubleValue() * 10) / 10.0);
        return data;
    }

    private Map<String, Object> requireTicket(long ticketId) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT id, dorm_id, user_id, status, assignee_id FROM repair_ticket WHERE id = ?
                """, ticketId);
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "工单不存在");
        }
        return rows.get(0);
    }

    private void notifyStudent(Map<String, Object> ticket, String title, String body, String stage) {
        long ticketId = ((Number) ticket.get("id")).longValue();
        long userId = ((Number) ticket.get("user_id")).longValue();
        outbox.enqueue(userId, "repair", title, body, "repair", ticketId,
                "notify:" + userId + ":repair:" + ticketId + ":" + stage);
    }

    private static int intOf(Object value) {
        return value == null ? 0 : ((Number) value).intValue();
    }

    private static String shorten(String text) {
        return text.length() <= 40 ? text : text.substring(0, 38) + "…";
    }
}
