package com.company.wms.server;

/** WMS 启动入口和组合根，具体 Web 框架接入后在这里完成装配。 */
public final class WmsServerApplication {
    private WmsServerApplication() {
    }

    public static void main(String[] args) {
        System.out.println("wms-system started");
    }
}
