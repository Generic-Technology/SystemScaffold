package com.company.system.application.exception;

public final class UnauthorizedException extends ApplicationException {
    public UnauthorizedException() {
        super("请先登录或重新登录");
    }

    public UnauthorizedException(String message) {
        super(message);
    }
}
