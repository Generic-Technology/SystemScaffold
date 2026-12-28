package com.company.system.server;

/** 系统启动入口和组合根。具体 Web 框架接入后在这里完成装配。 */
public final class SystemServerApplication {
    private SystemServerApplication() {
    }

    public static void main(String[] args) {
        System.out.println("basic-system started");
    }
}
