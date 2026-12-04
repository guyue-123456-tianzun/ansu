package com.ansu.auth;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.ansu.common.ErrorCode;
import com.ansu.common.Result;

/**
 * 校园身份入口：学生按宿舍、宿管按角色进入。
 * 只开放 student / manager 两个角色，不暴露 admin/repair/counselor。
 */
@RestController
@RequestMapping("/api/auth")
public class RoleAuthController {

    private static final List<String> ROLES = List.of("student", "manager");

    private final JdbcTemplate jdbc;
    private final JwtService jwtService;

    public RoleAuthController(JdbcTemplate jdbc, JwtService jwtService) {
        this.jdbc = jdbc;
        this.jwtService = jwtService;
    }

    public record RoleLoginRequest(String role, Long dormId) {
    }

    @GetMapping("/dorms")
    public Result<List<Map<String, Object>>> dorms() {
        return Result.ok(jdbc.queryForList("""
                SELECT id, room_no, status FROM dorm ORDER BY id
                """));
    }

    @PostMapping("/role")
    public ResponseEntity<Result<Map<String, Object>>> login(@RequestBody RoleLoginRequest request) {
        String role = request.role();
        if (role == null || !ROLES.contains(role)) {
            return ResponseEntity.badRequest().body(
                    Result.error(ErrorCode.PARAM_ERROR.code(), "请选择学生或宿管身份", null));
        }
        if ("student".equals(role) && request.dormId() == null) {
            return ResponseEntity.badRequest().body(
                    Result.error(ErrorCode.PARAM_ERROR.code(), "请填写宿舍号", null));
        }

        String sql;
        Object[] args;
        if ("student".equals(role)) {
            sql = "SELECT id, role, display_name, dorm_id FROM user_account "
                    + "WHERE role = 'student' AND status = 'active' AND dorm_id = ? ORDER BY id LIMIT 1";
            args = new Object[]{request.dormId()};
        } else {
            sql = "SELECT id, role, display_name, dorm_id FROM user_account "
                    + "WHERE role = 'manager' AND status = 'active' ORDER BY id LIMIT 1";
            args = new Object[]{};
        }

        List<UserPrincipal> users = jdbc.query(sql, (rs, rowNum) -> new UserPrincipal(
                rs.getLong("id"),
                rs.getString("role"),
                rs.getObject("dorm_id", Long.class),
                rs.getString("display_name")), args);
        if (users.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                    Result.error(ErrorCode.NOT_FOUND.code(),
                            "student".equals(role) ? "未找到该宿舍的学生账号" : "未找到宿管账号", null));
        }

        UserPrincipal user = users.get(0);
        String token = jwtService.issue(user);

        Map<String, Object> userView = new LinkedHashMap<>();
        userView.put("id", user.id());
        userView.put("role", user.role());
        userView.put("display_name", user.displayName());
        userView.put("dorm_id", user.dormId());

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("token", token);
        data.put("expires_in", jwtService.expireSeconds());
        data.put("user", userView);
        return ResponseEntity.ok(Result.ok(data));
    }
}
