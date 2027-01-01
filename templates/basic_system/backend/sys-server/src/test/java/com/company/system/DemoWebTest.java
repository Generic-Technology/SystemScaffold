package com.company.system;

import com.company.system.apiimpl.demo.DemoApiImpl;
import com.company.system.apiimpl.demo.DemoController;
import com.company.system.apiimpl.web.ApiExceptionHandler;
import com.company.system.apiimpl.web.JsonConfiguration;
import com.company.system.apiimpl.web.RequestTraceFilter;
import com.company.system.application.exception.InvalidInputException;
import com.company.system.application.service.demo.impl.DemoApplicationServiceImpl;
import com.company.system.domain.exception.DomainException;
import com.company.system.domain.model.demo.Demo;
import com.company.system.domain.repository.demo.DemoRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(DemoController.class)
@ContextConfiguration(classes = { DemoController.class, DemoApiImpl.class, DemoApplicationServiceImpl.class,
        DemoWebTest.MemoryRepository.class, ApiExceptionHandler.class, RequestTraceFilter.class, JsonConfiguration.class })
class DemoWebTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    @Test
    void roundTripAndNotFound() throws Exception {
        var response = mvc.perform(post("/api/demos").contentType(MediaType.APPLICATION_JSON)
                        .header("X-Request-Id", "request-1").content("{\"name\":\"  新建  \"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("X-Request-Id", "request-1"))
                .andExpect(jsonPath("$.traceId").value("request-1"))
                .andExpect(jsonPath("$.code").value("OK"))
                .andExpect(jsonPath("$.data.name").value("新建"))
                .andExpect(jsonPath("$.data.description").value(""))
                .andExpect(jsonPath("$.data.updatedAt").isString())
                .andReturn().getResponse();
        assertNull(MDC.get("traceId"));
        String id = json.readTree(response.getContentAsByteArray()).at("/data/id").asText();
        String path = "/api/demos/" + id;
        mvc.perform(get("/api/demos")).andExpect(jsonPath("$.data[0].id").value(id));
        mvc.perform(put(path).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"修改\",\"description\":\"完成\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.id").value(id));
        mvc.perform(get(path)).andExpect(jsonPath("$.data.name").value("修改"))
                .andExpect(jsonPath("$.data.description").value("完成"));
        mvc.perform(delete(path)).andExpect(status().isOk()).andExpect(jsonPath("$.code").value("OK"));
        mvc.perform(get(path)).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mvc.perform(delete(path)).andExpect(status().isNotFound());
        mvc.perform(put(path).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"已删除\"}"))
                .andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"name\":\"   \"}", "{\"name\":123}", "{\"name\":true}",
            "{\"name\":\"ok\",\"id\":1}", "{\"name\":\"ok\"}{}", "{bad"})
    void invalidJsonAndFieldsUseTheSameEnvelope(String input) throws Exception {
        mvc.perform(post("/api/demos").contentType(MediaType.APPLICATION_JSON).content(input)
                        .header("X-Request-Id", "invalid value"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").isNotEmpty())
                .andExpect(jsonPath("$.traceId").value(org.hamcrest.Matchers.matchesPattern("[0-9a-f-]{36}")));
    }

    @Test
    void translatesDomainValidationToApplicationErrorAndBadRequest() throws Exception {
        for (var request : List.of(post("/api/demos"), put("/api/demos/{id}", UUID.randomUUID()))) {
            var result = mvc.perform(request.contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"   \"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                    .andExpect(jsonPath("$.message").value("名称须为 1 到 80 个字符"))
                    .andReturn();
            var error = assertInstanceOf(InvalidInputException.class, result.getResolvedException());
            assertInstanceOf(DomainException.class, error.getCause());
        }
    }

    @Test
    void rejectsOversizeFieldsAndInvalidId() throws Exception {
        for (var fields : List.of(Map.of("name", "a".repeat(81)),
                Map.of("name", "n", "description", "a".repeat(501)))) {
            mvc.perform(post("/api/demos").contentType(MediaType.APPLICATION_JSON)
                            .content(json.writeValueAsBytes(fields)))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("BAD_REQUEST"));
        }
        mvc.perform(get("/api/demos/invalid")).andExpect(status().isBadRequest());
    }

    // 常规构建不连接数据库，真实 PostgreSQL 读写由生成系统的端到端验收覆盖。
    static final class MemoryRepository implements DemoRepository {
        private final Map<UUID, Demo> records = new HashMap<>();

        public Optional<Demo> findById(UUID id) { return Optional.ofNullable(records.get(id)); }
        public List<Demo> findAll() { return List.copyOf(records.values()); }
        public void insert(Demo demo) { records.put(demo.id(), demo); }
        public boolean update(Demo demo) { return records.replace(demo.id(), demo) != null; }
        public boolean delete(UUID id) { return records.remove(id) != null; }
    }
}
