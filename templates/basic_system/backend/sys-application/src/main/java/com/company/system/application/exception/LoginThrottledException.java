package com.company.system.application.exception;

public final class LoginThrottledException extends ApplicationException {
    public LoginThrottledException() {
        super("登录尝试过多，请稍后再试");
    }
}
