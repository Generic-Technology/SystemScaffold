package com.company.system.application.exception;

public final class ForbiddenException extends ApplicationException {
    public ForbiddenException() {
        super("无权执行此操作");
    }
}
