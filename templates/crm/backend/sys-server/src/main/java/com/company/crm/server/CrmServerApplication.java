package com.company.crm.server;

/** 系统启动入口和组合根。具体 Web 框架接入后在这里完成装配。 */
public final class CrmServerApplication {
    private CrmServerApplication() {
    }

    public static void main(String[] args) {
        System.out.println("crm-system started");
    }
}
