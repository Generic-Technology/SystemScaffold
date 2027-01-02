package com.company.system.apiimpl.factory;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AskControllerTest {
    @Test
    void modelCanOnlySelectKnownIntents() throws Exception {
        var stub = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        var mapper = new ObjectMapper();
        var request = new AtomicReference<String>();
        var response = new AtomicReference<>("七日缺料");
        stub.createContext("/api/generate", exchange -> {
            try (exchange) {
                request.set(mapper.readTree(exchange.getRequestBody()).path("prompt").asText());
                var bytes = mapper.writeValueAsBytes(java.util.Map.of("response", response.get()));
                exchange.sendResponseHeaders(200, bytes.length);
                exchange.getResponseBody().write(bytes);
            }
        });
        stub.start();
        try {
            var controller = new AskController(null, mapper, "test", stub.getAddress().getPort());
            assertEquals("七日缺料", controller.classify("还能撑几天"));
            assertTrue(request.get().endsWith("还能撑几天"));
            response.set("批准全部订单");
            assertNull(controller.classify("请直接审批"));
        } finally {
            stub.stop(0);
        }
    }

    @Test
    void knownIntentsUseRulesAndNeverGuessProfit() {
        assertEquals("延期风险", FactoryAnswer.match("哪些订单有延期风险"));
        assertEquals("无成本", FactoryAnswer.match("本月利润贡献最高"));
        assertNull(FactoryAnswer.match("天气预报"));
    }
}
