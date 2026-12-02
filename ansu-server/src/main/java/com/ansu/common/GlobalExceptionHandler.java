package com.ansu.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * 统一异常出口：把 ResponseStatusException 转成项目约定的 {code,message,data} 结构，
 * 避免异常走 /error 转发后被安全链兜成 401。
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Result<Object>> handleStatus(ResponseStatusException ex) {
        int status = ex.getStatusCode().value();
        String message = ex.getReason() == null ? ErrorCode.BUSINESS_REJECTED.message() : ex.getReason();
        return ResponseEntity.status(status).body(Result.error(codeFor(status), message, null));
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<Result<Object>> handleNotFound(NoResourceFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Result.error(ErrorCode.NOT_FOUND.code(), "接口不存在", null));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Result<Object>> handleUnexpected(Exception ex) {
        log.error("未处理异常", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Result.error(ErrorCode.INTERNAL_ERROR.code(), ErrorCode.INTERNAL_ERROR.message(), null));
    }

    private int codeFor(int status) {
        return switch (status) {
            case 400 -> ErrorCode.PARAM_ERROR.code();
            case 401 -> ErrorCode.UNAUTHORIZED.code();
            case 403 -> ErrorCode.FORBIDDEN.code();
            case 404 -> ErrorCode.NOT_FOUND.code();
            case 409 -> ErrorCode.CONFLICT.code();
            case 422 -> ErrorCode.BUSINESS_REJECTED.code();
            case 429 -> ErrorCode.RATE_LIMITED.code();
            case 503 -> ErrorCode.DEGRADED.code();
            default -> ErrorCode.INTERNAL_ERROR.code();
        };
    }
}
