package com.company.system.apiimpl.factory;

import com.company.system.apiimpl.web.ApiEnvelope;
import com.company.system.apiimpl.web.RequiresPermission;
import com.company.system.application.exception.InvalidInputException;
import com.company.system.application.factory.FactoryQuery;
import com.company.system.application.security.AuditTrail;
import com.company.system.application.security.CurrentActor;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;

@RestController
@RequiresPermission("factory.ask")
public class AskController {
    private final FactoryQuery query;
    private final ObjectMapper mapper;
    private final String model;
    private final int port;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(1))
            .proxy(HttpClient.Builder.NO_PROXY).build();

    public AskController(FactoryQuery query, ObjectMapper mapper, @Value("${factory.ai.model:}") String model,
                         @Value("${factory.ai.port:11434}") int port) {
        this.query = query;
        this.mapper = mapper;
        this.model = model;
        this.port = port;
    }

    @PostMapping("/api/factory/ask")
    public ApiEnvelope<Map<String,Object>> ask(@RequestBody Map<String,Object> input) {
        var actor = CurrentActor.require("factory.read");
        if (!(input.get("question") instanceof String question) || question.isBlank() || question.length() > 500
                || !(input.get("role") instanceof String role) || !FactoryAnswer.TIPS.containsKey(role))
            throw new InvalidInputException("请选择岗位并填写 1 到 500 字的经营问题");
        var intent = FactoryAnswer.match(question);
        boolean classified = false;
        if (intent == null && !model.isBlank()) {
            intent = classify(question);
            classified = intent != null;
        }
        var analysis = new FactoryAnswer(query.forAssistant());
        String answer = analysis.analyze(intent, question);
        AuditTrail.change(actor.id(), "经营问答 " + role + " " + (intent == null ? "其他" : intent)
                + (classified ? " 本地模型" : " 规则"));
        return ApiEnvelope.ok(Map.of("mode", classified ? "本地模型识别" : "规则分析",
                "asOf", analysis.today.toString(), "sources", analysis.sources,
                "answer", answer + "\n" + role + "建议 · " + FactoryAnswer.TIPS.get(role)));
    }

    // 仅传递问题。模型无工具、数据查询或写入能力，响应只允许选择已实现的分析函数。
    String classify(String question) {
        try {
            var args = Map.of("model", model, "stream", false, "options", Map.of("temperature", 0, "num_predict", 12),
                    "prompt", "将问题分类，仅返回一个标签。可选 " + FactoryAnswer.INTENTS
                            + "。无关或不确定返回其他。用户问题\n" + question);
            var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/generate"))
                    .timeout(Duration.ofSeconds(4)).header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(mapper.writeValueAsBytes(args))).build();
            var reply = http.send(request, HttpResponse.BodyHandlers.ofByteArray());
            if (reply.statusCode() != 200 || reply.body().length > 32768) return null;
            String label = mapper.readTree(reply.body()).path("response").asText("").strip();
            return FactoryAnswer.INTENTS.contains(label) ? label : null;
        } catch (IOException | IllegalArgumentException e) {
            return null;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        }
    }
}
