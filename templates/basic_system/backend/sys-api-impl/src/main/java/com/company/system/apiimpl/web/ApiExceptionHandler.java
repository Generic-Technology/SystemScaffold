package com.company.system.apiimpl.web;

import com.company.system.application.exception.ConflictException;
import com.company.system.application.exception.ForbiddenException;
import com.company.system.application.exception.UnauthorizedException;
import com.company.system.application.exception.LoginThrottledException;
import com.company.system.application.exception.InvalidInputException;
import com.company.system.application.exception.NotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public final class ApiExceptionHandler {
    private static final Logger LOG = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(LoginThrottledException.class)
    ResponseEntity<ApiEnvelope<Void>> throttled(LoginThrottledException error) {
        return error(HttpStatus.TOO_MANY_REQUESTS, error.getMessage());
    }

    @ExceptionHandler(UnauthorizedException.class)
    ResponseEntity<ApiEnvelope<Void>> unauthorized(UnauthorizedException error) {
        return error(HttpStatus.UNAUTHORIZED, error.getMessage());
    }

    @ExceptionHandler(ForbiddenException.class)
    ResponseEntity<ApiEnvelope<Void>> forbidden(ForbiddenException error) {
        return error(HttpStatus.FORBIDDEN, error.getMessage());
    }

    @ExceptionHandler(ConflictException.class)
    ResponseEntity<ApiEnvelope<Void>> conflict(ConflictException error) {
        return error(HttpStatus.CONFLICT, error.getMessage());
    }

    @ExceptionHandler(NotFoundException.class)
    ResponseEntity<ApiEnvelope<Void>> notFound(NotFoundException error) {
        return error(HttpStatus.NOT_FOUND, error.getMessage());
    }

    @ExceptionHandler(InvalidInputException.class)
    ResponseEntity<ApiEnvelope<Void>> invalidInput(InvalidInputException error) {
        return error(HttpStatus.BAD_REQUEST, error.getMessage());
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    ResponseEntity<ApiEnvelope<Void>> invalidRequest() {
        return error(HttpStatus.BAD_REQUEST, "请求格式或参数无效");
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiEnvelope<Void>> handle(Exception failure) {
        if (failure instanceof ErrorResponse http) {
            var status = HttpStatus.resolve(http.getStatusCode().value());
            if (status != null) {
                return ResponseEntity.status(status).headers(http.getHeaders())
                        .body(ApiEnvelope.error(status.name(), status.getReasonPhrase()));
            }
        }
        // 不将数据库错误、内部路径等细节写入响应。
        LOG.error("请求处理失败", failure);
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "系统暂时无法处理请求");
    }

    private static ResponseEntity<ApiEnvelope<Void>> error(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(ApiEnvelope.error(status.name(), message));
    }
}
