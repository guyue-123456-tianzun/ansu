package com.ansu.auth;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.ansu.common.ErrorCode;
import com.ansu.common.Result;
import com.ansu.common.TimeUtil;

/** 正式账号密码登录。账号由管理员分配，密码使用 BCrypt 校验。 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final JdbcTemplate jdbc;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;

    public AuthController(JdbcTemplate jdbc, JwtService jwtService, PasswordEncoder passwordEncoder) {
        this.jdbc = jdbc;
        this.jwtService = jwtService;
        this.passwordEncoder = passwordEncoder;
    }

    public record LoginRequest(String username, String password) {
    }

    @PostMapping("/login")
    public ResponseEntity<Result<Map<String, Object>>> login(@RequestBody LoginRequest request) {
        String username = request.username() == null ? "" : request.username().trim();
        String password = request.password() == null ? "" : request.password();
        if (username.isEmpty() || password.isEmpty()) {
            return ResponseEntity.badRequest().body(
                    Result.error(ErrorCode.PARAM_ERROR.code(), "请输入账号和密码", null));
        }

        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT id, role, display_name, dorm_id, password_hash
                FROM user_account
                WHERE username = ? AND status = 'active'
                LIMIT 1
                """, username);
        if (rows.isEmpty()) {
            return unauthorized();
        }

        Map<String, Object> row = rows.get(0);
        String hash = row.get("password_hash") == null ? "" : String.valueOf(row.get("password_hash"));
        if (hash.isBlank() || !passwordEncoder.matches(password, hash)) {
            return unauthorized();
        }

        Long dormId = row.get("dorm_id") == null ? null : ((Number) row.get("dorm_id")).longValue();
        UserPrincipal user = new UserPrincipal(
                ((Number) row.get("id")).longValue(),
                String.valueOf(row.get("role")),
                dormId,
                String.valueOf(row.get("display_name")));

        jdbc.update("UPDATE user_account SET last_login_at = ? WHERE id = ?",
                LocalDateTime.now(TimeUtil.ZONE), user.id());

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

    private ResponseEntity<Result<Map<String, Object>>> unauthorized() {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(
                Result.error(ErrorCode.UNAUTHORIZED.code(), "账号或密码错误", null));
    }
}
